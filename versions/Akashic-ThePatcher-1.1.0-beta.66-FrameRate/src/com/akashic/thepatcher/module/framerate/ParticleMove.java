package com.akashic.thepatcher.module.framerate;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * Short path for {@code Entity.moveEntity} of particles. Vanilla builds a list of collision boxes, asks every block and
 * entity around, and then runs the web, fire, water and step rules of a full entity, for each particle and tick. When
 * every block the particle can touch in this move is air or plain water, and no entity with a solid box (boat, minecart,
 * ship) is there, the outcome is known: the particle moves by the whole displacement and collides with nothing.
 * Anything else goes to the original method.
 */
public final class ParticleMove {

    public static final String DISABLE = "akashic.particleMove.disable";
    public static boolean enabled = !Boolean.getBoolean(DISABLE);

    /** More blocks than this in the swept box: a fast or huge particle, left to the original code. */
    private static final int MAX_BLOCKS = 48;

    private static World solidWorld;
    private static long solidTick = Long.MIN_VALUE;
    private static final List<Entity> SOLID = new ArrayList<Entity>();

    private ParticleMove() {}

    /**
     * True when no block or entity can stop this move. The block range is the one of
     * {@code World.getCollidingBoundingBoxes}: it starts one block lower because fences are 1.5 blocks tall.
     */
    public static boolean isFree(EntityFX particle, World world, AxisAlignedBB box, double x, double y, double z) {
        if (world == null || !world.field_72995_K) return false;
        final double minX = x < 0.0D ? box.field_72340_a + x : box.field_72340_a;
        final double minY = y < 0.0D ? box.field_72338_b + y : box.field_72338_b;
        final double minZ = z < 0.0D ? box.field_72339_c + z : box.field_72339_c;
        final double maxX = x > 0.0D ? box.field_72336_d + x : box.field_72336_d;
        final double maxY = y > 0.0D ? box.field_72337_e + y : box.field_72337_e;
        final double maxZ = z > 0.0D ? box.field_72334_f + z : box.field_72334_f;
        final int x0 = MathHelper.func_76128_c(minX);
        final int x1 = MathHelper.func_76128_c(maxX);
        final int y0 = Math.max(MathHelper.func_76128_c(minY) - 1, 0);
        final int y1 = Math.min(MathHelper.func_76128_c(maxY), 255);
        final int z0 = MathHelper.func_76128_c(minZ);
        final int z1 = MathHelper.func_76128_c(maxZ);
        // Written so that NaN and overflowing coordinates also leave.
        if (!((double) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) <= MAX_BLOCKS)) return false;
        if (!(Math.abs(minX) < 2.9E7D && Math.abs(minZ) < 2.9E7D)) return false;

        final Block air = Blocks.field_150350_a;
        final Block water = Blocks.field_150355_j;
        final Block flowing = Blocks.field_150358_i;
        Chunk chunk = null;
        int chunkX = 0;
        int chunkZ = 0;
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                if (chunk == null || bx >> 4 != chunkX || bz >> 4 != chunkZ) {
                    chunkX = bx >> 4;
                    chunkZ = bz >> 4;
                    chunk = world.func_72964_e(chunkX, chunkZ);
                }
                for (int by = y0; by <= y1; by++) {
                    final Block block = chunk.func_150810_a(bx & 15, by, bz & 15);
                    if (block != air && block != water && block != flowing) return false;
                }
            }
        }
        return !touchesSolidEntity(particle, world, minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static boolean touchesSolidEntity(EntityFX particle, World world, double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ) {
        final long tick = world.func_82737_E();
        if (world != solidWorld || tick != solidTick) collectSolid(world, tick);
        for (int i = 0; i < SOLID.size(); i++) {
            final Entity entity = SOLID.get(i);
            if (entity == particle) continue;
            final AxisAlignedBB box = entity.func_70046_E();
            // A quarter of a block is the margin World.getCollidingBoundingBoxes uses.
            if (box != null && box.field_72336_d > minX - 0.25D
                && box.field_72340_a < maxX + 0.25D
                && box.field_72337_e > minY - 0.25D
                && box.field_72338_b < maxY + 0.25D
                && box.field_72334_f > minZ - 0.25D
                && box.field_72339_c < maxZ + 0.25D) {
                return true;
            }
        }
        return false;
    }

    /** Once per tick: the few loaded entities that other entities bump into. */
    private static void collectSolid(World world, long tick) {
        SOLID.clear();
        solidWorld = world;
        solidTick = tick;
        final List<?> entities = world.field_72996_f;
        for (int i = 0; i < entities.size(); i++) {
            final Entity entity = (Entity) entities.get(i);
            if (entity != null && entity.func_70046_E() != null) SOLID.add(entity);
        }
    }
}
