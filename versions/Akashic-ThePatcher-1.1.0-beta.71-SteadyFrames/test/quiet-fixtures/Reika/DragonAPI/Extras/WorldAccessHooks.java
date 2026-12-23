package Reika.DragonAPI.Extras;

import Reika.DragonAPI.Instantiable.Event.BlockUpdateEvent;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

public class WorldAccessHooks {
    private final World world;

    public WorldAccessHooks(World world) {
        this.world = world;
    }

    public void func_147586_a(int x, int y, int z) {
        MinecraftForge.EVENT_BUS.post(new BlockUpdateEvent(world, x, y, z, false));
    }

    public void func_147588_b(int x, int y, int z) {
        MinecraftForge.EVENT_BUS.post(new BlockUpdateEvent(world, x, y, z, true));
    }
}
