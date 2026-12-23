package com.akashic.thepatcher.module.worldentry;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.net.ssl.SSLContext;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Does before the first world, in the background, the work that the pack otherwise leaves for its first seconds.
 *
 * About 3,500 classes and 50 textures are loaded for the first time after the player clicks the server button. Here one
 * low priority thread loads them, in three steps:
 *   while the game still builds its textures, before the menu: the classes that the class vault keeps finished. No class
 *   transformer runs for them, so they cannot get in the way of the loading. On most starts that is nearly all;
 *   at the menu and on the connection screen: the other classes, which go through the transformers;
 *   at the menu: textures, and Java's check of the loaded classes.
 * It stops between two classes or textures as soon as a world opens, and goes on if the player returns to the menu.
 *
 * Two things stay where they were, although they would fit here. NEI's plugins: some ask for the player's name while
 * they start, and Thaumcraft's recipes would be missing from NEI for the whole session. Thaumcraft's item table: NEI
 * adds two spawn eggs when it starts, and they would be missing from the table.
 *
 * Which classes and textures: the list inside this JAR, in the order a world first needs them, for the player who clicks
 * at once. Then the ones this PC needed in earlier worlds, kept in cache/akashic-thepatcher: until beta.70 those of the
 * first three minutes, now also what a base or another dimension loads later. A name that does not exist in the pack is
 * skipped.
 *
 * Client only. Kill-switches: -Dakashic.worldEntryWarmup.disable=true (all),
 * -Dakashic.worldEntryWarmup.{classes,textures}=false (one part).
 */
public final class WorldEntryWarmup {

    static final String DISABLE = "akashic.worldEntryWarmup.disable";
    private static final String PART = "akashic.worldEntryWarmup.";
    private static final String SHIPPED = "/assets/akashicthepatcher/world-entry.txt.gz";
    private static final String LEARNED = "cache/akashic-thepatcher/world-entry-v1.txt.gz";
    private static final int MAX_NAMES = 20000;
    /** After entering a world, when to keep what was loaded since: the first covers a short visit. */
    private static final long[] KEEP_AFTER_MS = {45_000L, 180_000L};
    private static final long KEEP_EVERY_MS = 420_000L;
    /** They stay on the graphics card. */
    private static final int MAX_TEXTURES = 1500;
    private static final String TEXTURE = "texture ";
    private static final long FRAME_NS = 5_000_000L;
    private static final int SMOOTH_FRAMES = 20;
    private static final long GIVE_UP_MS = 60_000L;
    /** Slow static initialisers that only do arithmetic or open a library: safe on any thread. */
    private static final String[] INITIALISE = {
        "DistantHorizons.libraries.joml.MemUtil", "org.blockartistry.mod.DynSurround.util.MathStuff"};

    private final LaunchClassLoader loader;
    private final File learned;
    private final Set<String> names = new LinkedHashSet<String>();
    private final Set<String> textures = new LinkedHashSet<String>();
    private final Predicate<String> kept;
    private final Runnable classesDone;
    private GameAccess game;

    private WorldEntryWarmup(LaunchClassLoader loader, File home, Predicate<String> kept, Runnable classesDone) {
        this.loader = loader;
        this.kept = kept;
        this.classesDone = classesDone;
        this.learned = new File(home, LEARNED);
    }

