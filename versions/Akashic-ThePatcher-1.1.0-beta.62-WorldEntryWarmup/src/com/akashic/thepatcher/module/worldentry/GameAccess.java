package com.akashic.thepatcher.module.worldentry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import net.minecraft.launchwrapper.LaunchClassLoader;

/** What the warm-up needs from the game, by reflection. A missing member turns the warm-up off, no more. */
final class GameAccess {

    private static final String SIMPLE_TEXTURE = "net.minecraft.client.renderer.texture.SimpleTexture";
    private static final String TEXTURE_OBJECT = "net.minecraft.client.renderer.texture.ITextureObject";
    private static final String LOCATION = "net.minecraft.util.ResourceLocation";

    private final LaunchClassLoader loader;
    private final Object minecraft;
    private final Field world;
    private final Field screen;
    private final Field textureManager;
    private final Method singlePlayer;
    private final Method schedule;
    /** Read each time: another mod replaces the map once the game has loaded. */
    private final Field classes;
    private final Class<?> container;
    private volatile boolean menuSeen;

    GameAccess(LaunchClassLoader loader) throws ReflectiveOperationException {
        this.loader = loader;
        final Class<?> type = Class.forName("net.minecraft.client.Minecraft", false, loader);
        minecraft = type.getMethod("func_71410_x").invoke(null);
        world = type.getField("field_71441_e");
        screen = type.getField("field_71462_r");
        textureManager = type.getField("field_71446_o");
        singlePlayer = type.getMethod("func_71356_B");
        schedule = type.getMethod("func_152344_a", Runnable.class);
        classes = LaunchClassLoader.class.getDeclaredField("cachedClasses");
        classes.setAccessible(true);
        container = Class.forName("net.minecraft.client.gui.inventory.GuiContainer", false, loader);
    }

    boolean inWorld() {
        return get(world, minecraft) != null;
    }

    boolean menuSeen() {
        return menuSeen;
    }

    /** A menu is open, no world is, and none is being opened. */
    boolean idleAtMenu() {
        final Object open = get(screen, minecraft);
        if (open == null || inWorld()) {
            return false;
        }
        final String name = open.getClass().getSimpleName();
        try {
            if (name.contains("Connecting") || name.contains("DownloadTerrain") || (Boolean) singlePlayer.invoke(minecraft)) {
                return false;
            }
        } catch (ReflectiveOperationException unexpected) {
            throw new IllegalStateException(unexpected);
        }
        menuSeen = true;
        return true;
    }

    /** The inventory or any other screen with slots, where NEI shows its list. */
    boolean containerOpen() {
        return container.isInstance(get(screen, minecraft));
    }

    private static Object get(Field field, Object from) {
        try {
            return field.get(from);
        } catch (IllegalAccessException unexpected) {
            throw new IllegalStateException(unexpected);
        }
    }

    /** Runs the task between two frames and waits for it. A failure becomes text for the log. */
    String onClientThread(Callable<String> task) throws ReflectiveOperationException, InterruptedException {
        final CompletableFuture<String> done = new CompletableFuture<String>();
        schedule.invoke(minecraft, (Runnable) () -> {
            try {
                // The player may have clicked since the task was queued.
                done.complete(idleAtMenu() ? task.call() : "left for later, a world is opening");
            } catch (Exception | LinkageError failed) {
                done.complete("not started (" + failed + ")");
            }
        });
        try {
            return done.get();
        } catch (ExecutionException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    Set<String> loadedClasses() {
        final Set<String> names = new HashSet<String>();
        for (Object name : ((Map<?, ?>) get(classes, loader)).keySet()) {
            names.add((String) name);
        }
        return names;
    }

    // ---- textures ------------------------------------------------------------------------------------------------

    private Map<?, ?> textures() throws ReflectiveOperationException {
        final Object manager = textureManager.get(minecraft);
        final Field field = Class.forName("net.minecraft.client.renderer.texture.TextureManager", false, loader)
            .getDeclaredField("field_110585_a");
        field.setAccessible(true);
        return (Map<?, ?>) field.get(manager);
    }

    /** Plain image files only: skins, fonts and textures that mods build have their own classes. */
    Set<String> loadedTextures() throws ReflectiveOperationException, InterruptedException {
        final Set<String> names = new HashSet<String>();
        final CompletableFuture<Object> done = new CompletableFuture<Object>();
        final Map<?, ?> map = textures();
        schedule.invoke(minecraft, (Runnable) () -> {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getValue() != null && SIMPLE_TEXTURE.equals(entry.getValue().getClass().getName())) {
                    names.add(entry.getKey().toString());
                }
            }
            done.complete(null);
        });
        done.join();
        return names;
    }

    /** What TextureManager does the first time a texture is drawn. */
    String loadTexture(String name) throws ReflectiveOperationException {
        final Class<?> type = Class.forName(LOCATION, false, loader);
        final Object location = type.getConstructor(String.class).newInstance(name);
        if (textures().containsKey(location)) {
            return "present";
        }
        final Object resources = minecraft.getClass().getMethod("func_110442_L").invoke(minecraft);
        try {
            resources.getClass().getMethod("func_110536_a", type).invoke(resources, location);
        } catch (ReflectiveOperationException absent) {
            return "absent";
        }
        final Object texture = Class.forName(SIMPLE_TEXTURE, true, loader).getConstructor(type).newInstance(location);
        final Object manager = textureManager.get(minecraft);
        manager.getClass().getMethod("func_110579_a", type, Class.forName(TEXTURE_OBJECT, false, loader))
            .invoke(manager, location, texture);
        return "loaded";
    }
}
