package com.akashic.thepatcher.module.framerate;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

import com.akashic.thepatcher.util.BundleLog;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * Skips entities and block entities that solid blocks cover completely. Angelica's own entity culling only asks whether
 * the 16-block section around the entity is in view, so a room behind a wall is still drawn, entity by entity.
 *
 * <p>
 * Lines go from the camera to a grid of points on the faces of the box that look at it. One free line is enough to draw
 * it. Each check shifts the grid by half a cell, so four in a row see a gap half as wide. Only full opaque cubes stop a
 * line, and it takes several covered checks in a row to hide something. What its box cannot judge (players and named
 * mobs, whose names show through walls, bosses, beams, holograms, unknown kinds) is always drawn. Runs on the client
 * thread, within a time budget per frame; past it, everything is drawn.
 */
public final class OcclusionCulling {

    public static final String DISABLE = "akashic.occlusionCulling.disable";
    public static boolean enabled = !Boolean.getBoolean(DISABLE);
    public static boolean blockEntities = !Boolean.getBoolean("akashic.occlusionCulling.blockEntities.disable");

    static final int CHECKS_TO_HIDE = 4;
    /** How long an answer lasts when neither the camera nor the target moved (blocks may have changed). */
    private static final long STILL_NANOS = 150_000_000L;
    private static final long VISIBLE_NANOS = 100_000_000L;
    private static final long BUDGET_NANOS = 400_000L;
    private static final double MOVED = 0.04D;
    private static final double GRID = 0.5D;
    private static final int MAX_STEPS = 200;
    /** Order of the half-cell shifts (bit 0 one way, bit 1 the other): two in a row are always diagonal. */
    private static final int[] PHASES = { 0, 3, 1, 2 };

    /** Seen by the measuring tools. */
    public static long checked;
    public static long skipped;

    /** Renderers that draw through walls or far from their block. Prefixes of the class name. */
    private static final String[] KEEP_RENDERERS = { "Reika.", "crazypants.enderio.", "thaumcraft.client.renderers.tile.TileNode",
        "riskyken.armourersWorkshop.", "li.cil.oc.client.renderer.tileentity.Hologram", "net.blay09.mods.waystones.",
        "micdoodle8.mods.galacticraft.", "com.kentington.thaumichorizons.", "com.integral.forgottenrelics.",
        "br.com.redeakashic.", "com.gtnewhorizons.angelica." };
    /** Entities with their own name plates, seen through walls. */
    private static final String[] KEEP_ENTITIES = { "noppes.npcs.", "Reika.", "com.akashic.", "com.akashiic.",
        "br.com.redeakashic." };

    private static final byte NEVER = 0;
    private static final byte TIGHT = 1;
    private static final byte LOOSE = 2;
    private static final Map<Class<?>, Byte> TILE_RULES = new IdentityHashMap<Class<?>, Byte>();
    private static final Map<Class<?>, Boolean> ENTITY_RULES = new IdentityHashMap<Class<?>, Boolean>();

    private static final MethodHandle RENDER_BOX = findRenderBox();

    private static boolean ready;
    private static boolean inEntities;
    private static int frame;
    private static long now;
    private static long spent;
    private static long frameStart;
    private static World world;
    private static double camX;
    private static double camY;
    private static double camZ;
    private static int camBlockX;
    private static int camBlockY;
    private static int camBlockZ;
    private static Chunk chunk;
    private static int chunkX;
    private static int chunkZ;

    /** One bit per block of a cube around the camera, addressed by the low bits of its position. */
    private static final int SIDE = 128;
    private static final int NEAR_MOVE = 8;
    private static final long[] KNOWN = new long[SIDE * SIDE * SIDE / 64];
    private static final long[] SOLID = new long[SIDE * SIDE * SIDE / 64];
    private static World blocksWorld;
    private static long blocksAt;
    private static int blocksX;
    private static int blocksY;
    private static int blocksZ;

    private OcclusionCulling() {}