    /**
     * Called once by ClassPrefetch, on its own thread, when Forge has finished loading.
     *
     * @param kept loads a class that needs no transformer, false for any other
     * @param classesDone to run once this has loaded all its classes, or will not
     */
    public static void start(LaunchClassLoader loader, File home, Predicate<String> kept, Runnable classesDone) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("World entry warm-up disabled by -D" + DISABLE + "=true.");
            classesDone.run();
            return;
        }
        final WorldEntryWarmup warmup = new WorldEntryWarmup(loader, home, kept, classesDone);
        final Thread worker = new Thread(warmup::run, "Akashic-WorldEntryWarmup");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
    }

    private static boolean on(String part) {
        return !"false".equalsIgnoreCase(System.getProperty(PART + part));
    }

    private void run() {
        try {
            readLists();
            final List<Class<?>> loaded = new ArrayList<Class<?>>();
            final long start = System.nanoTime();
            if (on("classes")) {
                loadKept(loaded);
            }
            final int early = loaded.size();
            BundleLog.info("World entry warm-up: " + early + " of " + names.size() + " listed classes ready before the menu ("
                + since(start) + " ms).");

            game = new GameAccess(loader);
            final Thread keeper = new Thread(this::keep, "Akashic-WorldEntryRecorder");
            keeper.setDaemon(true);
            keeper.setPriority(Thread.MIN_PRIORITY);
            keeper.start();
            await(game::noWorld);
            final long menu = System.nanoTime();
            if (on("classes")) {
                for (String name : INITIALISE) {
                    initialise(name);
                }
                loadOthers(loaded);
            }
            classesDone.run();
            if (on("classes")) {
                prepareEncryption();
            }
            final long classes = since(menu);
            final int drawn = on("textures") ? loadTextures() : 0;
            check(loaded);
            BundleLog.info("World entry warm-up: " + (loaded.size() - early) + " more classes in " + classes + " ms, " + drawn
                + " textures, all ready " + since(menu) + " ms after the menu opened.");
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unexpected) {
            BundleLog.error("World entry warm-up stopped; the game loads the rest when it needs it, as before.", unexpected);
        } finally {
            classesDone.run();
        }
    }

    private static long since(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private static void await(BooleanSupplier moment) throws InterruptedException {
        while (!moment.getAsBoolean()) {
            Thread.sleep(50);
        }
    }

    // ---- classes -------------------------------------------------------------------------------------------------

    /** Includes the ones that ClassPrefetch or the game already loaded: they still need the check. */
    private void loadKept(List<Class<?>> loaded) {
        for (String name : names) {
            if (loader.findCachedClass(name) == null) {
                kept.test(name);
            }
            final Class<?> type = loader.findCachedClass(name);
            if (type != null) {
                loaded.add(type);
            }
        }
    }

    private void loadOthers(List<Class<?>> loaded) throws InterruptedException {
        for (String name : names) {
            if (loader.findCachedClass(name) != null || !exists(name)) {
                continue;
            }
            await(game::noWorld);
            try {
                loaded.add(Class.forName(name, false, loader));
            } catch (ClassNotFoundException | LinkageError | RuntimeException absent) {
                // The game meets the same problem if it ever asks for this class.
            }
        }
    }

    /** Asking for the methods makes Java check the class now, without running any of its code. */
    private void check(List<Class<?>> loaded) throws InterruptedException {
        for (Class<?> type : loaded) {
            await(game::noWorld);
            try {
                type.getDeclaredMethods();
            } catch (LinkageError | RuntimeException absent) {
                // Mentions a mod that is not installed.
            }
        }
    }

    /** Java's own part of a login: secure connections and the ciphers. Nothing is sent. */
    private static void prepareEncryption() {
        try {
            SSLContext.getDefault().getSocketFactory().getDefaultCipherSuites();
            Cipher.getInstance("RSA");
            Cipher.getInstance("AES/CFB8/NoPadding");
            KeyFactory.getInstance("RSA");
            KeyGenerator.getInstance("AES").generateKey();
        } catch (GeneralSecurityException | RuntimeException unavailable) {
            // The login reports it if it matters.
        }
    }

    private boolean exists(String name) {
        return loader.findResource(name.replace('.', '/') + ".class") != null;
    }

    private void initialise(String name) throws InterruptedException {
        await(game::noWorld);
        try {
            if (exists(name)) {
                Class.forName(name, true, loader);
            }
        } catch (ClassNotFoundException | LinkageError | RuntimeException absent) {
            BundleLog.info("World entry warm-up: " + name + " did not initialise (" + absent + ").");
        }
    }

    // ---- textures ------------------------------------------------------------------------------------------------

    /** A few at a time between two frames, so that the menu keeps moving. */
    private int loadTextures() throws InterruptedException, ReflectiveOperationException {
        final Iterator<String> next = textures.iterator();
        final AtomicInteger count = new AtomicInteger();
        while (next.hasNext()) {
            await(game::idleAtMenu);
            game.onClientThread(() -> {
                final long until = System.nanoTime() + FRAME_NS;
                do {
                    try {
                        if (game.loadTexture(next.next())) {
                            count.incrementAndGet();
                        }
                    } catch (ReflectiveOperationException | RuntimeException unreadable) {
                        // The game meets the same problem if it ever draws this one.
                    }
                } while (next.hasNext() && System.nanoTime() - until < 0);
                return null;
            });
            Thread.sleep(20);
        }
        return count.get();
    }

    // ---- what this PC needs --------------------------------------------------------------------------------------

    /** Notes what the worlds load, for the next start. */
    private void keep() {
        try {
            while (game.idleAtMenu() || !game.menuSeen()) {
                Thread.sleep(50);
            }
            long left = System.nanoTime();
            final Set<String> classesBefore = game.loadedClasses();
            final Set<String> texturesBefore = game.loadedTextures();
            while (!game.inWorld()) {
                if (game.idleAtMenu()) {
                    left = System.nanoTime();
                }
                Thread.sleep(20);
            }
            logTimes(left);
            final Set<String> kept = new TreeSet<String>();
            int pictures = textures.size();
            for (int round = 0;; round++) {
                Thread.sleep(round == 0 ? KEEP_AFTER_MS[0] : round == 1 ? KEEP_AFTER_MS[1] - KEEP_AFTER_MS[0] : KEEP_EVERY_MS);
                // Entered before the menu part was done: by now the world itself has loaded the rest.
                classesDone.run();
                final Set<String> found = new TreeSet<String>();
                for (String name : game.loadedClasses()) {
                    if (!classesBefore.contains(name) && !names.contains(name) && !kept.contains(name) && exists(name)) {
                        found.add(name);
                    }
                }
                for (String location : game.loadedTextures()) {
                    if (pictures < MAX_TEXTURES && !texturesBefore.contains(location) && !textures.contains(location)
                        && !kept.contains(TEXTURE + location)) {
                        found.add(TEXTURE + location);
                        pictures++;
                    }
                }
                if (!found.isEmpty()) {
                    kept.addAll(found);
                    write(found);
                }
            }
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        } catch (IOException | ReflectiveOperationException | RuntimeException error) {
            BundleLog.info("World entry warm-up: the list for the next start was not saved (" + error + ").");
        }
    }

    /** One line in the log that tells a slow connection from a slow computer. */
    private void logTimes(long left) throws InterruptedException, ReflectiveOperationException {
        final long received = since(left);
        do {
            game.awaitFrame();
        } while (game.inWorld() && !game.playing());
        final long shown = since(left);
        final long[] frames = new long[SMOOTH_FRAMES];
        for (int i = 0; since(left) < GIVE_UP_MS; i++) {
            game.awaitFrame();
            final long now = System.nanoTime();
            final long before = frames[i % SMOOTH_FRAMES];
            frames[i % SMOOTH_FRAMES] = now;
            if (i >= SMOOTH_FRAMES && now - before < TimeUnit.SECONDS.toNanos(1)) {
                break;
            }
            Thread.sleep(5);
        }
        BundleLog.info("World entry times, counted from the end of the menu: connected and logged in after " + received + " ms, world open after "
            + shown + " ms, first second with " + SMOOTH_FRAMES + " frames over after " + since(left) + " ms.");
    }

    private void readLists() {
        read(WorldEntryWarmup.class.getResourceAsStream(SHIPPED), "the list in the JAR");
        if (learned.isFile()) {
            try {
                read(new FileInputStream(learned), learned.getName());
            } catch (IOException gone) {
                BundleLog.info("World entry warm-up: " + learned.getName() + " cannot be read (" + gone + ").");
            }
        }
    }

    private void read(InputStream list, String what) {
        if (list == null) {
            return;
        }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(list), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null && names.size() < MAX_NAMES;) {
                if (line.startsWith(TEXTURE)) {
                    textures.add(line.substring(TEXTURE.length()));
                } else if (!line.isEmpty()) {
                    names.add(line);
                }
            }
        } catch (IOException damaged) {
            BundleLog.info("World entry warm-up: " + what + " is damaged (" + damaged + ").");
        }
    }

    /** Adds to what earlier starts learned. */
    private void write(Collection<String> found) throws IOException {
        final Set<String> all = new TreeSet<String>(found);
        if (learned.isFile()) {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(new FileInputStream(learned)), StandardCharsets.UTF_8))) {
                for (String line; (line = in.readLine()) != null;) {
                    all.add(line);
                }
            } catch (IOException damaged) {
                all.clear();
                all.addAll(found);
            }
        }
        if (all.size() > MAX_NAMES) {
            return;
        }
        Files.createDirectories(learned.getParentFile().toPath());
        final File part = new File(learned.getPath() + ".part");
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
            new GZIPOutputStream(new FileOutputStream(part)), StandardCharsets.UTF_8))) {
            for (String line : all) {
                out.write(line);
                out.write('\n');
            }
        }
        Files.move(part.toPath(), learned.toPath(), StandardCopyOption.REPLACE_EXISTING);
        BundleLog.info("World entry warm-up: " + found.size() + " more names kept for the next start.");
    }
}
