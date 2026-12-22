package com.akashic.thepatcher.module.startupspeed;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.Manifest;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32C;

import org.objectweb.asm.ClassReader;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizons.retrofuturabootstrap.Main;
import com.gtnewhorizons.retrofuturabootstrap.api.ClassNodeHandle;
import com.gtnewhorizons.retrofuturabootstrap.api.ExtensibleClassLoader;
import com.gtnewhorizons.retrofuturabootstrap.api.RfbClassTransformer;
import com.gtnewhorizons.retrofuturabootstrap.api.RfbClassTransformerHandle;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Keeps the finished bytes of the classes that the start-up loads, so the next start does not send them through the
 * pack's ~200 class transformers again, and loads them ahead of the game on a second thread.
 *
 * A start with a new pack records; the next ones read. The file is only used while the mods, the libraries, the Java
 * version and the configuration are the ones it was recorded with (see VaultKey). If a start that used it does not reach
 * the end of the loading, the next one ignores it and records again, so a bad file costs one start at most.
 *
 * If the game crashes with a class error later on, the file is left alone until the pack changes.
 *
 * A recording goes on after the loading, until the world entry warm-up has loaded its classes at the menu (see
 * WorldEntryWarmup). They are added to the finished file, so a game closed before that keeps the rest.
 *
 * Not kept, and transformed on every start as before:
 *   classes edited by a transformer that keeps notes about what it edited (STATEFUL), because mods read those notes;
 *   classes that a transformer takes notes about without editing them (NOTED): GTNHLib registers the event handlers of
 *   an @EventBusSubscriber class from the list its transformer makes as the class goes by;
 *   classes that refer to names Mixin makes up anew on each start;
 *   classes that refer to a class that a transformer generated.
 *
 * Java 21 and RetroFuturaBootstrap only. Kill-switches: -Dakashic.classVault.disable=true, -Dakashic.classVault.preload=false.
 * Self check: -Dakashic.classVault.verify=true transforms everything as before and compares.
 */
final class ClassVault {

    static final String FILE = "cache/akashic-thepatcher/class-vault-v1.bin";
    static final String IN_USE = "cache/akashic-thepatcher/class-vault-v1.in-use";
    private static final long MAGIC = 0x414B5641554C5432L;
    private static final String[] STATEFUL = {"com.akashic.", "br.com.", "dev.akashic.", "com.redeakashic.", "akashic.", "akasha.", "li.cil."};
    private static final String OWN = ClassVault.class.getPackage().getName() + ".";
    private static final String[] NEW_EACH_START = {"$md$", "$Anonymous$", "org/spongepowered/asm/synthetic/", "/ref/generated/"};
    private static final String[] NOTED = {"Lcom/gtnewhorizon/gtnhlib/eventbus/EventBusSubscriber;"};
    private static final String MIXIN = "org.spongepowered.asm.mixin.transformer.Proxy";
    private static final String[] NONE = {};
    private static final String[] CLASS_ERRORS = {"LinkageError", "VerifyError", "ClassFormatError", "NoClassDefFoundError", "ClassNotFoundException",
        "IncompatibleClassChangeError", "NoSuchMethodError", "NoSuchFieldError", "AbstractMethodError", "IllegalAccessError", "BootstrapMethodError"};
    private static final byte[] NOTHING = {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE};
    /** Stands for the original bytes of a class that comes from the vault. */
    private static final byte[] STUB = "akashic-vault".getBytes(StandardCharsets.US_ASCII);
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    static final boolean VERIFY = Boolean.getBoolean("akashic.classVault.verify");

    static final class Entry {
        final String original;
        final String name;
        final long offset;
        final int length;
        final int crc;
        /** Comes from a signed jar: the original has to be read all the same, Java and Forge look at the signature. */
        final boolean signed;
        /** Superclasses and interfaces, direct or not, that are not in the vault. */
        final String[] outside;

        Entry(String original, String name, long offset, int length, int crc, boolean signed, String[] outside) {
            this.original = original;
            this.name = name;
            this.offset = offset;
            this.length = length;
            this.crc = crc;
            this.signed = signed;
            this.outside = outside;
        }
    }

