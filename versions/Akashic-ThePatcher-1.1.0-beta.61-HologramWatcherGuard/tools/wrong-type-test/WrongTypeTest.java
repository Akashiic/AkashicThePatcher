package akashic.wrongtype;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;

/**
 * Live test next to HoloBench: every -Dwrongtype.every ticks (default 40), one hologram line gets a metadata packet
 * whose slot 0 (the entity flags, a Byte) is a Short, in EndlessIDs' format (type, slot, value, 127), through the
 * client's own net handler. That is the state of the 2026-12-21 crash.
 */
@Mod(modid = "wrongtypetest", name = "WrongTypeTest", version = "1", acceptableRemoteVersions = "*")
public class WrongTypeTest {
    private final int every = Integer.getInteger("wrongtype.every", 40);
    private int ticks, sent;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        if (FMLCommonHandler.instance().getSide().isClient()) FMLCommonHandler.instance().bus().register(this);
    }

    /** RenderTick start: after the packets and entities of the tick, right before the frame, as late as it can arrive. */
    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent e) throws Exception {
        final Minecraft mc = Minecraft.getMinecraft();
        if (e.phase != TickEvent.Phase.START || mc.theWorld == null || ++ticks % every != 0) return;
        int skip = sent % 20;
        for (Object o : mc.theWorld.loadedEntityList) {
            if (!(o instanceof EntityHorse) || ((EntityHorse) o).getGrowingAge() > -1000000 || skip-- > 0) continue;
            final Entity horse = (Entity) o;
            final PacketBuffer data = new PacketBuffer(Unpooled.buffer());
            data.writeInt(horse.getEntityId());
            data.writeByte(1).writeByte(0).writeShort(300).writeByte(127);
            final S1CPacketEntityMetadata packet = new S1CPacketEntityMetadata();
            packet.readPacketData(data);
            packet.processPacket(mc.getNetHandler());
            System.out.println("[WrongTypeTest] sent " + ++sent + " Short in slot 0 of line " + horse.getEntityId());
            return;
        }
    }
}