    /** The world renderer starts drawing entities. */
    public static void begin(EntityLivingBase viewer, float partialTicks) {
        inEntities = true;
        ready = false;
        if (!enabled || viewer == null || viewer.field_70170_p == null) return;
        final double x = viewer.field_70142_S + (viewer.field_70165_t - viewer.field_70142_S) * partialTicks + ActiveRenderInfo.field_74592_a;
        final double y = viewer.field_70137_T + (viewer.field_70163_u - viewer.field_70137_T) * partialTicks + ActiveRenderInfo.field_74590_b;
        final double z = viewer.field_70136_U + (viewer.field_70161_v - viewer.field_70136_U) * partialTicks + ActiveRenderInfo.field_74591_c;
        if (!(Math.abs(x) < 2.9E7D && Math.abs(z) < 2.9E7D && Math.abs(y) < 1.0E5D)) return;
        now = System.nanoTime();
        // A second pass of the same frame has the same camera: keep the answers.
        if (x != camX || y != camY || z != camZ || world != viewer.field_70170_p || now - frameStart > 25_000_000L) {
            frame++;
            frameStart = now;
            spent = 0L;
        }
        camX = x;
        camY = y;
        camZ = z;
        world = viewer.field_70170_p;
        camBlockX = MathHelper.func_76128_c(x);
        camBlockY = MathHelper.func_76128_c(y);
        camBlockZ = MathHelper.func_76128_c(z);
        chunk = null;
        refreshBlocks();
        // Inside a solid block (spectator, a camera pushed into a wall) there is no telling what is covered.
        ready = !opaque(camBlockX, camBlockY, camBlockZ);
    }

    public static void end() {
        inEntities = false;
        chunk = null;
    }

    public static boolean isCovered(Entity entity) {
        if (!ready || !inEntities || !enabled || entity == null || entity.field_70170_p != world) return false;
        if (!canJudge(entity)) return false;
        final AxisAlignedBB box = entity.field_70121_D;
        final double margin = 0.5D;
        return covered((OcclusionState.Holder) entity, box.field_72340_a - margin, box.field_72338_b - 0.25D,
            box.field_72339_c - margin, box.field_72336_d + margin, box.field_72337_e + margin, box.field_72334_f + margin,
            0, -1, 0);
    }

    public static boolean isCovered(TileEntity tile) {
        if (!ready || !enabled || !blockEntities || tile == null || tile.func_145831_w() != world) return false;
        final byte rule = rule(tile);
        if (rule == NEVER) return false;
        final OcclusionState state = ((OcclusionState.Holder) tile).akashic$occlusion();
        if (state != null && state.frame == frame) return state.hidden;
        final AxisAlignedBB box = renderBox(tile);
        if (box == null) return false;
        final double size = Math.max(box.field_72336_d - box.field_72340_a,
            Math.max(box.field_72337_e - box.field_72338_b, box.field_72334_f - box.field_72339_c));
        if (!(size <= 6.0D)) return false;
        final double margin = rule == TIGHT ? 0.5D : 1.5D;
        return covered((OcclusionState.Holder) tile, Math.min(box.field_72340_a, tile.field_145851_c) - margin,
            Math.min(box.field_72338_b, tile.field_145848_d) - margin,
            Math.min(box.field_72339_c, tile.field_145849_e) - margin,
            Math.max(box.field_72336_d, tile.field_145851_c + 1) + margin,
            Math.max(box.field_72337_e, tile.field_145848_d + 1) + margin,
            Math.max(box.field_72334_f, tile.field_145849_e + 1) + margin,
            tile.field_145851_c, tile.field_145848_d, tile.field_145849_e);
    }

    private static boolean canJudge(Entity entity) {
        if (entity.field_70158_ak || entity.field_70153_n instanceof EntityPlayer) return false;
        final Class<?> type = entity.getClass();
        Boolean known = ENTITY_RULES.get(type);
        if (known == null) ENTITY_RULES.put(type, known = Boolean.valueOf(knownKind(entity, type.getName())));
        if (!known.booleanValue()) return false;
        if (entity instanceof EntityLivingBase) {
            // Names are drawn through walls.
            if (((EntityLivingBase) entity).func_94059_bO()) return false;
            if (entity instanceof EntityLiving) {
                final EntityLiving living = (EntityLiving) entity;
                if (living.func_94056_bM() || living.func_110167_bD()) return false;
            }
        }
        return entity.func_70021_al() == null;
    }

