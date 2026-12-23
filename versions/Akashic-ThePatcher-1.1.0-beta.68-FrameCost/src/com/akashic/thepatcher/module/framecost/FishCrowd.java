package com.akashic.thepatcher.module.framecost;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;

/**
 * Fish of Fossils and Archeology. They are in the spawn list of water creatures but the game counts them as land animals,
 * so the limit of water creatures never stopped them: thousands gathered in deep water, on the server and on the client.
 */
public final class FishCrowd {

    /** Loaded fish per player of that world, and near the place of a new one. */
    static final int PER_PLAYER = Integer.getInteger("akashic.fish.perPlayer", 40);
    static final int NEAR = Integer.getInteger("akashic.fish.near", 12);
    private static final double RANGE = 24;
    public static volatile boolean enabled = true;

    private static Class<?> fish;
    /** World -> tick of the last count, fish counted. */
    private static final Map<World, long[]> COUNTS = new WeakHashMap<World, long[]>();

    private FishCrowd() {}

    /** Age that both fish get when they mate. It goes down from the next tick on. */
    private static final int MATED = 12000;

    /**
     * Only the server mates fish, and only grown ones. Both were checked after the search. The fish that has just mated asks
     * once more, to set the age of the other one, and does not check the answer.
     */
    public static boolean canMate(EntityLiving fish) {
        if (!enabled) return true;
        if (fish.field_70170_p.field_72995_K) return false;
        final int age = ((EntityAgeable) fish).func_70874_b();
        return age == 0 || age == MATED;
    }

    /** The spawner asks before each spawn. Eggs, buckets and spawn eggs do not. */
    public static boolean canSpawn(EntityLiving entity) {
        final World world = entity.field_70170_p;
        if (!enabled || world.field_72995_K) return true;
        if (fish == null) fish = base(entity.getClass());
        final long now = world.func_82737_E();
        long[] count = COUNTS.get(world);
        if (count == null) COUNTS.put(world, count = new long[] { Long.MIN_VALUE, 0 });
        if (count[0] == Long.MIN_VALUE || now < count[0] || now - count[0] >= 20) {
            int total = 0;
            final List<?> loaded = world.field_72996_f;
            for (int i = 0; i < loaded.size(); i++) {
                if (fish.isInstance(loaded.get(i))) total++;
            }
            count[0] = now;
            count[1] = total;
        }
        if (count[1] >= (long) PER_PLAYER * Math.max(1, world.field_73010_i.size())) return false;
        final List<?> near = world.func_72872_a(fish, entity.field_70121_D.func_72314_b(RANGE, RANGE, RANGE));
        if (near.size() >= NEAR) return false;
        count[1]++;
        return true;
    }

    private static Class<?> base(Class<?> type) {
        for (Class<?> c = type; c != Entity.class; c = c.getSuperclass()) {
            if (c.getSimpleName().equals("EntityFishBase")) return c;
        }
        return type;
    }
}
