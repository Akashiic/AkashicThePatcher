package Reika.ChromatiCraft;

import Reika.ChromatiCraft.Block.BlockFakeSky;
import Reika.DragonAPI.Instantiable.Event.CanSeeSkyEvent;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.IEventListener;

public class ChromaticEventManager implements IEventListener {
    @Override
    public void invoke(Event event) {
        final CanSeeSkyEvent evt = (CanSeeSkyEvent) event;
        if (BlockFakeSky.isForcedSky(evt.world, evt.x, evt.y, evt.z)) evt.result = true;
    }

    /** The name Forge gives to its handler. */
    @Override
    public String toString() {
        return "ASM: Reika.ChromatiCraft.ChromaticEventManager@1f applyFakeSkyBlocks(LReika/DragonAPI/Instantiable/Event/CanSeeSkyEvent;)V";
    }
}
