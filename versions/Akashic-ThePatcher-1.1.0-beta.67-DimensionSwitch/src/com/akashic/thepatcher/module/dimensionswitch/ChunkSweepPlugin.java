package com.akashic.thepatcher.module.dimensionswitch;

import java.util.List;
import java.util.Set;

import com.akashic.thepatcher.util.BundleLog;

import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Edits the method that Angelica's Mixin adds to Chunk, which no Mixin can reach: the search for tile entities asks
 * ChunkSweep for each section, and gets null (which it already skips) when there is nothing in it.
 */
public final class ChunkSweepPlugin implements IMixinConfigPlugin {

    private static final String SECTION = "net/minecraft/world/chunk/storage/ExtendedBlockStorage";
    private static final String MIXIN = "MixinChunkHeightMap";

    @Override
    public void postApply(String targetClassName, ClassNode target, String mixin, IMixinInfo info) {
        if (!mixin.endsWith(MIXIN)) {
            return;
        }
        for (MethodNode method : (List<MethodNode>) target.methods) {
            if (method.name.endsWith("$angelica$createTileEntities")) {
                BundleLog.info("Chunk sweep: " + filterSections(method) + " edit in Angelica's tile entity search.");
            }
        }
    }

    /** Passes the section that the method reads from its array through ChunkSweep.withTiles, if it reads just one. */
    private static int filterSections(MethodNode method) {
        AbstractInsnNode read = null;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.AALOAD) {
                if (read != null) {
                    return 0;
                }
                read = insn;
            }
        }
        if (read == null || !"[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;".equals(arrayField(read))) {
            return 0;
        }
        method.instructions.insert(read, new MethodInsnNode(Opcodes.INVOKESTATIC,
            "com/akashic/thepatcher/module/dimensionswitch/ChunkSweep", "withTiles", "(L" + SECTION + ";)L" + SECTION + ";", false));
        return 1;
    }

    /** The type of the field pushed before the index (field, local variable, AALOAD). */
    private static String arrayField(AbstractInsnNode read) {
        final AbstractInsnNode index = read.getPrevious();
        final AbstractInsnNode array = index == null ? null : index.getPrevious();
        return array instanceof org.spongepowered.asm.lib.tree.FieldInsnNode
            ? ((org.spongepowered.asm.lib.tree.FieldInsnNode) array).desc : null;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode target, String mixin, IMixinInfo info) {}
}
