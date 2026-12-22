package com.akashic.thepatcher.module.startupspeed;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * The Sampler mod (sampler-1.60.1) records the whole start-up into startup.nps: every 10 ms it stops all threads of the
 * game to copy their stacks. This ends that recording as soon as the core mods are loaded. The mod and its commands stay
 * available, so a player can still start a recording by hand.
 *
 * To record the start-up again: -Dakashic.startupSampler.keep=true.
 */
final class StartupSampler {

    static final String KEEP = "akashic.startupSampler.keep";

    private StartupSampler() {
    }

    static String stop(LaunchClassLoader loader) {
        if (Boolean.getBoolean(KEEP)) {
            return "kept";
        }
        final Class<?> plugin;
        try {
            plugin = Class.forName("sampler.LoadingPlugin", false, loader);
        } catch (ClassNotFoundException | LinkageError absent) {
            return "not installed";
        }
        try {
            // Obfuscated: members are told apart by type. The plugin holds its own instance and one recorder.
            Object instance = null;
            for (Field field : plugin.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == plugin) {
                    field.setAccessible(true);
                    instance = field.get(null);
                }
            }
            for (Field field : plugin.getDeclaredFields()) {
                if (instance == null || Modifier.isStatic(field.getModifiers()) || !"sampler.bn".equals(field.getType().getName())) {
                    continue;
                }
                field.setAccessible(true);
                final Object recorder = field.get(instance);
                for (Method method : field.getType().getDeclaredMethods()) {
                    if ("a".equals(method.getName()) && method.getParameterTypes().length == 0
                        && method.getReturnType() == boolean.class && !Modifier.isStatic(method.getModifiers())) {
                        method.setAccessible(true);
                        return Boolean.TRUE.equals(method.invoke(recorder)) ? "stopped" : "was not running";
                    }
                }
            }
            return "not recognised, left running";
        } catch (ReflectiveOperationException | RuntimeException error) {
            return "left running (" + error + ")";
        }
    }
}
