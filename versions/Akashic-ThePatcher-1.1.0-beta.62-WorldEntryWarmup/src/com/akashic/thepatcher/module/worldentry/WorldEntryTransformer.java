package com.akashic.thepatcher.module.worldentry;

import java.util.List;

import com.akashic.thepatcher.core.RuntimeSide;
import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Keeps four mods from taking the processor away from the game while the player enters a world (client only).
 *
 *   NEI PluginLoader, ItemListLoader, SubsetWidget and ItemList: the plugins start and the item list is built on a few
 *       low priority threads (see Background) instead of every core, and the list waits for the first seconds to pass.
 *   TC4Tweaks GenerateItemHash: on a server it compares every item with every aspect entry, about 90 seconds of
 *       processor for Thaumcraft's table. Only the entries with a list of damage values can match, so it gets only those.
 *   Omniconfig FileWatcher: looks at its folders 20 times a second instead of up to a million; it ran all the time.
 *   SuperTic TooltipEventHandler: a Tinkers' tool made of a material without an effect printed a stack trace on every
 *       tooltip, thousands of log lines each time NEI read all the tooltips. The first one is still printed.
 *
 * Each edit swaps calls or one constant. A class with another number of matches is left as it is.
 * Kill-switch: -Dakashic.worldEntryLoad.disable=true.
 */
public final class WorldEntryTransformer implements IClassTransformer {

    static final String DISABLE = "akashic.worldEntryLoad.disable";
    static final String PLUGINS = "codechicken.nei.PluginLoader";
    static final String LOADER = "codechicken.nei.ItemListLoader";
    static final String TOOLTIPS = "codechicken.nei.ItemListLoader$2";
    static final String SUBSETS = "codechicken.nei.SubsetWidget$UpdateStateTask";
    static final String WORKERS = "codechicken.nei.ItemList$1";
    static final String HASH = "net.glease.tc4tweak.modules.generateItemHash.GenerateItemHash";
    static final String WATCHER = "io.github.cruciblemc.omniconfig.lib.FileWatcher$WatcherThread";
    static final String SUPERTIC = "com.Zoko061602.SuperTic.TooltipEventHandler";
    static final long WATCHER_WAIT_NS = 50_000_000L;
    private static final String MAP = "java/util/concurrent/ConcurrentHashMap";
    private static final String BACKGROUND = "com/akashic/thepatcher/module/worldentry/Background";

    /** Called by StartupWaitTransformer.register. */
    public static void register(List<String> transformers) {
        if (!RuntimeSide.isClient()) {
            return;
        }
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("World entry load fixes disabled by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(WorldEntryTransformer.class.getName());
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) {
            return bytes;
        }
        final int expected;
        switch (transformedName) {
            case PLUGINS: expected = 2; break;
            case LOADER: expected = 3; break;
            case HASH: expected = 2; break;
            case TOOLTIPS: expected = 1; break;
            case SUBSETS: expected = 1; break;
            case WORKERS: expected = 1; break;
            case WATCHER: expected = 1; break;
            case SUPERTIC: expected = 1; break;
            default: return bytes;
        }
        try {
            final ClassWriter writer = new ClassWriter(0);
            final Editor editor = new Editor(writer, transformedName);
            new ClassReader(bytes).accept(editor, 0);
            if (editor.edits != expected) {
                BundleLog.info("World entry load fix not applied to " + transformedName + ": unexpected shape ("
                    + editor.edits + " of " + expected + ").");
                return bytes;
            }
            BundleLog.info("World entry load fix applied: " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("World entry load fix rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static final class Editor extends ClassVisitor {
        private final String target;
        int edits;

        Editor(ClassVisitor out, String target) {
            super(Opcodes.ASM5, out);
            this.target = target;
        }

        @Override
        public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
            final MethodVisitor out = super.visitMethod(access, method, desc, signature, exceptions);
            return new MethodVisitor(Opcodes.ASM5, out) {
                @Override
                public void visitLdcInsn(Object constant) {
                    if (WATCHER.equals(target) && "run".equals(method) && Long.valueOf(1000L).equals(constant)) {
                        edits++;
                        super.visitLdcInsn(WATCHER_WAIT_NS);
                    } else {
                        super.visitLdcInsn(constant);
                    }
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String called, String type, boolean isInterface) {
                    if ("java/util/stream/Stream".equals(owner) && "forEach".equals(called)
                        && (LOADER.equals(target) || SUBSETS.equals(target) || TOOLTIPS.equals(target))) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, TOOLTIPS.equals(target) ? "forEachLater" : LOADER.equals(target) ? "forEachCalm" : "forEach",
                            "(Ljava/util/stream/Stream;Ljava/util/function/Consumer;)V", false);
                    } else if (HASH.equals(target) && "generateItemHash".equals(method) && MAP.equals(owner) && "keySet".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, "rangedKeys", "(L" + MAP + ";)Ljava/util/List;", false);
                    } else if (HASH.equals(target) && "generateItemHash".equals(method) && (MAP + "$KeySetView").equals(owner)
                        && "iterator".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "iterator", "()Ljava/util/Iterator;", true);
                    } else if (PLUGINS.equals(target) && "availableProcessors".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, "pluginThreads", "(Ljava/lang/Runtime;)I", false);
                    } else if (PLUGINS.equals(target) && "setContextClassLoader".equals(called)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, "prepareWorker",
                            "(Ljava/lang/Thread;Ljava/lang/ClassLoader;)V", false);
                    } else if (WORKERS.equals(target) && "setName".equals(called) && "java/util/concurrent/ForkJoinWorkerThread".equals(owner)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, "nameWorker", "(Ljava/lang/Thread;Ljava/lang/String;)V", false);
                    } else if (SUPERTIC.equals(target) && "addPotionTooltips".equals(method) && "printStackTrace".equals(called)
                        && "()V".equals(type)) {
                        edits++;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, BACKGROUND, "printOnce", "(Ljava/lang/Throwable;)V", false);
                    } else {
                        super.visitMethodInsn(opcode, owner, called, type, isInterface);
                    }
                }
            };
        }
    }
}