    /** A class that is on its way through the transformers. */
    private static final class Trip {
        final String original;
        boolean stateful;
        byte[] raw;

        Trip(String original, byte[] raw) {
            this.original = original;
            this.raw = raw;
        }
    }

    private static final class Record {
        final String original;
        final String name;
        final byte[] raw;
        final byte[] bytes;

        Record(String original, String name, byte[] raw, byte[] bytes) {
            this.original = original;
            this.name = name;
            this.raw = raw;
            this.bytes = bytes;
        }
    }

    private static final Record END = new Record(null, null, null, null);

    private final LaunchClassLoader loader;
    private final File home;
    private final File file;
    private final File inUse;
    private final List<String> pack;
    private final List<String> key;
    private String reason = "the first time";
    private final IClassTransformer onHit;
    private final Map<String, Entry> byName = new LinkedHashMap<String, Entry>();
    private final Map<String, Entry> byOriginal = new HashMap<String, Entry>();
    private ByteBuffer data;
    private volatile boolean recording;
    private volatile boolean stop;
    /** All mixin configurations have been picked. */
    private volatile boolean settled;
    private final ThreadLocal<String> hit = new ThreadLocal<String>();
    private final ThreadLocal<Map<String, Trip>> trips = ThreadLocal.withInitial(HashMap::new);
    private final LinkedBlockingQueue<Record> queue = new LinkedBlockingQueue<Record>();
    private volatile Thread ahead;
    private IClassTransformer[] mixin = {};
    private int mixinSize = -1;
    private volatile MixinEnvironment mixinPhase;

    final AtomicInteger hits = new AtomicInteger();
    final AtomicInteger misses = new AtomicInteger();
    final AtomicInteger damaged = new AtomicInteger();
    final AtomicInteger skipped = new AtomicInteger();
    final AtomicInteger same = new AtomicInteger();
    final AtomicInteger different = new AtomicInteger();
    final AtomicInteger loadedAhead = new AtomicInteger();

    private ClassVault(LaunchClassLoader loader, File home, IClassTransformer onHit) throws IOException {
        this.loader = loader;
        this.home = home;
        this.file = new File(home, FILE);
        this.inUse = new File(home, IN_USE);
        this.pack = VaultKey.pack(loader.getSources(), home);
        this.key = new ArrayList<String>(pack);
        this.key.addAll(VaultKey.config(home));
        this.onHit = onHit;
    }

    static ClassVault start(LaunchClassLoader loader, File home, IClassTransformer onHit) throws ReflectiveOperationException, IOException {
        final long begin = System.nanoTime();
        final ClassVault vault = new ClassVault(loader, home, onHit);
        final boolean broken = vault.inUse.exists();
        if (broken || !vault.load()) {
            vault.byName.clear();
            vault.byOriginal.clear();
            vault.recording = true;
        } else if (vault.crashedSince()) {
            BundleLog.info("Class vault: not used, the game crashed on a class since it was recorded. It returns when the pack changes.");
            return null;
        } else if (!VERIFY) {
            Files.write(vault.inUse.toPath(), new byte[0]);
        }
        vault.install();
        BundleLog.info("Class vault: " + (vault.recording
            ? "recording, " + (broken ? "the last start did not finish" : vault.reason)
            : vault.byName.size() + " classes ready") + " (" + (System.nanoTime() - begin) / 1000000L + " ms).");
        return vault;
    }