    private static boolean knownKind(Entity entity, String name) {
        if (entity instanceof EntityPlayer || entity instanceof IBossDisplayData) return false;
        for (String prefix : KEEP_ENTITIES) if (name.startsWith(prefix)) return false;
        if (entity instanceof EntityLivingBase) return entity.field_70130_N <= 3.0F && entity.field_70131_O <= 4.0F;
        if (!name.startsWith("net.minecraft.")) return false;
        return entity instanceof EntityItem || entity instanceof EntityXPOrb || entity instanceof EntityHanging
            || entity instanceof EntityMinecart || entity instanceof EntityBoat;
    }

    private static byte rule(TileEntity tile) {
        final Class<?> type = tile.getClass();
        final Byte known = TILE_RULES.get(type);
        if (known != null) return known.byteValue();
        byte rule = NEVER;
        final TileEntitySpecialRenderer renderer = TileEntityRendererDispatcher.field_147556_a.func_147547_b(tile);
        if (renderer != null && !keeps(renderer.getClass().getName()) && !keeps(type.getName())) {
            // A block entity that states its own render box stays inside it, or it would already vanish at the screen
            // edge. With the default box (the block) the model may be larger, so it gets more room.
            rule = type.getName().startsWith("net.minecraft.") || declaresBox(type) ? TIGHT : LOOSE;
        }
        TILE_RULES.put(type, Byte.valueOf(rule));
        return rule;
    }

