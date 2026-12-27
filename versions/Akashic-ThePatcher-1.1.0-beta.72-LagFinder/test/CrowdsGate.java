import am2.soulbound.TrueSoulboundHandler;
import aroma1997.uncomplication.enet.Cable;
import aroma1997.uncomplication.enet.EnergyNetLocal;
import aroma1997.uncomplication.enet.IEnergyConductor;
import com.akashic.thepatcher.module.crowds.CrowdTransformer;
import com.denfop.Config;
import com.denfop.events.IUEventHandler;
import com.denfop.tiles.base.TileEntityCable;
import com.gildedgames.the_aether.AetherEventHandler;
import com.gildedgames.the_aether.items.ItemsAether;
import com.gildedgames.the_aether.network.AetherClient;
import com.gildedgames.the_aether.network.AetherNetwork;
import com.gildedgames.the_aether.player.PlayerAether;
import com.gildedgames.the_aether.world.AetherData;
import com.gildedgames.the_aether.world.AetherWorldProvider;
import com.seibel.distanthorizons.common.commonMixins.MixinChunkMapCommon;
import com.seibel.distanthorizons.common.util.threading.ServerThreadTaskHandler;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper;
import com.seibel.distanthorizons.core.api.internal.ServerApi;
import com.seibel.distanthorizons.core.render.MiraiRendererQuiescence;
import com.seibel.distanthorizons.forge17.ForgeServerProxy;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import flaxbeard.thaumicexploration.data.BoundJarNetworkManager;
import flaxbeard.thaumicexploration.tile.TileEntityBoundJar;
import ic2.core.item.armor.ItemArmorNanoSuit;
import ic2.core.item.armor.ItemArmorQuantumSuit;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import matteroverdrive.MatterOverdrive;
import matteroverdrive.api.network.IMatterNetworkHandler;
import matteroverdrive.handler.TickHandler;
import matteroverdrive.tile.IMOTickable;
import matteroverdrive.util.MOLog;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Plays the same random story twice, with the classes as the mods have them and with the changes of the real transformer, and
 * compares what the players and the worlds see. The fixtures have the instructions of the mods' own methods.
 */
public final class CrowdsGate {

    private static final String[] TARGETS = {"com.gildedgames.the_aether.player.PlayerAether", "com.gildedgames.the_aether.AetherEventHandler",
        "aroma1997.uncomplication.enet.EnergyNetLocal", "matteroverdrive.handler.TickHandler", "am2.soulbound.TrueSoulboundHandler",
        "com.denfop.events.IUEventHandler", "ic2.core.item.armor.ItemArmorNanoSuit", "ic2.core.item.armor.ItemArmorQuantumSuit",
        "flaxbeard.thaumicexploration.tile.TileEntityBoundJar", "com.seibel.distanthorizons.forge17.ForgeServerProxy"};

