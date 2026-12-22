package com.akashic.thepatcher.module.startupspeed;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32C;

/**
 * What the finished classes depend on: the Java version, the libraries, the mods and the configuration. Jars count by
 * name, size and date; configuration files by content, without comments (several mods write the date into them on every
 * start). Files that only hold the player's own settings do not count. Counting one too many only costs a slower start.
 */
final class VaultKey {

    private static final String[] TEXT = {".cfg", ".properties", ".json", ".json5", ".toml", ".conf", ".config", ".ini", ".xml"};
    private static final String[] PLAYER = {"nei/", "mobsinfo/", "draconicevolution/", "bogosorter/", "futura3d/players/", "amcinematics/",
        "angelica-options.json", "splash.properties", "shaders.properties", "thaumcraftmobaspects/", "enderio/", "appliedenergistics2/recipes/",
        "invtweaks", "iguanatinkertweaks/restrictions.cfg"};

    private VaultKey() {
    }

    /** One line for each thing that counts, without the configuration. */
    static List<String> pack(List<URL> libraries, File home) throws IOException {
        final List<String> key = new ArrayList<String>();
        key.add("java " + System.getProperty("java.vm.version") + " on " + System.getProperty("os.name"));
        for (String name : new TreeSet<String>(System.getProperties().stringPropertyNames())) {
            if (name.startsWith("akashic.") && !name.startsWith("akashic.classVault.") || name.startsWith("fml.") || name.startsWith("mixin.")) {
                key.add("-D" + name + "=" + System.getProperty(name));
            }
        }
        for (URL url : libraries) {
            if ("file".equals(url.getProtocol())) {
                final File library = file(url);
                key.add(stamp(library.getName(), library));
            }
        }
        final Path mods = home.toPath().resolve("mods");
        for (File file : files(mods)) {
            // Two mods rewrite data files in here on every start; those are not jars.
            if (file.getName().endsWith(".jar") || mods.toFile().equals(file.getParentFile())) {
                key.add(stamp("mods/" + relative(mods, file), file));
            }
        }
        return key;
    }

    /** One line for each configuration file. */
    static List<String> config(File home) throws IOException {
        final List<String> key = new ArrayList<String>();
        final Path config = home.toPath().resolve("config");
        for (File file : files(config)) {
            final String name = relative(config, file);
            if (file.length() < 1 << 20 && counts(name.toLowerCase(Locale.ROOT))) {
                key.add("config/" + name + " " + Integer.toHexString(content(file)));
            }
        }
        return key;
    }

    /** Forge's configuration files count without the order of their lines, which some mods write differently each time. */
    private static int content(File file) throws IOException {
        final boolean forge = file.getName().endsWith(".cfg");
        final List<String> lines = new ArrayList<String>();
        final Deque<String> sections = new ArrayDeque<String>();
        for (String line : new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1).split("\n")) {
            final String text = line.trim();
            if (text.isEmpty() || text.charAt(0) == '#' || text.charAt(0) == ';' || text.startsWith("//")) {
                continue;
            }
            if (forge && (text.equals("}") || text.equals(">"))) {
                sections.poll();
                continue;
            }
            lines.add(forge ? sections + text : text);
            if (forge && (text.endsWith("{") || text.endsWith("<"))) {
                sections.push(text);
            }
        }
        if (forge) {
            Collections.sort(lines);
        }
        final CRC32C crc = new CRC32C();
        for (String line : lines) {
            final byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
            crc.update(bytes, 0, bytes.length);
            crc.update(0);
        }
        return (int) crc.getValue();
    }

    private static File file(URL url) {
        try {
            return new File(url.toURI());
        } catch (URISyntaxException | IllegalArgumentException odd) {
            return new File(url.getPath());
        }
    }

    private static String relative(Path folder, File file) {
        return folder.relativize(file.toPath()).toString().replace('\\', '/');
    }

    private static boolean counts(String name) {
        for (String prefix : PLAYER) {
            if (name.startsWith(prefix)) {
                return false;
            }
        }
        for (String end : TEXT) {
            if (name.endsWith(end)) {
                return true;
            }
        }
        return false;
    }

    private static List<File> files(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return Collections.emptyList();
        }
        try (Stream<Path> all = Files.walk(folder)) {
            return all.filter(Files::isRegularFile).sorted().map(Path::toFile).collect(Collectors.toCollection(ArrayList::new));
        }
    }

    private static String stamp(String name, File file) {
        return name + " " + file.length() + " " + file.lastModified();
    }
}
