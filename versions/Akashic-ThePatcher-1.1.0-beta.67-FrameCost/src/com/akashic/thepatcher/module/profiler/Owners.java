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
            if (mixin.find()) {
                final String name = byId.get(mixin.group(1));
                return name != null ? name : mixin.group(1);
            }
        }
        String owner = byClass.get(node.type);
        if (owner == null) byClass.put(node.type, owner = find(node.type));
        return owner;
    }

    static boolean isMod(String owner) {
        return owner != GAME && owner != JAVA;
    }

    private String find(String type) {
        if (type.startsWith("java.") || type.startsWith("sun.") || type.startsWith("jdk.") || type.startsWith("javax.")
            || type.startsWith("com.sun.")) return JAVA;
        if (type.startsWith("org.lwjgl") || type.startsWith("net.minecraft.") || type.startsWith("cpw.mods.fml.")
            || type.startsWith("net.minecraftforge.") || LISTENER.matcher(type).find()
            || type.indexOf('.') < 0 || type.startsWith("com.akashic.thepatcher.module.framecost.Lane_")) return GAME;
        try {
            int end = type.indexOf('$');
            URL url = Launch.classLoader.getResource((end > 0 ? type.substring(0, end) : type).replace('.', '/') + ".class");
            if (url == null) url = Launch.classLoader.getResource(type.replace('.', '/') + ".class");
            if (url == null || !"jar".equals(url.getProtocol())) return GAME;
            final String jar = new File(((JarURLConnection) url.openConnection()).getJarFileURL().toURI()).getName();
            final String name = byJar.get(jar);
            return name != null ? name : jar.endsWith(".jar") ? jar.substring(0, jar.length() - 4) : jar;
        } catch (Exception e) {
            return GAME;
        }
    }
}