    public static void main(String[] args) throws Exception {
        final List<URL> path = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) path.add(new File(entry).toURI().toURL());
        Launch.blackboard = new HashMap<>();
        final LaunchClassLoader before = new LaunchClassLoader(path.toArray(new URL[0]));
        final LaunchClassLoader after = new LaunchClassLoader(path.toArray(new URL[0]));
        after.registerTransformer(CrowdTransformer.class.getName());
        try {
            for (String test : new String[] {"shapes", "switches", "lag", "horizons"}) {
                play(after, test);
                System.out.println(test + " PASS");
            }
            // A story gives what was seen, how much work it was, and the name of the work.
            for (String story : new String[] {"players", "sky", "keys", "cables", "shocks", "machines", "containers", "helmets", "jars"}) {
                final Object[] old = (Object[]) play(before, story), now = (Object[]) play(after, story);
                final List<?> seen = (List<?>) old[0], sees = (List<?>) now[0];
                check(seen.size() == sees.size() && seen.size() > 100, story + ": as long a story, " + seen.size() + " and " + sees.size());
                for (int i = 0; i < seen.size(); i++) check(seen.get(i).equals(sees.get(i)), story + " " + i + ": " + seen.get(i) + " but " + sees.get(i));
                System.out.println(story + " PASS " + old[2] + ": " + old[1] + " -> " + now[1]);
            }
            System.out.println("BETA72_CROWDS PASS java " + System.getProperty("java.version"));
        } catch (InvocationTargetException e) {
            e.getCause().printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static Object play(LaunchClassLoader loader, String name) throws Exception {
        Launch.classLoader = loader;
        Thread.currentThread().setContextClassLoader(loader);
        return Class.forName(CrowdsGate.class.getName(), true, loader).getMethod(name).invoke(null);
    }

    private static void check(boolean good, String what) {
        if (!good) throw new AssertionError(what);
    }

    /** If the classes here are the changed ones. */
    private static boolean changed() {
        for (Method method : AetherEventHandler.class.getMethods()) if (method.getName().equals("akashic$joined")) return true;
        return false;
    }

    private static byte[] bytes(String type) throws Exception {
        try (InputStream in = CrowdsGate.class.getClassLoader().getResourceAsStream(type.replace('.', '/') + ".class")) {
            final ByteArrayOutputStream all = new ByteArrayOutputStream();
            for (int one; (one = in.read()) >= 0;) all.write(one);
            return all.toByteArray();
        }
    }

    public static void shapes() throws Exception {
        final CrowdTransformer transformer = new CrowdTransformer();
        for (String target : TARGETS) {
            final byte[] own = bytes(target);
            final byte[] made = transformer.transform(target, target, own);
            check(made != own, "changed: " + target);
            check(transformer.transform(target, target, made) == made, "a class that is changed already stays: " + target);
            for (String other : TARGETS) {
                if (other.equals(target) || other.startsWith("ic2.") && target.startsWith("ic2.")) continue;
                final byte[] foreign = bytes(other);
                check(transformer.transform(target, target, foreign) == foreign, "another shape stays: " + target);
            }
        }
        // In the pack the local variables of the energy net have other numbers by the time the class gets here.
        final String cables = "aroma1997.uncomplication.enet.EnergyNetLocal";
        final ClassNode moved = new ClassNode();
        new ClassReader(bytes(cables)).accept(moved, 0);
        for (MethodNode method : moved.methods) {
            for (AbstractInsnNode each : method.instructions.toArray()) {
                if (each instanceof VarInsnNode && ((VarInsnNode) each).var > 4) ((VarInsnNode) each).var += ((VarInsnNode) each).var > 9 ? 7 : 1;
            }
        }
        final ClassWriter writer = new ClassWriter(0);
        moved.accept(writer);
        final byte[] renumbered = writer.toByteArray();
        check(transformer.transform(cables, cables, renumbered) != renumbered, "other numbers of local variables");
        final byte[] own = bytes(TARGETS[0]);
        check(transformer.transform("some.Type", "some.Type", own) == own, "another class");
        check(transformer.transform(TARGETS[0], TARGETS[0], null) == null, "a class that is not there");
        check(transformer.transform(TARGETS[0], TARGETS[0], new byte[] {1, 2, 3}).length == 3, "not a class");
    }

    public static void switches() throws Exception {
        final CrowdTransformer transformer = new CrowdTransformer();
        final List<String> list = new ArrayList<>();
        try {
            for (String target : TARGETS) {
                System.setProperty("akashic.crowds.skip", "Other," + target.substring(target.lastIndexOf('.') + 1));
                final byte[] own = bytes(target);
                check(transformer.transform(target, target, own) == own, "skipped: " + target);
                System.setProperty("akashic.crowds.skip", "Other");
                check(transformer.transform(target, target, own) != own, "not skipped: " + target);
            }
            System.setProperty("akashic.crowds.disable", "true");
            CrowdTransformer.register(list);
            check(list.isEmpty(), "off");
        } finally {
            System.clearProperty("akashic.crowds.skip");
            System.clearProperty("akashic.crowds.disable");
        }
        CrowdTransformer.register(list);
        check(list.equals(Arrays.asList(CrowdTransformer.class.getName())), "on");
    }

    /** Each client sees each player as before, from one second after it met the player on. */
    public static Object[] players() {
        final boolean changed = changed();
        final Random random = new Random(72);
        final World world = new World(new WorldProvider());
        final List<PlayerAether> online = new ArrayList<>();
        final List<Map<Integer, Integer>> met = new ArrayList<>();
        AetherClient.ALL.clear();
        AetherNetwork.sent = 0;
        AetherNetwork.ORDER.setLength(0);
        int ids = 100;
        for (int i = 0; i < 6; i++) {
            online.add(join(world, ids++, null));
            AetherClient.ALL.add(new AetherClient());
            met.add(new TreeMap<>());
        }
        final List<Object> seen = new ArrayList<>();
        for (int tick = 0; tick < 6000; tick++) {
            // Not even a clock that goes back stops the messages.
            world.time += tick == 3000 ? -2500 : 1;
            for (AetherClient client : AetherClient.ALL) client.tick();
            for (int i = 0; i < online.size(); i++) {
                final PlayerAether player = online.get(i);
                if (random.nextInt(60) == 0) player.shouldRenderHalo ^= true;
                if (random.nextInt(60) == 0) player.shouldRenderGlow ^= true;
                if (random.nextInt(60) == 0) player.shouldRenderCape ^= true;
                if (random.nextInt(200) == 0) player.seenSpiritDialog ^= true;
                if (random.nextInt(200) == 0) player.shouldGetPortal ^= true;
                if (random.nextInt(300) == 0) {
                    player.isPoisoned = true;
                    player.poisonTime = random.nextInt(100);
                }
                // Cured in the middle.
                if (random.nextInt(300) == 0) player.poisonTime = 0;
                final int event = random.nextInt(900);
                if (event == 0) {
                    // Leaves, and another one comes.
                    for (int c = 0; c < met.size(); c++) {
                        met.get(c).remove(player.getEntity().id);
                        AetherClient.ALL.get(c).players.remove(player.getEntity().id);
                    }
                    online.set(i, join(world, ids++, null));
                } else if (event == 1) {
                    // Back to life: another object with the same number.
                    online.set(i, join(world, player.getEntity().id, player));
                    AetherClient.ALL.get(i).sees(player.getEntity().id);
                    met.get(i).put(player.getEntity().id, tick);
                } else if (event == 2) {
                    // To another dimension, where the own game makes a new player.
                    player.getEntity().field_71093_bK ^= 1;
                    AetherClient.ALL.get(i).sees(player.getEntity().id);
                    met.get(i).put(player.getEntity().id, tick);
                }
                // The own game knows its player from the start, and the others come and go.
                if (!met.get(i).containsKey(online.get(i).getEntity().id)) {
                    met.get(i).put(online.get(i).getEntity().id, tick);
                    AetherClient.ALL.get(i).sees(online.get(i).getEntity().id);
                }
                final int other = online.get(random.nextInt(online.size())).getEntity().id;
                if (random.nextInt(80) == 0 && other != online.get(i).getEntity().id) {
                    met.get(i).put(other, tick);
                    AetherClient.ALL.get(i).sees(other);
                }
            }
            final Map<Integer, int[]> truth = new TreeMap<>();
            for (PlayerAether player : online) {
                truth.put(player.getEntity().id, new int[] {player.shouldRenderHalo ? 1 : 0, player.shouldRenderGlow ? 1 : 0,
                    player.shouldRenderCape ? 1 : 0, player.poisonTime, player.seenSpiritDialog ? 1 : 0});
                player.onUpdate();
            }
            final StringBuilder all = new StringBuilder();
            for (int c = 0; c < met.size(); c++) {
                for (Map.Entry<Integer, Integer> one : met.get(c).entrySet()) {
                    final boolean own = one.getKey() == online.get(c).getEntity().id;
                    final int[] state = AetherClient.ALL.get(c).players.get(one.getKey());
                    // The own player at once, the others after 19 ticks more at most.
                    final int patience = changed && !own ? 19 : 0;
                    if (tick - one.getValue() >= patience) {
                        check(Arrays.equals(state, truth.get(one.getKey())), "tick " + tick + ", client " + c + ", player " + one.getKey() + ": "
                            + Arrays.toString(state) + " is " + Arrays.toString(truth.get(one.getKey())));
                    }
                    if (own || tick - one.getValue() >= 19) all.append(one.getKey()).append(Arrays.toString(state));
                }
            }
            seen.add(all.toString());
        }
        check(AetherNetwork.ORDER.toString().startsWith("PacketPerkChanged PacketPerkChanged PacketCapeChanged PacketSendPoisonTime PacketSendSeenDialogue"
            + " PacketPortalItem PacketPerkChanged"), "the order of the messages");
        // The other side sends nothing, as before.
        final int sent = AetherNetwork.sent;
        world.field_72995_K = true;
        for (PlayerAether player : online) player.onUpdate();
        check(AetherNetwork.sent == sent, "nothing from a client");
        return new Object[] {seen, AetherNetwork.sent, "messages about 6 busy players in 5 minutes"};
    }

    private static PlayerAether join(World world, int id, PlayerAether old) {
        final EntityPlayer player = new EntityPlayer();
        player.id = id;
        player.field_70170_p = world;
        final PlayerAether data = new PlayerAether(player);
        if (old != null) {
            data.shouldRenderHalo = old.shouldRenderHalo;
            data.shouldRenderCape = old.shouldRenderCape;
            data.seenSpiritDialog = old.seenSpiritDialog;
        }
        return data;
    }

    private static void post(AetherEventHandler handler, net.minecraft.entity.Entity entity, World world) throws Exception {
        final EntityJoinWorldEvent event = new EntityJoinWorldEvent(entity, world);
        for (Method method : AetherEventHandler.class.getMethods()) {
            if (method.isAnnotationPresent(SubscribeEvent.class) && method.getParameterTypes()[0] == EntityJoinWorldEvent.class) method.invoke(handler, event);
        }
    }

    /** At the end of each tick each player in the Aether knows the two flags, and so does everybody else after a second. */
    public static Object[] sky() throws Exception {
        final boolean changed = changed();
        final Random random = new Random(5);
        final AetherEventHandler handler = new AetherEventHandler();
        final World world = new World(new AetherWorldProvider()), plains = new World(new WorldProvider());
        AetherClient.ALL.clear();
        AetherNetwork.sent = 0;
        final List<Object> seen = new ArrayList<>();
        final List<Integer> since = new ArrayList<>();
        for (int tick = 0; tick < 4000; tick++) {
            if (random.nextInt(150) == 0) {
                final AetherClient client = new AetherClient();
                AetherClient.ALL.add(client);
                final boolean there = random.nextBoolean();
                since.add(there ? -1000 : tick);
                final EntityPlayer player = new EntityPlayer();
                post(handler, player, there ? world : plains);
            }
            for (TickEvent.Phase phase : TickEvent.Phase.values()) {
                if (random.nextInt(100) == 0) AetherData.DATA.day ^= true;
                if (random.nextInt(100) == 0) AetherData.DATA.cycle ^= true;
                handler.onWorldTick(new TickEvent.WorldTickEvent(phase, plains));
                handler.onWorldTick(new TickEvent.WorldTickEvent(phase, world));
                check(((AetherWorldProvider) world.field_73011_w).getIsEternalDay() == AetherData.DATA.day, "the world itself knows at once");
                check(((AetherWorldProvider) world.field_73011_w).getShouldCycleCatchup() == AetherData.DATA.cycle, "the world itself knows at once");
            }
            final StringBuilder all = new StringBuilder();
            for (int i = 0; i < since.size(); i++) {
                final AetherClient client = AetherClient.ALL.get(i);
                if (tick - since.get(i) < 19) continue;
                check(client.day == (AetherData.DATA.day ? 1 : 0) && client.cycle == (AetherData.DATA.cycle ? 1 : 0), "tick " + tick + ", client " + i);
                all.append(client.day).append(client.cycle).append(' ');
            }
            seen.add(all.toString());
        }
        check(!changed || AetherNetwork.sent < 4000 * 4 / 20, "few messages: " + AetherNetwork.sent);
        return new Object[] {seen, AetherNetwork.sent, "messages about the sky in 200 seconds"};
    }

    /** Dungeon keys cannot be destroyed. */
    public static Object[] keys() throws Exception {
        final boolean changed = changed();
        final Random random = new Random(9);
        final AetherEventHandler handler = new AetherEventHandler();
        final World world = new World(new WorldProvider());
        final int[] asked = {0};
        world.field_72996_f = new ArrayList<Object>() {
            @Override
            public java.util.Iterator<Object> iterator() {
                asked[0] += size();
                return super.iterator();
            }
        };
        for (int i = 0; i < 300; i++) world.field_72996_f.add(new EntityLivingBase());
        final Item stone = new Item();
        final List<Object> seen = new ArrayList<>();
        final List<EntityItem> all = new ArrayList<>();
        final List<Integer> since = new ArrayList<>();
        EntityItem.complaints = 0;
        for (int tick = 0; tick < 3000; tick++) {
            if (random.nextInt(10) == 0) {
                final EntityItem item = new EntityItem();
                item.id = tick;
                final int kind = random.nextInt(4);
                if (kind < 2) item.func_70096_w().set(new ItemStack(kind == 0 ? ItemsAether.dungeon_key : stone));
                final int complaints = EntityItem.complaints;
                post(handler, item, world);
                check(EntityItem.complaints == complaints, "no error in the log about an item without content");
                check(!changed || item.indestructible() == (kind == 0), "a key is safe before it is in the world");
                world.field_72996_f.add(item);
                // Some code gives the content after it.
                if (kind >= 2) item.func_70096_w().set(new ItemStack(kind == 2 ? ItemsAether.dungeon_key : stone));
                all.add(item);
                since.add(kind == 1 || kind == 3 ? tick + 5 : tick - 100);
            }
            // A stone becomes a key on the ground: ten ticks at most.
            for (int i = 0; i < all.size(); i++) {
                if (since.get(i) == tick) all.get(i).func_70096_w().set(new ItemStack(random.nextBoolean() ? ItemsAether.dungeon_key : stone));
            }
            handler.onWorldTick(new TickEvent.WorldTickEvent(TickEvent.Phase.START, world));
            handler.onWorldTick(new TickEvent.WorldTickEvent(TickEvent.Phase.END, world));
            final StringBuilder safe = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                final boolean key = all.get(i).func_92059_d().func_77973_b() == ItemsAether.dungeon_key;
                if (tick < since.get(i) + 9 && since.get(i) >= tick - 9) continue;
                check(all.get(i).indestructible() == key, "tick " + tick + ", item " + i + " is a key: " + key);
                safe.append(key ? 1 : 0);
            }
            seen.add(safe.toString());
        }
        // In the game of a player nothing is made safe there, as before.
        final World remote = new World(new WorldProvider());
        remote.field_72995_K = true;
        final EntityItem item = new EntityItem();
        item.func_70096_w().set(new ItemStack(ItemsAether.dungeon_key));
        post(handler, item, remote);
        check(!item.indestructible(), "the other side");
        return new Object[] {seen, asked[0], "entities looked at in 150 seconds"};
    }

