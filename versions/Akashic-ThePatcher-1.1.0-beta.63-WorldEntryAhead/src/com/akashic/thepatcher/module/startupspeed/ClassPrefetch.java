package com.akashic.thepatcher.module.startupspeed;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.akashic.thepatcher.module.worldentry.WorldEntryWarmup;
import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Reads class files ahead of the loading thread. The names of the classes that the last start loaded, in order, are kept
 * in cache/akashic-thepatcher/startup-classes-v1.gz; worker threads ask LaunchClassLoader for their original bytes, which
 * it keeps in its own cache as it always does. Only reading and unpacking moves to the workers: transforming and
 * defining classes stay where they were, in the same order.
 *
 * A name is only asked for once its file is on the class path, so nothing is ever remembered as missing by mistake.
 * Kill-switch: -Dakashic.classPrefetch.disable=true.
 */
final class ClassPrefetch implements IClassTransformer {

    static final String DISABLE = "akashic.classPrefetch.disable";
    private static final String LIST = "cache/akashic-thepatcher/startup-classes-v1.gz";
    private static final int MAX_NAMES = 120000;
    private static final long GIVE_UP_MS = 10 * 60 * 1000L;

    private final LaunchClassLoader loader;
    private final File file;
    private final Set<String> seen = Collections.synchronizedSet(new LinkedHashSet<String>(65536));
    private volatile boolean finished;

    private ClassPrefetch(LaunchClassLoader loader, File file) {
        this.loader = loader;
        this.file = file;
    }

    private static ClassPrefetch instance;
    private static volatile ClassVault vault;

    static void vault(LaunchClassLoader loader) {
        if (Boolean.getBoolean("akashic.classVault.disable") || instance == null) {
            BundleLog.info("Class vault: disabled.");
            return;
        }
        final String java = System.getProperty("java.specification.version");
        if (java.startsWith("1.") || Integer.parseInt(java) < 21) {
            BundleLog.info("Class vault: needs Java 21, this is " + java + ".");
            return;
        }
        try {
            vault = ClassVault.start(loader, Launch.minecraftHome == null ? new File(".") : Launch.minecraftHome, instance);
        } catch (Exception | LinkageError unsupported) {
            BundleLog.error("Class vault could not start; every class is transformed as before.", unsupported);
        }
    }

    static String start(final LaunchClassLoader loader, List<IClassTransformer> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            return "disabled";
        }
        final File home = Launch.minecraftHome == null ? new File(".") : Launch.minecraftHome;
        final ClassPrefetch prefetch = new ClassPrefetch(loader, new File(home, LIST));
        final List<String> names = prefetch.read();
        transformers.add(0, prefetch);
        instance = prefetch;
        final int workers = names.isEmpty() ? 0 : Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() - 2));
        final AtomicInteger next = new AtomicInteger();
        for (int i = 0; i < workers; i++) {
            daemon("Akashic-ClassPrefetch-" + (i + 1), () -> prefetch.work(names, next));
        }
        daemon("Akashic-ClassPrefetch-Recorder", () -> prefetch.record(names));
        return names.size() + " classes, " + workers + " threads";
    }

    private static void daemon(String name, Runnable task) {
        final Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (!finished && bytes != null && name != null) {
            seen.add(name);
        }
        return bytes;
    }

    private void work(List<String> names, AtomicInteger next) {
        List<String> later = new ArrayList<String>();
        for (int i; !finished && (i = next.getAndIncrement()) < names.size();) {
            if (!fetch(names.get(i))) {
                later.add(names.get(i));
            }
        }
        // Mods outside the core are added to the class path later on.
        int sources = -1;
        while (!finished && !later.isEmpty()) {
            final int now = loader.getSources().size();
            if (now == sources) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException stop) {
                    return;
                }
                continue;
            }
            sources = now;
            final List<String> missing = new ArrayList<String>();
            for (String name : later) {
                if (finished) {
                    return;
                }
                if (!fetch(name)) {
                    missing.add(name);
                }
            }
            later = missing;
        }
    }

    private boolean fetch(String name) {
        final ClassVault kept = vault;
        if (seen.contains(name) || kept != null && kept.holds(name)) {
            return true;
        }
        try {
            if (loader.findResource(name.replace('.', '/') + ".class") == null) {
                return false;
            }
            loader.getClassBytes(name);
        } catch (IOException | RuntimeException unreadable) {
            // The loading thread will meet the same problem and report it.
        }
        return true;
    }

    /** Waits for the end of the start-up and keeps the list for the next one. */
    private void record(List<String> previous) {
        final long limit = System.currentTimeMillis() + GIVE_UP_MS;
        try {
            while (!started()) {
                Thread.sleep(500);
                if (System.currentTimeMillis() > limit) {
                    finished = true;
                    return;
                }
            }
            finished = true;
            final ClassVault kept = vault;
            if (kept != null) {
                kept.finish();
            }
            WorldEntryWarmup.start(loader, Launch.minecraftHome == null ? new File(".") : Launch.minecraftHome,
                name -> kept != null && kept.loadKept(name), () -> {
                    if (kept != null) {
                        kept.close();
                    }
                });
            final List<String> names;
            synchronized (seen) {
                names = new ArrayList<String>(seen);
                seen.clear();
            }
            if (names.size() <= MAX_NAMES && !new HashSet<String>(names).equals(new HashSet<String>(previous))) {
                write(names);
            }
        } catch (InterruptedException stop) {
            finished = true;
        } catch (IOException | RuntimeException error) {
            finished = true;
            BundleLog.info("Class prefetch: the class list was not saved (" + error + ").");
        }
    }

    /** Forge has finished loading. Asks Forge only once Forge's own loader exists. */
    private boolean started() {
        if (!seen.contains("cpw.mods.fml.common.event.FMLLoadCompleteEvent")) {
            return false;
        }
        try {
            final Class<?> forge = Class.forName("cpw.mods.fml.common.Loader", false, loader);
            final Object instance = forge.getMethod("instance").invoke(null);
            final Class<?> states = Class.forName("cpw.mods.fml.common.LoaderState", false, loader);
            final Object available = states.getField("AVAILABLE").get(null);
            return Boolean.TRUE.equals(forge.getMethod("hasReachedState", states).invoke(instance, available));
        } catch (ReflectiveOperationException | LinkageError unexpected) {
            return false;
        }
    }

    private List<String> read() {
        final List<String> names = new ArrayList<String>();
        if (file.isFile()) {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(new FileInputStream(file)), StandardCharsets.UTF_8))) {
                for (String line; (line = in.readLine()) != null && names.size() < MAX_NAMES;) {
                    names.add(line);
                }
            } catch (IOException damaged) {
                names.clear();
            }
        }
        return names;
    }

    private void write(List<String> names) throws IOException {
        final File folder = file.getParentFile();
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("cannot create " + folder);
        }
        final File part = new File(folder, file.getName() + ".part");
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
            new GZIPOutputStream(new FileOutputStream(part)), StandardCharsets.UTF_8))) {
            for (String name : names) {
                out.write(name);
                out.write('\n');
            }
        }
        Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        BundleLog.info("Class prefetch: " + names.size() + " class names saved for the next start.");
    }
}