    /** True if a crash since the recording has to do with a class as such, whether or not the vault is to blame. */
    private boolean crashedSince() throws IOException {
        final File[] reports = new File(home, "crash-reports").listFiles();
        if (reports != null) {
            for (File report : reports) {
                if (report.isFile() && report.lastModified() > file.lastModified()) {
                    final String text = new String(Files.readAllBytes(report.toPath()), StandardCharsets.ISO_8859_1);
                    for (String error : CLASS_ERRORS) {
                        if (text.contains(error)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private void install() throws ReflectiveOperationException {
        final Field transformers = LaunchClassLoader.class.getDeclaredField("transformers");
        transformers.setAccessible(true);
        final Field resources = LaunchClassLoader.class.getDeclaredField("resourceCache");
        resources.setAccessible(true);
        @SuppressWarnings("unchecked")
        final List<IClassTransformer> list = (List<IClassTransformer>) transformers.get(loader);
        @SuppressWarnings("unchecked")
        final Map<String, byte[]> cache = (Map<String, byte[]>) resources.get(loader);
        if (recording) {
            daemon("Akashic-ClassVault-Writer", this::write);
        }
        Main.mutateRfbTransformers(handles -> {
            final RfbClassTransformerHandle last = handles.get(handles.size() - 1);
            if (!recording && !VERIFY) {
                for (int i = 0; i < handles.size(); i++) {
                    final RfbClassTransformerHandle h = handles.get(i);
                    handles.set(i, new RfbClassTransformerHandle(h.pluginMetadata(), h.plugin(), new Gate(h, hit)));
                }
            }
            handles.add(new RfbClassTransformerHandle(last.pluginMetadata(), last.plugin(), new Tail()));
        });
        transformers.set(loader, new Transformers(list));
        if (!recording && !VERIFY) {
            resources.set(loader, new Resources(cache));
            if (!"false".equals(System.getProperty("akashic.classVault.preload"))) {
                ahead = daemon("Akashic-ClassVault-Ahead", this::loadAhead);
            }
        }
    }

    private static Thread daemon(String name, Runnable task) {
        final Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    boolean holds(String original) {
        return !recording && !VERIFY && byOriginal.containsKey(original);
    }

    // ---- reading -------------------------------------------------------------------------------------------------

    private boolean load() {
        if (!file.isFile()) {
            return false;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            final FileChannel channel = in.getChannel();
            final long size = channel.size();
            final ByteBuffer tail = ByteBuffer.allocate(16);
            channel.read(tail, size - 16);
            tail.flip();
            final long index = tail.getLong();
            if (tail.getLong() != MAGIC || size > Integer.MAX_VALUE || index < 0 || index > size - 16) {
                return false;
            }
            channel.position(index);
            final DataInputStream names = new DataInputStream(new BufferedInputStream(Channels.newInputStream(channel), 1 << 18));
            final List<String> old = new ArrayList<String>();
            for (int i = names.readInt(); i > 0; i--) {
                old.add(names.readUTF());
            }
            if (!old.equals(key)) {
                reason = change(old, key);
                return false;
            }
            for (int i = names.readInt(); i > 0; i--) {
                final Entry e = new Entry(names.readUTF(), names.readUTF(), names.readLong(), names.readInt(), names.readInt(),
                    names.readBoolean(), split(names.readUTF()));
                if (e.offset < 0 || e.length < 0 || e.offset + e.length > index) {
                    return false;
                }
                byName.put(e.name, e);
                byOriginal.put(e.original, e);
            }
            // Mapped only now: Windows does not let a mapped file be replaced.
            data = channel.map(FileChannel.MapMode.READ_ONLY, 0, index);
            return true;
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }

    /** For the log: what is not as it was when the file was recorded. */
    private static String change(List<String> before, List<String> now) {
        final Set<String> gone = new TreeSet<String>(before);
        gone.removeAll(now);
        final Set<String> added = new TreeSet<String>(now);
        added.removeAll(before);
        return "changed since the last time: " + gone.stream().limit(5).collect(Collectors.toList())
            + " -> " + added.stream().limit(5).collect(Collectors.toList());
    }

    private byte[] read(Entry e) {
        final byte[] bytes = new byte[e.length];
        data.get((int) e.offset, bytes);
        return bytes;
    }

    private static int crc(byte[] bytes) {
        final CRC32C crc = new CRC32C();
        crc.update(bytes, 0, bytes.length);
        return (int) crc.getValue();
    }

    /** LaunchClassLoader asks here first. findClass gets the stub for a class in the vault, anyone else the original. */
    private final class Resources extends ConcurrentHashMap<String, byte[]> {
        private static final long serialVersionUID = 1L;

        Resources(Map<String, byte[]> old) {
            super(old);
        }

        @Override
        public byte[] get(Object name) {
            final ClassVault.Entry e = byOriginal.get(name);
            return e != null && !e.signed && WALKER.walk(this::isFindClass) ? STUB : super.get(name);
        }

        /** The caller is getClassBytes, and its caller findClass. */
        private boolean isFindClass(Stream<StackWalker.StackFrame> frames) {
            final Iterator<StackWalker.StackFrame> f = frames.dropWhile(x -> x.getDeclaringClass() == Resources.class).limit(2).iterator();
            return f.hasNext() && f.next().getDeclaringClass() == LaunchClassLoader.class && f.hasNext() && f.next().getMethodName().equals("findClass");
        }
    }

    /** The loader's transformer list. For the loader itself, each class starts with a look in the vault. */
    private final class Transformers extends CopyOnWriteArrayList<IClassTransformer> {
        private static final long serialVersionUID = 1L;

        Transformers(Collection<IClassTransformer> old) {
            super(old);
        }

        @Override
        public Iterator<IClassTransformer> iterator() {
            return WALKER.getCallerClass() == LaunchClassLoader.class ? new Look(super.iterator()) : super.iterator();
        }
    }

    private final class Look implements Iterator<IClassTransformer>, IClassTransformer {
        private final Iterator<IClassTransformer> rest;
        private boolean started;
        private boolean found;
        private Trip trip;
        private IClassTransformer current;

        Look(Iterator<IClassTransformer> rest) {
            this.rest = rest;
        }

        @Override
        public boolean hasNext() {
            return !found && (!started || rest.hasNext());
        }

        @Override
        public IClassTransformer next() {
            if (!started) {
                started = true;
                return this;
            }
            current = rest.next();
            return trip != null && isStateful(current.getClass().getName()) ? this : current;
        }

        @Override
        public byte[] transform(String name, String transformedName, byte[] bytes) {
            if (current != null) {
                final byte[] edited = current.transform(name, transformedName, bytes);
                if (edited != bytes && !Arrays.equals(edited, bytes)) {
                    trip.stateful = true;
                }
                return edited;
            }
            final Entry e = byName.get(transformedName);
            if (e != null && !VERIFY) {
                final byte[] kept = read(e);
                if (crc(kept) == e.crc) {
                    found = true;
                    hits.incrementAndGet();
                    hit.set(transformedName);
                    onHit.transform(name, transformedName, kept);
                    if (!settled && Thread.currentThread() != ahead) {
                        selectMixins();
                    }
                    return kept;
                }
                damaged.incrementAndGet();
            }
            if (Arrays.equals(bytes, STUB)) {
                try {
                    bytes = loader.getClassBytes(name);
                } catch (IOException unreadable) {
                    bytes = null;
                }
            }
            misses.incrementAndGet();
            if (recording || VERIFY) {
                trip = new Trip(name, bytes);
                trips.get().put(transformedName, trip);
            }
            return bytes;
        }
    }

    private static boolean isStateful(String transformer) {
        if (transformer.startsWith(OWN)) {
            return false;
        }
        for (String prefix : STATEFUL) {
            if (transformer.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Mixin picks its configurations on the first class of each phase that reaches it. This keeps that moment. */
    private void selectMixins() {
        final MixinEnvironment phase = MixinEnvironment.getCurrentEnvironment();
        if (phase == mixinPhase && Mixins.getUnvisitedCount() == 0) {
            return;
        }
        mixinPhase = phase;
        final List<IClassTransformer> now = loader.rfb$getMutableTransformers();
        if (now.size() != mixinSize) {
            final List<IClassTransformer> found = new ArrayList<IClassTransformer>();
            for (IClassTransformer t : now) {
                if (MIXIN.equals(t.getClass().getName())) {
                    found.add(t);
                }
            }
            mixin = found.toArray(new IClassTransformer[0]);
            mixinSize = now.size();
        }
        for (IClassTransformer t : mixin) {
            t.transform("akashic.vault.Nothing", "akashic.vault.Nothing", NOTHING);
        }
    }

    /** RetroFuturaBootstrap's own transformers have nothing to do on a class from the vault. */
    private static final class Gate implements RfbClassTransformer {
        private final RfbClassTransformerHandle handle;
        private final RfbClassTransformer delegate;
        private final ThreadLocal<String> hit;

        Gate(RfbClassTransformerHandle handle, ThreadLocal<String> hit) {
            this.handle = handle;
            this.delegate = handle.transformer();
            this.hit = hit;
        }

        @Override
        public String id() {
            return delegate.id();
        }

        @Override
        public String[] sortAfter() {
            return delegate.sortAfter();
        }

        @Override
        public String[] sortBefore() {
            return delegate.sortBefore();
        }

        @Override
        public String[] additionalExclusions() {
            return handle.exclusions().toArray(new String[0]);
        }

        @Override
        public boolean shouldTransformClass(ExtensibleClassLoader l, Context c, Manifest m, String name, ClassNodeHandle node) {
            return !name.equals(hit.get()) && delegate.shouldTransformClass(l, c, m, name, node);
        }

        @Override
        public void transformClass(ExtensibleClassLoader l, Context c, Manifest m, String name, ClassNodeHandle node) {
            delegate.transformClass(l, c, m, name, node);
        }

        @Override
        public boolean transformClassIfNeeded(ExtensibleClassLoader l, Context c, Manifest m, String name, ClassNodeHandle node) {
            return delegate.transformClassIfNeeded(l, c, m, name, node);
        }
    }

    /** The last step before the class is defined: here its bytes are final. */
    private final class Tail implements RfbClassTransformer {
        @Override
        public String id() {
            return "akashic-class-vault";
        }

        @Override
        public boolean shouldTransformClass(ExtensibleClassLoader l, Context c, Manifest m, String name, ClassNodeHandle node) {
            if (name.equals(hit.get())) {
                hit.remove();
                return false;
            }
            final Trip trip = recording || VERIFY ? trips.get().remove(name) : null;
            if (trip == null || trip.raw == null) {
                return false;
            }
            final byte[] bytes = node.computeBytes();
            if (bytes == null) {
                return false;
            }
            if (recording) {
                if (trip.stateful) {
                    skipped.incrementAndGet();
                } else {
                    queue.add(new Record(trip.original, name, trip.raw, bytes));
                }
            } else if (byName.containsKey(name)) {
                compare(name, read(byName.get(name)), bytes);
            }
            return false;
        }

        @Override
        public void transformClass(ExtensibleClassLoader l, Context c, Manifest m, String name, ClassNodeHandle node) {
            // Never asked for.
        }
    }

    private void compare(String name, byte[] kept, byte[] fresh) {
        if (Arrays.equals(kept, fresh)) {
            same.incrementAndGet();
            return;
        }
        different.incrementAndGet();
        try {
            final File folder = new File(home, "cache/akashic-thepatcher/class-vault-differences");
            folder.mkdirs();
            Files.write(new File(folder, name + ".a.class").toPath(), kept);
            Files.write(new File(folder, name + ".b.class").toPath(), fresh);
        } catch (IOException ignored) {
            // Only a help for whoever runs the self check.
        }
    }

    // ---- writing -------------------------------------------------------------------------------------------------

    private void write() {
        final File part = new File(file.getPath() + ".part");
        try {
            Files.createDirectories(part.getParentFile().toPath());
            final Map<String, Entry> index = new LinkedHashMap<String, Entry>();
            final Map<String, String[]> parents = new HashMap<String, String[]>();
            final Map<String, Boolean> signedJars = new HashMap<String, Boolean>();
            final List<String> after = new ArrayList<String>(pack);
            long at = 0;
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(part), 1 << 18))) {
                at = writeClasses(out, at, index, parents, signedJars);
                // As the start left the configuration: the first one after an update writes the new mods' files.
                after.addAll(VaultKey.config(home));
                writeIndex(out, at, after, index, parents);
            }
            Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(inUse.toPath());
            BundleLog.info("Class vault: " + index.size() + " classes kept for the next start (" + (at >> 20) + " MB), "
                + skipped + " left to the transformers.");
            add(at, after, index, parents, signedJars);
        } catch (InterruptedException interrupted) {
            part.delete();
        } catch (IOException | RuntimeException error) {
            part.delete();
            BundleLog.info("Class vault: not saved (" + error + ").");
        }
    }

    /** Writes classes from the queue until END and returns where the next one would go. */
    private long writeClasses(DataOutputStream out, long at, Map<String, Entry> index, Map<String, String[]> parents,
        Map<String, Boolean> signedJars) throws IOException, InterruptedException {
        for (Record r; (r = queue.take()) != END;) {
            if (at + r.bytes.length > Integer.MAX_VALUE - (1 << 26) || !lasting(r)) {
                skipped.incrementAndGet();
                continue;
            }
            final ClassReader reader = new ClassReader(r.bytes);
            final String[] interfaces = reader.getInterfaces();
            final String[] all = Arrays.copyOf(interfaces, interfaces.length + 1);
            all[interfaces.length] = reader.getSuperName();
            parents.put(r.name, all);
            index.put(r.name, new Entry(r.original, r.name, at, r.bytes.length, crc(r.bytes), signed(r.original, signedJars), null));
            out.write(r.bytes);
            at += r.bytes.length;
        }
        return at;
    }

    private void writeIndex(DataOutputStream out, long at, List<String> after, Map<String, Entry> index, Map<String, String[]> parents)
        throws IOException {
        out.writeInt(after.size());
        for (String line : after) {
            out.writeUTF(line);
        }
        out.writeInt(index.size());
        final Map<String, Set<String>> outside = new HashMap<String, Set<String>>();
        for (Entry e : index.values()) {
            out.writeUTF(e.original);
            out.writeUTF(e.name);
            out.writeLong(e.offset);
            out.writeInt(e.length);
            out.writeInt(e.crc);
            out.writeBoolean(e.signed);
            out.writeUTF(String.join(",", outside(e.name, parents, outside)));
        }
        out.writeLong(at);
        out.writeLong(MAGIC);
    }

    /** The classes loaded since the start-up take the place of the index, and a new index follows them. */
    private void add(long at, List<String> after, Map<String, Entry> index, Map<String, String[]> parents, Map<String, Boolean> signedJars)
        throws IOException, InterruptedException {
        final int before = index.size();
        final ByteArrayOutputStream more = new ByteArrayOutputStream(1 << 20);
        final long end;
        try (DataOutputStream out = new DataOutputStream(more)) {
            end = writeClasses(out, at, index, parents, signedJars);
            writeIndex(out, end, after, index, parents);
        }
        if (index.size() == before) {
            return;
        }
        // Until this is done the file has no index: a game that dies here records again on the next start.
        Files.write(inUse.toPath(), new byte[0]);
        try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
            out.seek(at);
            out.write(more.toByteArray());
            out.setLength(out.getFilePointer());
        }
        Files.deleteIfExists(inUse.toPath());
        BundleLog.info("Class vault: " + (index.size() - before) + " classes of the world entry added.");
    }

    /**
     * What loading this class needs besides the vault. The second thread only loads a class once all of it is there: it
     * must never run a transformer, which could wait for a class that the game is initialising while the game waits for
     * the loader.
     */
    private Set<String> outside(String name, Map<String, String[]> parents, Map<String, Set<String>> known) {
        Set<String> outside = known.get(name);
        if (outside == null) {
            final String[] all = parents.get(name);
            outside = new TreeSet<String>();
            if (all == null) {
                if (loader.findCachedClass(name) != null) {
                    outside.add(name);
                }
            } else {
                for (String parent : all) {
                    if (parent != null) {
                        outside.addAll(outside(parent.replace('/', '.'), parents, known));
                    }
                }
            }
            known.put(name, outside);
        }
        return outside;
    }

    private static String[] split(String names) {
        return names.isEmpty() ? NONE : names.split(",");
    }

    private boolean signed(String original, Map<String, Boolean> known) throws IOException {
        final URL url = loader.findResource(original.replace('.', '/') + ".class");
        if (url == null || !(url.openConnection() instanceof JarURLConnection)) {
            return false;
        }
        final JarURLConnection connection = (JarURLConnection) url.openConnection();
        final String jar = connection.getJarFileURL().toString();
        Boolean signed = known.get(jar);
        if (signed == null) {
            signed = connection.getJarFile().stream().anyMatch(f -> f.getName().matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC)"));
            known.put(jar, signed);
        }
        return signed;
    }

    /**
     * False if a transformer has to see the class on every start, or if the finished class mentions something that will
     * not exist, or will have another name, on the next one.
     */
    private boolean lasting(Record r) {
        if (mentions(r.bytes, NEW_EACH_START) || mentions(r.raw, NOTED)) {
            return false;
        }
        final Set<String> added = classes(r.bytes);
        added.removeAll(classes(r.raw));
        for (String name : added) {
            if (loader.findResource(name + ".class") == null && loader.getResource(name + ".class") == null
                && !name.startsWith("net/minecraft/")) {
                return false;
            }
        }
        return true;
    }

    private static boolean mentions(byte[] bytes, String[] texts) {
        for (String text : texts) {
            if (indexOf(bytes, text) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> classes(byte[] bytes) {
        final Set<String> names = new HashSet<String>();
        final ClassReader reader = new ClassReader(bytes);
        final char[] buffer = new char[reader.getMaxStringLength()];
        for (int i = 1; i < reader.getItemCount(); i++) {
            final int at = reader.getItem(i);
            if (at > 0 && bytes[at - 1] == 7) {
                final String name = reader.readUTF8(at, buffer);
                if (name != null && !name.startsWith("[")) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    private static int indexOf(byte[] in, String text) {
        final byte[] what = text.getBytes(StandardCharsets.US_ASCII);
        search:
        for (int i = 0; i <= in.length - what.length; i++) {
            for (int j = 0; j < what.length; j++) {
                if (in[i + j] != what[j]) {
                    continue search;
                }
            }
            return i;
        }
        return -1;
    }

    // ---- loading ahead ---------------------------------------------------------------------------------------------

    private void loadAhead() {
        try {
            while (!stop && !constructing()) {
                Thread.sleep(5);
            }
        } catch (InterruptedException interrupted) {
            return;
        }
        settled = true;
        Collection<Entry> todo = byName.values();
        while (!todo.isEmpty()) {
            final List<Entry> later = new ArrayList<Entry>();
            for (Entry e : todo) {
                if (stop) {
                    return;
                }
                if (loader.findCachedClass(e.name) == null && !loadAhead(e)) {
                    later.add(e);
                }
            }
            if (later.size() == todo.size()) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException interrupted) {
                    return;
                }
            }
            todo = later;
        }
    }

    /** False if the game has to load something else first. */
    private boolean loadAhead(Entry e) {
        for (String name : e.outside) {
            if (loader.findCachedClass(name) == null) {
                return false;
            }
        }
        try {
            loader.loadClass(e.name);
            loadedAhead.incrementAndGet();
        } catch (ClassNotFoundException | LinkageError notNow) {
            // The game meets the same problem if it needs the class, and reports it.
        }
        return true;
    }

    /** Loads a class without running a transformer. False if it is not here, or needs one that is not loaded yet. */
    boolean loadKept(String name) {
        final Entry e = recording || VERIFY ? null : byName.get(name);
        return e != null && (loader.findCachedClass(name) != null || loadAhead(e));
    }

    /** The world entry warm-up has loaded its classes, or never will. */
    synchronized void close() {
        if (recording) {
            recording = false;
            queue.add(END);
        }
    }

    /** Forge has begun to construct mods, so the late mixin configurations are in place. */
    private boolean constructing() {
        final Class<?> forge = loader.findCachedClass("cpw.mods.fml.common.Loader");
        if (forge == null || loader.findCachedClass("cpw.mods.fml.common.LoaderState") == null) {
            return false;
        }
        try {
            final Object instance = field(forge, "instance", null);
            final Object controller = instance == null ? null : field(forge, "modController", instance);
            final Object state = controller == null ? null : field(controller.getClass(), "state", controller);
            return state != null && ((Enum<?>) state).ordinal() >= 2 && field(controller.getClass(), "activeContainer", controller) != null;
        } catch (ReflectiveOperationException | ClassCastException changed) {
            stop = true;
            return false;
        }
    }

    private static Object field(Class<?> type, String name, Object from) throws ReflectiveOperationException {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }

    /** The loading is over. */
    void finish() {
        stop = true;
        if (recording) {
            queue.add(END);
        } else {
            inUse.delete();
            BundleLog.info("Class vault: " + hits + " classes from the vault (" + loadedAhead + " loaded ahead), " + misses
                + " transformed, " + damaged + " damaged" + (VERIFY ? ", self check " + same + " equal, " + different + " different" : "") + ".");
        }
    }
}