    public static Object[] cables() {
        return cables(false);
    }

    public static Object[] shocks() {
        return cables(true);
    }

    private static Object[] cables(boolean damage) {
        final boolean changed = changed();
        final Random random = new Random(11);
        Config.damagecable = damage;
        final World world = new World(new WorldProvider());
        final EnergyNetLocal net = new EnergyNetLocal(world);
        final List<Cable> cables = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            final EntityLivingBase cow = i % 3 == 0 ? new EntityPlayer() : new EntityLivingBase();
            cow.id = i;
            cow.field_70121_D = AxisAlignedBB.func_72330_a(i * 5, 0, 0, i * 5 + 1, 1, 1);
            world.field_72996_f.add(cow);
        }
        final List<EnergyNetLocal.EnergyPath> paths = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final EnergyNetLocal.EnergyPath path = new EnergyNetLocal.EnergyPath();
            path.minX = i * 8;
            path.maxX = path.minX + 8;
            path.minInsulationEnergyAbsorption = path.minInsulationBreakdownEnergy = path.minConductorBreakdownEnergy = 90;
            for (int x = path.minX; x < path.maxX; x++) {
                final double insulation = random.nextInt(4) * 10;
                final Cable cable = random.nextInt(4) == 0 ? new TileEntityCable(x, insulation) : new Cable(x, insulation);
                cables.add(cable);
                path.conductors.add(cable);
                path.minInsulationEnergyAbsorption = Math.min(path.minInsulationEnergyAbsorption, insulation);
                path.minInsulationBreakdownEnergy = Math.min(path.minInsulationBreakdownEnergy, insulation + 30);
            }
            paths.add(path);
        }
        final List<Object> seen = new ArrayList<>();
        for (int tick = 0; tick < 2000; tick++) {
            net.onTickStart();
            check(!changed || net.noted() == 0, "no animal is kept");
            net.paths.clear();
            for (EnergyNetLocal.EnergyPath path : paths) if (random.nextInt(3) > 0) net.paths.put(path, (double) random.nextInt(tick < 1500 ? 35 : 95));
            final StringBuilder all = new StringBuilder().append(net.emitEnergyFrom(new ChunkCoordinates(), null, tick));
            for (Cable cable : cables) all.append(' ').append(cable.insulation).append(cable.gone);
            for (EnergyNetLocal.EnergyPath path : paths) {
                all.append(' ').append(path.totalEnergyConducted).append('/').append(path.maxSendedEnergy).append('/').append(path.minInsulationEnergyAbsorption);
            }
            seen.add(all.append(' ').append(net.hurt).toString());
            net.hurt.setLength(0);
        }
        check(!changed || damage || world.searches == 0, "no search: " + world.searches);
        return new Object[] {seen, world.searches, "searches for entities near bare cables, damage " + (damage ? "on" : "off") + ", 100 seconds of 8 ways"};
    }

    /** What the machines did, in order. */
    private static final StringBuilder DONE = new StringBuilder();
    private static Random fate;
    private static int numbers;

    private static class Chest extends TileEntity {}

    private static class Machine extends TileEntity implements IMOTickable {
        private final int number = numbers++;

        @Override
        public void onServerTick(TickEvent.Phase phase, World world) {
            DONE.append(number).append(phase == TickEvent.Phase.START ? "s " : "e ");
            final int what = fate.nextInt(400);
            final List<Object> tiles = world.field_147482_g;
            if (what == 0) tiles.add(new Machine());
            else if (what == 1) tiles.add(0, new Machine());
            else if (what == 2) tiles.remove(fate.nextInt(tiles.size()));
            else if (what == 3) tiles.remove(this);
            else if (what == 4) throw new IllegalStateException("a broken machine");
            else if (what == 5) throw new StackOverflowError();
            else if (what == 6) world.field_147482_g = new ArrayList<>(tiles.subList(0, tiles.size() / 2 + 1));
            else if (what == 7) tiles.add(fate.nextInt(tiles.size()), new Chest());
        }
    }

    private static final class Router extends Machine implements IMatterNetworkHandler {}

    public static Object[] machines() throws Exception {
        final boolean changed = changed();
        fate = new Random(3);
        numbers = 0;
        final TickHandler handler = new TickHandler();
        final List<Object> seen = new ArrayList<>();
        long places = 0;
        MOLog.errors = 0;
        for (int round = 0; round < 60; round++) {
            final World[] worlds = {new World(new WorldProvider()), new World(new WorldProvider())};
            for (World world : worlds) {
                // Another kind of list goes the long way.
                if (round % 6 == 1) world.field_147482_g = new LinkedList<>();
                if (round % 6 == 2) world.field_147482_g = new ArrayList<Object>() {};
                final int size = fate.nextInt(4) == 0 ? fate.nextInt(3) : fate.nextInt(400);
                for (int i = 0; i < size; i++) {
                    final int kind = fate.nextInt(30);
                    world.field_147482_g.add(kind == 0 ? new Machine() : kind == 1 ? new Router() : kind == 2 ? null : new Chest());
                }
            }
            for (int tick = 0; tick < 50; tick++) {
                for (World world : worlds) {
                    for (TickEvent.Phase phase : TickEvent.Phase.values()) {
                        places += world.field_147482_g.size();
                        handler.onWorldTick(new TickEvent.WorldTickEvent(phase, world));
                        // The world itself between the two.
                        if (fate.nextInt(20) == 0) world.field_147482_g.add(fate.nextBoolean() ? new Machine() : new Chest());
                        if (fate.nextInt(20) == 0 && !world.field_147482_g.isEmpty()) world.field_147482_g.remove(world.field_147482_g.size() - 1);
                    }
                }
                seen.add(DONE.append(MOLog.errors).append(' ').append(handler.matterNetworkTickHandler.before).append(' ')
                    .append(handler.matterNetworkTickHandler.after).append(' ').append(MatterOverdrive.moWorld.ticks).append(' ')
                    .append(worlds[0].field_147482_g.size()).append(' ').append(worlds[1].field_147482_g.size()).toString());
                DONE.setLength(0);
            }
        }
        check(MOLog.errors > 10, "some machines are broken");

        // A calm world, as most are.
        final World calm = new World(new WorldProvider());
        for (int i = 0; i < 5000; i++) calm.field_147482_g.add(new Chest());
        final long start = looked(changed);
        for (int tick = 0; tick < 100; tick++) {
            for (TickEvent.Phase phase : TickEvent.Phase.values()) handler.onWorldTick(new TickEvent.WorldTickEvent(phase, calm));
        }
        if (changed) {
            final Field world = Class.forName("com.akashic.thepatcher.module.crowds.Tickables").getDeclaredField("world");
            world.setAccessible(true);
            check(world.get(null) == null, "no world is kept after its tick");
        }
        return new Object[] {seen, changed ? looked(true) - start : 100 * 2 * 5000L, "looks at 5000 tiles in 100 ticks"};
    }

    private static long looked(boolean changed) throws Exception {
        if (!changed) return 0;
        final Field looked = Class.forName("com.akashic.thepatcher.module.crowds.Tickables").getDeclaredField("looked");
        looked.setAccessible(true);
        return looked.getLong(null);
    }

    public static class Monitor extends Container {
        public Object getItemMonitor() {
            return null;
        }
    }

    public static class MonitorChild extends Monitor {}

    public static class MonitorWithName extends Container {
        public Object getItemMonitor(String name) {
            return null;
        }
    }

    public static class MonitorHidden extends Container {
        Object getItemMonitor() {
            return null;
        }
    }

    public static Object[] containers() {
        final Container[] all = {null, new Container(), new Monitor(), new MonitorChild(), new MonitorWithName(), new MonitorHidden(), new Container() {},
            new appeng.container.ContainerTerminal(), new thaumicenergistics.ContainerCells(), new com.glodblock.ContainerFluids()};
        final boolean[] answers = {false, false, true, true, false, false, false, true, true, true};
        final Random random = new Random(1);
        final List<Object> seen = new ArrayList<>();
        for (int i = 0; i < 20000; i++) {
            final int which = random.nextInt(all.length);
            final boolean answer = TrueSoulboundHandler.ask(all[which]);
            check(answer == answers[which], "container " + which);
            seen.add(answer);
        }
        final long start = System.nanoTime();
        for (int i = 0; i < 200000; i++) TrueSoulboundHandler.ask(all[1]);
        return new Object[] {seen, (System.nanoTime() - start) / 200000, "nanoseconds for one question about a chest"};
    }

    /** The helmets: who has to see in the dark does, blindness and energy are the same to the tick. */
    public static Object[] helmets() {
        final boolean changed = changed();
        final Random random = new Random(21);
        final World world = new World(new WorldProvider());
        final List<Object> seen = new ArrayList<>();
        int sent = 0;
        for (int helmet = 0; helmet < 3; helmet++) {
            final EntityPlayer player = new EntityPlayer();
            player.id = helmet;
            player.field_70170_p = world;
            player.field_70163_u = 70;
            final ItemArmorNanoSuit nano = new ItemArmorNanoSuit();
            final ItemArmorQuantumSuit quantum = new ItemArmorQuantumSuit();
            final IUEventHandler handler = new IUEventHandler();
            int since = 1000;
            for (int tick = 0; tick < 6000; tick++) {
                if (random.nextInt(300) == 0) player.nightVision ^= true;
                if (random.nextInt(300) == 0) world.light = random.nextInt(16);
                if (random.nextInt(1000) == 0) world.day ^= true;
                // Milk.
                if (random.nextInt(700) == 0) player.effects.clear();
                // A weaker and a stronger one from elsewhere.
                if (random.nextInt(900) == 0) player.func_70690_d(new PotionEffect(Potion.field_76439_r.field_76415_H, 1 + random.nextInt(400), 0, false));
                player.tickEffects();
                if (helmet == 0) nano.onArmorTick(world, player, null);
                else if (helmet == 1) quantum.onArmorTick(world, player, null);
                else handler.UpdateNightVision(new LivingEvent.LivingUpdateEvent(player));

                final boolean dark = player.nightVision && (helmet < 2 ? world.light <= 8 : world.light < 8 || !world.day);
                since = dark ? 0 : since + 1;
                final PotionEffect night = player.func_70660_b(Potion.field_76439_r), blind = player.func_70660_b(Potion.field_76440_q);
                if (dark) check(night != null && night.func_76459_b() >= (changed ? 220 : 300), "it is there, and far from the flicker of the last 10 seconds");
                seen.add((dark ? night.toString().substring(0, 4) : "-") + (blind == null ? "" : blind + ":" + blind.duration) + " " + nano.energy + " " + quantum.energy);
            }
            sent += player.sent;
        }
        return new Object[] {seen, sent, "messages about effects of 3 helmets in 5 minutes each"};
    }

    /** On a slow server the effect runs out for the player before it does for the server. */
    public static void lag() throws Exception {
        final Method due = Class.forName("com.akashic.thepatcher.module.crowds.NightVision").getDeclaredMethod("due", EntityPlayer.class, long.class);
        due.setAccessible(true);
        final World world = new World(new WorldProvider());
        final EntityPlayer player = new EntityPlayer();
        player.field_70170_p = world;
        int shown = 0, given = 0;
        // Ten seconds of ticks that take a second each.
        for (int tick = 0; tick < 400; tick++) {
            shown -= 20;
            player.tickEffects();
            if ((Boolean) due.invoke(null, player, 5_000_000_000L + tick * 1_000_000_000L)) {
                player.func_70690_d(new PotionEffect(Potion.field_76439_r.field_76415_H, 300, 0, true));
                shown = 300;
                given++;
            }
            check(shown >= 220, "tick " + tick + ": the player still sees " + shown);
        }
        check(given == 100, "every four seconds: " + given);
        world.field_72995_K = true;
        check(!(Boolean) due.invoke(null, player, Long.MAX_VALUE), "in the player's own game only the time that is left counts");
    }

    /** Each player near a jar knows its content at the end of each tick. */
    public static Object[] jars() {
        final Random random = new Random(33);
        final Aspect[] aspects = {null, new Aspect(), new Aspect()};
        final String[] names = {"a", "b", "c"};
        final World world = new World(new WorldProvider());
        final List<TileEntityBoundJar> jars = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            final TileEntityBoundJar jar = new TileEntityBoundJar();
            jar.field_145850_b = world;
            jar.field_145851_c = i;
            jar.networkName = names[random.nextInt(3)];
            jars.add(jar);
        }
        final String[] known = new String[20];
        final List<Object> seen = new ArrayList<>();
        int marks = 0;
        for (int tick = 0; tick < 6000; tick++) {
            world.time += tick == 4000 ? -3000 : 1;
            if (random.nextInt(400) == 0) {
                final AspectList list = BoundJarNetworkManager.getAspect(names[random.nextInt(3)]);
                list.amount = random.nextInt(64);
                list.aspect = aspects[list.amount == 0 ? 0 : 1 + random.nextInt(2)];
            }
            for (int i = 0; i < 20; i++) {
                final TileEntityBoundJar jar = jars.get(i);
                // A seal gives it another colour or network, and tells nobody.
                if (random.nextInt(2000) == 0) jar.colour = random.nextInt(16);
                if (random.nextInt(4000) == 0) jar.networkName = new String(names[random.nextInt(3)]);
                world.marks = 0;
                jar.func_145845_h();
                if (world.marks > 0) {
                    marks++;
                    known[i] = jar.accessTicks + " " + jar.amount + " " + Arrays.asList(aspects).indexOf(jar.aspect) + " " + jar.colour + " " + jar.networkName;
                }
            }
            seen.add(Arrays.toString(known));
        }
        return new Object[] {seen, marks, "messages about 20 jars in 5 minutes"};
    }

    /** Distant terrain is only left out when nobody can see it. */
    public static void horizons() throws Exception {
        final WorldServer world = new WorldServer(new WorldProvider());
        DimensionManager.world = world;
        for (int which = 0; which < 32; which++) {
            final boolean dedicated = (which & 1) != 0, off = (which & 2) != 0, open = (which & 4) != 0, ready = (which & 8) != 0, own = (which & 16) == 0;
            MiraiRendererQuiescence.active = off;
            final IntegratedServer server = new IntegratedServer();
            server.open = open;
            MinecraftServer.server = dedicated ? new MinecraftServer() : server;
            final World where = own ? world : new World(new WorldProvider());
            final Chunk chunk = new Chunk(where);
            chunk.field_76646_k = ready;
            chunk.field_150814_l = ready || which % 3 == 0;
            final boolean wanted = own && (dedicated || !off || open);
            final String what = "dedicated " + dedicated + ", off " + off + ", open " + open + ", ready " + ready + ", own " + own;
            final ForgeServerProxy proxy = new ForgeServerProxy(dedicated);

            ChunkWrapper.made = ServerApi.INSTANCE.loaded = MixinChunkMapCommon.saved = ServerThreadTaskHandler.INSTANCE.queued = 0;
            proxy.serverChunkLoadEvent(new ChunkEvent.Load(chunk));
            check(ServerApi.INSTANCE.loaded == (wanted && ready ? 1 : 0), "loaded: " + what);
            check(ChunkWrapper.made == ServerApi.INSTANCE.loaded, "no copy for nothing: " + what);
            proxy.serverChunkSaveEvent(new ChunkDataEvent.Save(chunk));
            check(MixinChunkMapCommon.saved == (wanted ? 1 : 0), "saved: " + what);
            proxy.clickBlockEvent(new PlayerInteractEvent(where, 1, 2));
            check(ServerThreadTaskHandler.INSTANCE.queued == (wanted ? 1 : 0), "clicked: " + what);
        }
        // Turned on again in the game: the next chunk is there.
        MinecraftServer.server = new IntegratedServer();
        final ForgeServerProxy proxy = new ForgeServerProxy(false);
        MixinChunkMapCommon.saved = 0;
        for (int i = 0; i < 10; i++) {
            MiraiRendererQuiescence.active = i % 2 == 0;
            proxy.serverChunkSaveEvent(new ChunkDataEvent.Save(new Chunk(world)));
            check(MixinChunkMapCommon.saved == (i + 1) / 2, "follows the setting");
        }
        // Without Mirai's question it builds, as before.
        MiraiRendererQuiescence.active = MiraiRendererQuiescence.missing = true;
        for (int i = 0; i < 3; i++) proxy.serverChunkSaveEvent(new ChunkDataEvent.Save(new Chunk(world)));
        check(MixinChunkMapCommon.saved == 8, "without the question");
    }
}