    /** Forge adds getRenderBoundingBox to TileEntity, so it is not in the vanilla class this is compiled against. */
    private static AxisAlignedBB renderBox(TileEntity tile) {
        try {
            return RENDER_BOX == null ? null : (AxisAlignedBB) RENDER_BOX.invokeExact(tile);
        } catch (RuntimeException e) {
            throw e;
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle findRenderBox() {
        try {
            return MethodHandles.publicLookup()
                .findVirtual(TileEntity.class, "getRenderBoundingBox", MethodType.methodType(AxisAlignedBB.class));
        } catch (ReflectiveOperationException e) {
            BundleLog.warn("Occlusion culling of block entities off: " + e + ".");
            return null;
        }
    }

    private static boolean keeps(String name) {
        for (String prefix : KEEP_RENDERERS) if (name.startsWith(prefix)) return true;
        return false;
    }

    private static boolean declaresBox(Class<?> type) {
        try {
            return type.getMethod("getRenderBoundingBox").getDeclaringClass() != TileEntity.class;
        } catch (NoSuchMethodException e) {
            return false;
        } catch (LinkageError e) {
            return false;
        }
    }

    private static boolean covered(OcclusionState.Holder holder, double minX, double minY, double minZ, double maxX,
        double maxY, double maxZ, int ownX, int ownY, int ownZ) {
        OcclusionState state = holder.akashic$occlusion();
        if (state == null) holder.akashic$setOcclusion(state = new OcclusionState());
        if (state.frame == frame) return state.hidden;
        state.frame = frame;

        final double x = minX + maxX;
        final double y = minY + maxY;
        final double z = minZ + maxZ;
        final boolean moved = Math.abs(camX - state.cameraX) > MOVED || Math.abs(camY - state.cameraY) > MOVED
            || Math.abs(camZ - state.cameraZ) > MOVED
            || Math.abs(x - state.x) > MOVED * 2 || Math.abs(y - state.y) > MOVED * 2 || Math.abs(z - state.z) > MOVED * 2;
        final long age = now - state.checkedAt;
        // In sight: a late "covered" only costs a little time. Out of sight: check at once when something moved.
        if (state.hidden ? !moved && age < STILL_NANOS : age < (state.covered > 0 ? VISIBLE_NANOS / 4 : VISIBLE_NANOS)) {
            if (state.hidden) skipped++;
            return state.hidden;
        }
        if (spent > BUDGET_NANOS) {
            state.hidden = false;
            state.covered = 0;
            return false;
        }

        final long start = System.nanoTime();
        // Something hidden gets two of the four grids per check, so that it comes back sooner when a gap opens.
        final boolean seen = inSight(state, minX, minY, minZ, maxX, maxY, maxZ, ownX, ownY, ownZ)
            || state.hidden && inSight(state, minX, minY, minZ, maxX, maxY, maxZ, ownX, ownY, ownZ);
        spent += System.nanoTime() - start;
        checked++;
        state.checkedAt = now;
        state.cameraX = camX;
        state.cameraY = camY;
        state.cameraZ = camZ;
        state.x = x;
        state.y = y;
        state.z = z;
        if (seen) {
            state.covered = 0;
            state.hidden = false;
        } else if (state.covered < CHECKS_TO_HIDE && ++state.covered >= CHECKS_TO_HIDE) {
            state.hidden = true;
        }
        if (state.hidden) skipped++;
        return state.hidden;
    }

    /** The points are a grid over the (at most three) faces of the box that look at the camera. */
    private static boolean inSight(OcclusionState state, double minX, double minY, double minZ, double maxX, double maxY,
        double maxZ, int ownX, int ownY, int ownZ) {
        final boolean faceX = camX < minX || camX > maxX;
        final boolean faceY = camY < minY || camY > maxY;
        final boolean faceZ = camZ < minZ || camZ > maxZ;
        if (!faceX && !faceY && !faceZ) return true;
        final double nearX = camX < minX ? minX : maxX;
        final double nearY = camY < minY ? minY : maxY;
        final double nearZ = camZ < minZ ? minZ : maxZ;
        final int nx = (int) Math.ceil((maxX - minX) / GRID);
        final int ny = (int) Math.ceil((maxY - minY) / GRID);
        final int nz = (int) Math.ceil((maxZ - minZ) / GRID);
        final int onX = faceX ? ny * nz : 0;
        final int onY = faceY ? nx * nz : 0;
        final int onZ = faceZ ? nx * ny : 0;
        final int total = onX + onY + onZ;
        final int phase = PHASES[state.turn = state.turn + 1 & 3];
        // First the point that worked last time; then a stride that visits all of them, far apart from each other.
        int point = state.seenPoint < total ? state.seenPoint : 0;
        final int stride = stride(total);
        for (int i = -1; i < total; i++) {
            final int shift = i < 0 ? state.seenPhase : phase;
            final double u = (shift & 1) == 0 ? 0.25D : 0.75D;
            final double v = (shift & 2) == 0 ? 0.25D : 0.75D;
            int p = point;
            double px = nearX;
            double py = nearY;
            double pz = nearZ;
            if (p < onX) {
                py = minY + (maxY - minY) * (p / nz + u) / ny;
                pz = minZ + (maxZ - minZ) * (p % nz + v) / nz;
            } else if ((p -= onX) < onY) {
                px = minX + (maxX - minX) * (p / nz + u) / nx;
                pz = minZ + (maxZ - minZ) * (p % nz + v) / nz;
            } else {
                p -= onY;
                px = minX + (maxX - minX) * (p / ny + u) / nx;
                py = minY + (maxY - minY) * (p % ny + v) / ny;
            }
            if (free(px, py, pz, ownX, ownY, ownZ)) {
                state.seenPoint = point;
                state.seenPhase = shift;
                return true;
            }
            if (i < 0) continue;
            point += stride;
            if (point >= total) point -= total;
        }
        return false;
    }

    private static int stride(int total) {
        int stride = Math.max(1, (int) (total * 0.381966D));
        while (gcd(stride, total) != 1) stride++;
        return stride % total == 0 ? 1 : stride % total;
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            final int rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    /**
     * Walks the blocks from the point to the camera. Only full opaque cubes stop it. It starts at the point because what
     * covers something is usually near it (the wall of its room), while the space around the camera is open.
     */
    private static boolean free(double px, double py, double pz, int ownX, int ownY, int ownZ) {
        int bx = MathHelper.func_76128_c(px);
        int by = MathHelper.func_76128_c(py);
        int bz = MathHelper.func_76128_c(pz);
        final double dx = camX - px;
        final double dy = camY - py;
        final double dz = camZ - pz;
        final int stepX = dx > 0.0D ? 1 : -1;
        final int stepY = dy > 0.0D ? 1 : -1;
        final int stepZ = dz > 0.0D ? 1 : -1;
        final double deltaX = dx == 0.0D ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dx);
        final double deltaY = dy == 0.0D ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dy);
        final double deltaZ = dz == 0.0D ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dz);
        double nextX = dx == 0.0D ? Double.POSITIVE_INFINITY : (dx > 0.0D ? bx + 1 - px : px - bx) * deltaX;
        double nextY = dy == 0.0D ? Double.POSITIVE_INFINITY : (dy > 0.0D ? by + 1 - py : py - by) * deltaY;
        double nextZ = dz == 0.0D ? Double.POSITIVE_INFINITY : (dz > 0.0D ? bz + 1 - pz : pz - bz) * deltaZ;
        for (int i = 0; i < MAX_STEPS; i++) {
            if (bx == camBlockX && by == camBlockY && bz == camBlockZ) return true;
            if (!(bx == ownX && by == ownY && bz == ownZ) && opaque(bx, by, bz)) return false;
            if (nextX <= nextY && nextX <= nextZ) {
                if (nextX > 1.0D) return true;
                bx += stepX;
                nextX += deltaX;
            } else if (nextY <= nextZ) {
                if (nextY > 1.0D) return true;
                by += stepY;
                nextY += deltaY;
            } else {
                if (nextZ > 1.0D) return true;
                bz += stepZ;
                nextZ += deltaZ;
            }
        }
        return true;
    }

