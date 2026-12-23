package com.akashic.thepatcher.module.profiler;

import java.io.File;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import net.minecraft.launchwrapper.Launch;

/** Which mod a method belongs to, from the jar of its class or from the name Mixin gives to what a mod adds. */
final class Owners {

    static final String GAME = "Minecraft e Forge";
    static final String JAVA = "Java";
    static final String DRIVER = "driver de vídeo";
    /** Libraries: they work for whoever calls them. */
    static final String LIBRARY = "biblioteca";
    /** What the recording itself costs the game. */
    static final String DEBUGGER = "este depurador (só enquanto grava)";

    private static final Pattern MIXIN = Pattern.compile("^[A-Za-z]+\\$[a-z]{3}[0-9a-z]{3}\\$([a-z0-9_]+)\\$");
    private static final Pattern LISTENER = Pattern.compile("^cpw\\.mods\\.fml\\.common\\.eventhandler\\.ASMEventHandler_\\d+_");

    private final Map<String, String> byClass = new HashMap<String, String>();
    private final Map<String, String> byJar = new HashMap<String, String>();
    private final Map<String, String> byId = new HashMap<String, String>();

    Owners() {
        for (ModContainer mod : Loader.instance().getModList()) {
            byId.put(mod.getModId().toLowerCase(java.util.Locale.ROOT), mod.getName());
            final File source = mod.getSource();
            // Several mods can share a jar: the first one is the one it was made for.
            if (source != null && source.isFile() && !byJar.containsKey(source.getName())) byJar.put(source.getName(), mod.getName());
        }
    }

    String of(StackTree.Node node) {
        if (node.method.indexOf('$') > 0) {
            final Matcher mixin = MIXIN.matcher(node.method);
            if (mixin.find() && !mixin.group(1).startsWith("func_")) {
                final String name = byId.get(mixin.group(1));
                return name != null ? name : mixin.group(1);
            }
        }
        String owner = byClass.get(node.type);
        if (owner == null) byClass.put(node.type, owner = find(node.type));
        return owner;
    }

    static boolean isMod(String owner) {
        return owner != GAME && owner != JAVA && owner != DRIVER && owner != LIBRARY;
    }

    /** What a mod adds around a method of the game: below it the game goes on, on its own account. */
    static boolean isWrapper(StackTree.Node node) {
        return node.method.indexOf('$') > 0 && node.type.startsWith("net.minecraft.");
    }

    /** Classes of mods that only pass the calls of the game on to other mods. */
    private static boolean isPassage(String type) {
        return type.startsWith("com.akashic.thepatcher.module.framecost.EventLanes")
            || type.equals("com.akashic.thepatcher.module.framecost.RendererBatches")
            || type.startsWith("com.akashic.thepatcher.module.framecost.Lane_")
            || type.equals("Reika.DragonAPI.ASM.ASMCallsClient")
            || type.startsWith("Reika.DragonAPI.Instantiable.Event.") && type.endsWith("Event");
    }

    private String find(String type) {
        if (type.startsWith("com.akashic.thepatcher.module.profiler.")) return DEBUGGER;
        if (type.startsWith("java.") || type.startsWith("sun.") || type.startsWith("jdk.") || type.startsWith("javax.")
            || type.startsWith("com.sun.")) return JAVA;
        // Angelica passes every OpenGL call of the game on: the call belongs to the one who made it.
        if (type.startsWith("org.lwjgl") || type.startsWith("com.gtnewhorizons.angelica.glsm.")) return DRIVER;
        if (type.startsWith("com.gtnewhorizons.retrofuturabootstrap") || type.startsWith("me.eigenraven.lwjgl3ify.")) return GAME;
        if (type.startsWith("net.minecraft.") || type.startsWith("cpw.mods.fml.")
            || type.startsWith("net.minecraftforge.") || LISTENER.matcher(type).find()
            || type.indexOf('.') < 0 || isPassage(type)) return GAME;
        try {
            int end = type.indexOf('$');
            URL url = Launch.classLoader.getResource((end > 0 ? type.substring(0, end) : type).replace('.', '/') + ".class");
            if (url == null) url = Launch.classLoader.getResource(type.replace('.', '/') + ".class");
            if (url == null || !"jar".equals(url.getProtocol())) return GAME;
            final File file = new File(((JarURLConnection) url.openConnection()).getJarFileURL().toURI());
            final String jar = file.getName();
            final String name = byJar.get(jar);
            if (name != null) return name;
            // A core mod without an entry in the list of mods is still in the folder of mods.
            if (!file.getPath().replace('\\', '/').contains("/mods/")) return LIBRARY;
            return jar.endsWith(".jar") ? jar.substring(0, jar.length() - 4) : jar;
        } catch (Exception e) {
            return GAME;
        }
    }
}
