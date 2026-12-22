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
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Does at the menu, in the background, the work that the pack otherwise leaves for the first seconds in a world.
 *
 * About 3,000 classes and 50 textures are loaded for the first time after the player clicks the server button. Here one
 * low priority thread loads them while the menu is open. It stops between two steps as soon as a connection or a world
 * opens, and goes on if the player returns to the menu.
 *
 * Two things stay where they were, although they would fit here. NEI's plugins: some ask for the player's name while
 * they start, and Thaumcraft's recipes would be missing from NEI for the whole session. Thaumcraft's item table: NEI
 * adds two spawn eggs when it starts, and they would be missing from the table.
 *
 * Which classes and textures: the list inside this JAR plus the ones this PC needed in its first minutes in a world,
 * kept in cache/akashic-thepatcher. A name that does not exist in the pack is skipped.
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
    private static final String TEXTURE = "texture ";
    /** Slow static initialisers that only do arithmetic or open a library: safe on any thread. */
    private static final String[] INITIALISE = {
        "DistantHorizons.libraries.joml.MemUtil", "org.blockartistry.mod.DynSurround.util.MathStuff"};

    private final LaunchClassLoader loader;
    private final File learned;
    private final Set<String> names = new LinkedHashSet<String>();
    private final Set<String> textures = new LinkedHashSet<String>();
    private GameAccess game;

    private WorldEntryWarmup(LaunchClassLoader loader, File home) {
        this.loader = loader;
        this.learned = new File(home, LEARNED);
    }

    /** Called once by ClassPrefetch, on its own thread, when Forge has finished loading. */
    public static void start(LaunchClassLoader loader, File home) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("World entry warm-up disabled by -D" + DISABLE + "=true.");
            return;
        }
        final WorldEntryWarmup warmup = new WorldEntryWarmup(loader, home);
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
            game = new GameAccess(loader);
            final Thread keeper = new Thread(this::keep, "Akashic-WorldEntryRecorder");
            keeper.setDaemon(true);
            keeper.setPriority(Thread.MIN_PRIORITY);
            readLists();
            keeper.start();
            awaitMenu();
            final long start = System.nanoTime();
            int loaded = 0;
            if (on("classes")) {
                loaded = load();
                for (String name : INITIALISE) {
                    initialise(name);
                }
            }
            final int drawn = on("textures") ? loadTextures() : 0;
            BundleLog.info("World entry warm-up: " + loaded + " classes and " + drawn + " textures ready "
                + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + " ms after the menu opened.");
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unexpected) {
            BundleLog.error("World entry warm-up stopped; the game loads the rest when it needs it, as before.", unexpected);
        }
    }

    /** Waits for a menu to be open with no world and no connection on the way. */
    private void awaitMenu() throws InterruptedException {
        while (!game.idleAtMenu()) {
            Thread.sleep(250);
        }
    }

    // ---- classes -------------------------------------------------------------------------------------------------

    private int load() throws InterruptedException {
        final List<Class<?>> loaded = new ArrayList<Class<?>>();
        for (String name : names) {
            awaitMenu();
            if (loader.findCachedClass(name) != null || !exists(name)) {
                continue;
            }
            try {
                loaded.add(Class.forName(name, false, loader));
            } catch (ClassNotFoundException | LinkageError | RuntimeException absent) {
                // The game meets the same problem if it ever asks for this class.
            }
        }
        // Asking for the methods makes Java check the class now, without running any of its code.
        for (Class<?> type : loaded) {
            awaitMenu();
            try {
                type.getDeclaredMethods();
            } catch (LinkageError | RuntimeException absent) {
                // Mentions a mod that is not installed.
            }
        }
        return loaded.size();
    }

    private boolean exists(String name) {
        return loader.findResource(name.replace('.', '/') + ".class") != null;
    }

    private void initialise(String name) throws InterruptedException {
        awaitMenu();
        try {
            if (exists(name)) {
                Class.forName(name, true, loader);
            }
        } catch (ClassNotFoundException | LinkageError | RuntimeException absent) {
            BundleLog.info("World entry warm-up: " + name + " did not initialise (" + absent + ").");
        }
    }

    // ---- textures ------------------------------------------------------------------------------------------------

    /** One texture per step, so that the menu keeps moving. */
    private int loadTextures() throws InterruptedException, ReflectiveOperationException {
        int count = 0;
        for (String location : textures) {
            awaitMenu();
            if ("loaded".equals(game.onClientThread(() -> game.loadTexture(location)))) {
                count++;
            }
            Thread.sleep(30);
        }
        return count;
    }

    // ---- what this PC needs --------------------------------------------------------------------------------------

    /** Notes what the first minutes in a world load, for the next start. */
    private void keep() {
        try {
            while (game.idleAtMenu() || !game.menuSeen()) {
                Thread.sleep(100);
            }
            final Set<String> classesBefore = game.loadedClasses();
            final Set<String> texturesBefore = game.loadedTextures();
            while (!game.inWorld()) {
                Thread.sleep(250);
            }
            long waited = 0;
            for (long moment : KEEP_AFTER_MS) {
                Thread.sleep(moment - waited);
                waited = moment;
                final Set<String> found = new TreeSet<String>();
                for (String name : game.loadedClasses()) {
                    if (!classesBefore.contains(name) && !names.contains(name) && exists(name)) {
                        found.add(name);
                    }
                }
                for (String location : game.loadedTextures()) {
                    if (!texturesBefore.contains(location) && !textures.contains(location)) {
                        found.add(TEXTURE + location);
                    }
                }
                if (!found.isEmpty()) {
                    write(found);
                }
            }
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        } catch (IOException | ReflectiveOperationException | RuntimeException error) {
            BundleLog.info("World entry warm-up: the list for the next start was not saved (" + error + ").");
        }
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