    /** The lines of a frame cross the same blocks many times: near the camera each one is looked up once per tick. */
    private static boolean opaque(int x, int y, int z) {
        if (y < 0 || y > 255) return false;
        final int reach = SIDE / 2 - NEAR_MOVE;
        if (Math.abs(x - camBlockX) >= reach || Math.abs(y - camBlockY) >= reach || Math.abs(z - camBlockZ) >= reach) {
            return lookUp(x, y, z);
        }
        final int cell = ((y & SIDE - 1) * SIDE + (z & SIDE - 1)) * SIDE + (x & SIDE - 1);
        final long bit = 1L << cell;
        if ((KNOWN[cell >> 6] & bit) != 0L) return (SOLID[cell >> 6] & bit) != 0L;
        final boolean solid = lookUp(x, y, z);
        KNOWN[cell >> 6] |= bit;
        if (solid) SOLID[cell >> 6] |= bit;
        else SOLID[cell >> 6] &= ~bit;
        return solid;
    }

    private static boolean lookUp(int x, int y, int z) {
        final int cx = x >> 4;
        final int cz = z >> 4;
        if (chunk == null || cx != chunkX || cz != chunkZ) {
            chunk = world.func_72964_e(cx, cz);
            chunkX = cx;
            chunkZ = cz;
        }
        return chunk.func_150810_a(x & 15, y, z & 15).func_149662_c();
    }

    /** Forgets the blocks after a tick (they may have changed), in another world or when the camera went elsewhere. */
    private static void refreshBlocks() {
        if (world == blocksWorld && now - blocksAt < 50_000_000L && Math.abs(camBlockX - blocksX) < NEAR_MOVE / 2
            && Math.abs(camBlockY - blocksY) < NEAR_MOVE / 2 && Math.abs(camBlockZ - blocksZ) < NEAR_MOVE / 2) return;
        Arrays.fill(KNOWN, 0L);
        blocksWorld = world;
        blocksAt = now;
        blocksX = camBlockX;
        blocksY = camBlockY;
        blocksZ = camBlockZ;
    }

    static {
        if (enabled) BundleLog.info("Occlusion culling on: entities and block entities behind solid blocks are not drawn.");
    }
}
