import com.akashic.hologramfastpath.HologramFastPath;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.passive.EntityHorse;

/**
 * Draws hologram lines whose synced data has wrong types (the 2026-12-21 server crash).
 *   crash   the beta.43 source, shipped until beta.60: renderLines throws the reported ClassCastException
 *   fixed   beta.61: every readable line is drawn, the flags are repaired, at most five reports are logged
 */
public final class WatcherGate {
    static final WorldClient WORLD = new WorldClient();

    public static void main(String[] args) {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.theWorld = WORLD;
        mc.thePlayer = new EntityClientPlayerMP();
        RenderManager.instance.livingPlayer = mc.thePlayer;

        final EntityHorse good = line("good"), shortFlags = line("short flags");
        expect(2, "healthy lines");
        // The packet of the crash: slot 0 arrives as a Short. 300 & 0x20 would also mean "invisible".
        shortFlags.getDataWatcher().updateObject(0, Short.valueOf((short) 300));
        if (args[0].equals("crash")) {
            try {
                HologramFastPath.renderLines(null, 1.0F);
            } catch (ClassCastException e) {
                final StackTraceElement at = e.getStackTrace()[0];
                check(at.getMethodName().equals("getWatchableObjectByte") && e.getMessage().contains("java.lang.Short"), "other crash " + e);
                System.out.println("WATCHER_GATE PASS crash reproduced: " + e.getMessage());
                return;
            }
            throw new AssertionError("the old class did not crash");
        }

        final PrintStream stdout = System.out;
        final ByteArrayOutputStream log = new ByteArrayOutputStream();
        System.setOut(new PrintStream(log, true));
        try {
            expect(2, "Short flags");
            check(shortFlags.getDataWatcher().getWatchableObjectByte(0) == 0, "flags not repaired by the renderer");

            // The tick repairs them too, before other mods read them.
            shortFlags.getDataWatcher().updateObject(0, Integer.valueOf(7));
            check(HologramFastPath.tickLine(shortFlags), "line ticked by vanilla");
            check(!shortFlags.isInvisible(), "flags not repaired by the tick");

            // Correct flags are left alone: a hidden line stays hidden.
            shortFlags.getDataWatcher().updateObject(0, Byte.valueOf((byte) 0x20));
            expect(1, "invisible line");
            check(shortFlags.getDataWatcher().getWatchableObjectByte(0) == 0x20, "correct flags changed");
            shortFlags.getDataWatcher().updateObject(0, Byte.valueOf((byte) 0));

            // Other slots: that line waits for the right value, the others are drawn.
            shortFlags.getDataWatcher().updateObject(10, Integer.valueOf(1));
            expect(1, "wrong name type");
            shortFlags.getDataWatcher().updateObject(10, "renamed");
            expect(2, "name sent again");
            shortFlags.getDataWatcher().updateObject(12, Byte.valueOf((byte) 1));
            expect(1, "wrong age type");
            shortFlags.getDataWatcher().updateObject(12, Integer.valueOf(-1700000));

            for (int i = 0; i < 50; i++) {
                shortFlags.getDataWatcher().updateObject(0, Short.valueOf((short) 1));
                expect(2, "repeated Short flags");
            }
        } finally {
            System.setOut(stdout);
        }
        final String text = log.toString();
        final int reports = text.split("wrong data type on hologram line", -1).length - 1;
        check(reports == 5, "reports=" + reports + "\n" + text);
        check(text.contains("line " + shortFlags.getEntityId() + " (entity flags reset)") && text.contains(" 0=Short:300 1=Short:300"), text);
        check(!text.contains("line " + good.getEntityId() + " "), "healthy line reported");
        System.out.println("WATCHER_GATE PASS fixed reports=" + reports);
    }

    static EntityHorse line(String name) {
        final EntityHorse horse = new EntityHorse();
        horse.worldObj = WORLD;
        horse.getDataWatcher().updateObject(10, name);
        horse.getDataWatcher().updateObject(11, Byte.valueOf((byte) 1));
        horse.getDataWatcher().updateObject(12, Integer.valueOf(-1700000));
        WORLD.loadedEntityList.add(horse);
        return horse;
    }

    static void expect(int lines, String what) {
        HologramFastPath.renderLines(null, 1.0F);
        check(HologramFastPath.lastFrameLines() == lines, what + ": drew " + HologramFastPath.lastFrameLines() + " of " + lines);
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
