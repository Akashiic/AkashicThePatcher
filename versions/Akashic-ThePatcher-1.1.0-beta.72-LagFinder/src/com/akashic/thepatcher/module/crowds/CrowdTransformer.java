package com.akashic.thepatcher.module.crowds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Work of the server tick, and packets, that grow with the players, the machines or the entities of a world.
 *
 *   PlayerAether.onUpdate (The Aether): see PlayerNews.
 *   AetherEventHandler.onWorldTick (The Aether): see WorldNews.
 *   EnergyNetLocal (IndustrialUpgrade): see CableShocks.
 *   TickHandler.onWorldTick (Matter Overdrive): see Tickables.
 *   TrueSoulboundHandler.isVirtualNetworkContainer (Ars Magica 2): see NetworkContainers.
 *   IUEventHandler.UpdateNightVision (IndustrialUpgrade), ItemArmorNanoSuit and ItemArmorQuantumSuit (IndustrialCraft 2): see NightVision.
 *   TileEntityBoundJar.updateEntity (Thaumic Exploration): see JarNews.
 *   ForgeServerProxy (Distant Horizons, Mirai): see QuietHorizons.
 *
 * All of it runs where the world is: on the server, or in the game of a single player. No packet has another content, so either side
 * can have this JAR without the other.
 *
 * A class with another shape is left as it is. Kill-switches: -Dakashic.crowds.disable=true for all, or
 * -Dakashic.crowds.skip=PlayerAether,TickHandler,... (simple class names) for some.
 */
public final class CrowdTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.crowds.disable", SKIP = "akashic.crowds.skip";

    private static final String HERE = "com/akashic/thepatcher/module/crowds/";
    private static final String AETHER = "com/gildedgames/the_aether/";
    private static final String PLAYER = AETHER + "player/PlayerAether";
    private static final String AETHER_EVENTS = AETHER + "AetherEventHandler";
    private static final String CABLES = "aroma1997/uncomplication/enet/EnergyNetLocal";
    private static final String MACHINES = "matteroverdrive/handler/TickHandler";
    private static final String SOULBOUND = "am2/soulbound/TrueSoulboundHandler";
    private static final String HELMETS = "com/denfop/events/IUEventHandler";
    private static final String NANO = "ic2/core/item/armor/ItemArmorNanoSuit", QUANTUM = "ic2/core/item/armor/ItemArmorQuantumSuit";
    private static final String JAR = "flaxbeard/thaumicexploration/tile/TileEntityBoundJar";
    private static final String HORIZONS = "com/seibel/distanthorizons/forge17/ForgeServerProxy";

    private static final String WORLD = "net/minecraft/world/World";
    private static final String ANY_PLAYER = "net/minecraft/entity/player/EntityPlayer";
    private static final String WORLD_TICK = "Lcpw/mods/fml/common/gameevent/TickEvent$WorldTickEvent;";
    private static final String MESSAGE = "Lcpw/mods/fml/common/network/simpleimpl/IMessage;";
    private static final String JOIN = "Lnet/minecraftforge/event/entity/EntityJoinWorldEvent;";
    private static final String NEWS = "akashic$news", JOINED = "akashic$joined";

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Crowds: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(CrowdTransformer.class.getName());
    }

    private static int expected(String type) {
        switch (type) {
            case PLAYER:
            case SOULBOUND:
            case HELMETS:
            case NANO:
            case QUANTUM:
            case JAR:
                return 1;
            case CABLES:
            case MACHINES:
                return 2;
            case AETHER_EVENTS:
            case HORIZONS:
                return 3;
            default:
                return 0;
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        final String type = transformedName.replace('.', '/');
        final int expected = expected(type);
        if (expected == 0) return bytes;
        if (("," + System.getProperty(SKIP, "") + ",").contains("," + type.substring(type.lastIndexOf('/') + 1) + ",")) {
            BundleLog.info("Crowds: skipped by -D" + SKIP + ": " + transformedName + ".");
            return bytes;
        }
        try {
            final ClassReader reader = new ClassReader(bytes);
            final ClassNode node = new ClassNode(Opcodes.ASM5);
            reader.accept(node, 0);
            final int edits = edit(node, type);
            if (edits != expected) {
                BundleLog.info("Crowds: not applied to " + transformedName + ", unexpected shape (" + edits + " of " + expected + ").");
                return bytes;
            }
            // No edit needs another frame: they add no jump, or remove the code between two frames.
            final ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            BundleLog.info("Crowds: applied to " + transformedName + ".");
            return writer.toByteArray();
        } catch (RuntimeException error) {
            BundleLog.error("Crowds: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static int edit(ClassNode node, String type) {
        int edits = 0;
        // Methods can be added on the way.
        for (MethodNode method : node.methods.toArray(new MethodNode[0])) {
            final String id = method.name + method.desc;
            switch (type) {
                case PLAYER:
                    if (id.equals("onUpdate()V")) edits += news(node, method);
                    break;
                case AETHER_EVENTS:
                    if (id.equals("onWorldTick(" + WORLD_TICK + ")V")) edits += aether(node, method);
                    break;
                case CABLES:
                    if (id.equals("onTickStart()V") || method.name.equals("emitEnergyFrom")) edits += cables(method);
                    break;
                case MACHINES:
                    if (id.equals("onWorldTick(" + WORLD_TICK + ")V")) edits += machines(method);
                    break;
                case SOULBOUND:
                    if (id.equals("isVirtualNetworkContainer(Lnet/minecraft/inventory/Container;)Z")) edits += containers(method);
                    break;
                case HELMETS:
                    if (method.name.equals("UpdateNightVision")) edits += nightVision(method);
                    break;
                case NANO:
                case QUANTUM:
                    if (method.name.equals("onArmorTick")) edits += nightVision(method);
                    break;
                case JAR:
                    if (id.equals("func_145845_h()V")) edits += jar(node, method);
                    break;
                default:
                    if (method.name.equals("serverChunkLoadEvent") || method.name.equals("serverChunkSaveEvent")
                        || method.name.equals("clickBlockEvent")) edits += horizons(method);
            }
        }
        return edits;
    }

    /** The six messages become one call. */
    private static int news(ClassNode node, MethodNode method) {
        final AbstractInsnNode start = next(method.instructions.getFirst());
        final JumpInsnNode client = (JumpInsnNode) first(start, Opcodes.IFNE);
        if (client == null || !shape(start, client).equals("a0 player field_70170_p field_72995_K j")) return 0;
        final String player = "a0 getEntity() ", number = player + "func_145782_y() ", send = "<init>() sendToAll()";
        final String perk = "new:PacketPerkChanged dup " + number;
        if (!shape(client.getNext(), client.label).equals(perk + "Halo a0 shouldRenderHalo " + send + " " + perk + "Glow a0 shouldRenderGlow " + send
            + " new:PacketCapeChanged dup " + number + "a0 shouldRenderCape " + send
            + " new:PacketSendPoisonTime dup " + player + "a0 poisonTime " + send
            + " new:PacketSendSeenDialogue dup " + player + "a0 seenSpiritDialog " + send
            + " new:PacketPortalItem dup " + player + "a0 shouldGetPortal " + send)) return 0;

        for (AbstractInsnNode each = client.getNext(); each != client.label;) {
            final AbstractInsnNode after = each.getNext();
            if (each.getOpcode() >= 0) method.instructions.remove(each);
            each = after;
        }
        final InsnList call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        keep(call, node, "PlayerNews", "(ZL" + PLAYER + ";L" + HERE + "PlayerNews;)L" + HERE + "PlayerNews;");
        method.instructions.insertBefore(client, call);
        method.instructions.remove(client);
        return 1;
    }

    /** With the arguments and this object on the stack: field = Helper.tell(arguments, this, field). */
    private static void keep(InsnList call, ClassNode node, String helper, String desc) {
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_TRANSIENT, NEWS, "L" + HERE + helper + ";", null, null));
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, NEWS, "L" + HERE + helper + ";"));
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + helper, "tell", desc, false));
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new InsnNode(Opcodes.SWAP));
        call.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, NEWS, "L" + HERE + helper + ";"));
    }

    private static int aether(ClassNode node, MethodNode method) {
        int edits = 0;
        for (AbstractInsnNode each : method.instructions.toArray()) {
            if (!(each instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) each;
            if (call.name.equals("sendToAll") && call.desc.equals("(" + MESSAGE + ")V")) {
                final String made = shape(back(call, 5), call);
                final boolean day = made.equals("new:PacketSendEternalDay dup a4 getIsEternalDay() <init>() sendToAll()");
                if (!day && !made.equals("new:PacketSendShouldCycle dup a4 getShouldCycleCatchup() <init>() sendToAll()")) return 0;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 1));
                redirect(call, "WorldNews", day ? "day" : "cycle", "(" + MESSAGE + WORLD_TICK + ")V");
                edits++;
            } else if (call.name.equals("iterator") && call.desc.equals("()Ljava/util/Iterator;")) {
                // The whole rest of the method is the loop.
                if (!shape(back(call, 3), null).equals("a1 world field_72996_f iterator() A2 a2 hasNext() j a2 next() A3 a3 is:EntityItem j a3 to:EntityItem"
                    + " A4 a4 func_92059_d() func_77973_b() dungeon_key j Entity a4 4 valueOf() 5 189 dup 3 invulnerable 83 dup 4 field_83001_bt 83"
                    + " setPrivateValue() j return")) return 0;
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 1));
                redirect(call, "WorldNews", "entities", "(Ljava/util/List;" + WORLD_TICK + ")Ljava/util/Iterator;");
                edits++;
            }
        }
        // The class is registered on both event buses, which look for annotated methods.
        final MethodNode joined = new MethodNode(Opcodes.ASM5, Opcodes.ACC_PUBLIC, JOINED, "(" + JOIN + ")V", null, null);
        joined.visitAnnotation("Lcpw/mods/fml/common/eventhandler/SubscribeEvent;", true).visitEnd();
        joined.visitVarInsn(Opcodes.ALOAD, 1);
        joined.visitMethodInsn(Opcodes.INVOKESTATIC, HERE + "WorldNews", "joined", "(" + JOIN + ")V", false);
        joined.visitInsn(Opcodes.RETURN);
        joined.visitMaxs(1, 2);
        node.methods.add(joined);
        return edits;
    }

    private static int cables(MethodNode method) {
        if (method.name.equals("onTickStart")) {
            final InsnList call = new InsnList();
            call.add(new VarInsnNode(Opcodes.ALOAD, 0));
            call.add(new FieldInsnNode(Opcodes.GETFIELD, CABLES, "entityLivingToShockEnergyMap", "Ljava/util/Map;"));
            call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + "CableShocks", "start", "(Ljava/util/Map;)V", false));
            if (!shape(next(method.instructions.getFirst()), null).startsWith("damagecable j return a0 entityLivingToShockEnergyMap entrySet()")) return 0;
            method.instructions.insert(call);
            return 1;
        }
        int edits = 0;
        for (AbstractInsnNode each : method.instructions.toArray()) {
            if (!(each instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) each;
            final String search = "(Ljava/lang/Class;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;";
            if (!call.owner.equals(WORLD) || !call.name.equals("func_72872_a") || !call.desc.equals(search)) continue;
            // The list is only used by the loop, and what the loop finds only goes into the map. In the pack, something that runs before
            // gives the local variables of this method other numbers.
            if (!slots(shape(call, null)).startsWith(slots("func_72872_a() A18 a18 iterator() A19 a19 hasNext() j a19 next() to:EntityLivingBase A20 14 57:21"
                + " a13 conductors iterator() A23 a23 hasNext() j a23 next() to:IEnergyConductor A24 a24 to:TileEntity A25 a20 field_70121_D"
                + " a25 field_145851_c 4 100 135 a25 field_145848_d 4 100 135 a25 field_145849_e 4 100 135"
                + " a25 field_145851_c 5 96 135 a25 field_145848_d 5 96 135 a25 field_145849_e 5 96 135 func_72330_a() func_72326_a() j"
                + " a25 is:TileEntityCable j j 24:14 a24 getInsulationEnergyAbsorption() 103 57:26 24:26 24:21 151 j 24:26 57:21"
                + " a24 getInsulationEnergyAbsorption() a13 minInsulationEnergyAbsorption 151 j j j"
                + " a0 entityLivingToShockEnergyMap a20 containsKey() j a0 entityLivingToShockEnergyMap a20 a0 entityLivingToShockEnergyMap a20 get()"
                + " to:Double doubleValue() 24:21 99 valueOf() put() pop j a0 entityLivingToShockEnergyMap a20 24:21 valueOf() put() pop j"
                + " 24:14 a13 minInsulationBreakdownEnergy "))) return 0;
            redirect(call, "CableShocks", "near", "(L" + WORLD + ";" + search.substring(1));
            edits++;
        }
        return edits;
    }

    private static int machines(MethodNode method) {
        // The loop, which does nothing for a tile that is not IMOTickable.
        AbstractInsnNode size = method.instructions.getFirst();
        while (size != null && !(size instanceof MethodInsnNode && ((MethodInsnNode) size).name.equals("size"))) size = size.getNext();
        if (size == null) return 0;
        final String loop = "size() I2 3 I3 i3 i2 j a1 world field_147482_g i3 get() to:TileEntity A4 a4 is:IMOTickable j"
            + " a4 is:IMatterNetworkHandler j a0 matterNetworkTickHandler a4 to:IMatterNetworkHandler a1 phase a1 world updateHandler() j"
            + " a4 to:IMOTickable a1 phase a1 world onServerTick() j"
            + " A4 log pop ERROR a4 There was an Error while updating Matter Overdrive Tile Entities. 3 189 log() return i3+1 j"
            + " a0 matterNetworkTickHandler a1 phase a1 world onWorldTickPost() moWorld a1 onWorldTick() return";
        if (!shape(size, null).equals(loop)) return 0;
        final IincInsnNode step = (IincInsnNode) first(size, Opcodes.IINC);
        final JumpInsnNode over = (JumpInsnNode) first(first(size, Opcodes.INSTANCEOF), Opcodes.IFEQ);
        final AbstractInsnNode end = next(over.label);
        if (end.getOpcode() != Opcodes.GOTO || next(((JumpInsnNode) end).label) != step) return 0;

        final InsnList start = new InsnList(), next = new InsnList();
        start.add(new VarInsnNode(Opcodes.ALOAD, 1));
        start.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + "Tickables", "first", "(I" + WORLD_TICK + ")I", false));
        method.instructions.insert(next(next(size.getNext()).getNext()), start);
        next.add(new VarInsnNode(Opcodes.ILOAD, 3));
        next.add(new VarInsnNode(Opcodes.ALOAD, 1));
        next.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + "Tickables", "next", "(I" + WORLD_TICK + ")I", false));
        next.add(new VarInsnNode(Opcodes.ISTORE, 3));
        method.instructions.insertBefore(step, next);
        method.instructions.remove(step);
        return 2;
    }

    private static int containers(MethodNode method) {
        if (method.instructions.size() == 0 || !shape(next(method.instructions.getFirst()), null).equals("a0 j 3 return a0 getClass() getName() A1"
            + " a1 appeng. startsWith() j a1 thaumicenergistics. startsWith() j a1 com.glodblock. startsWith() j 4 return"
            + " a0 getClass() getItemMonitor 3 189 getMethod() pop 4 return A2 3 return")) return 0;
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        if (method.localVariables != null) method.localVariables.clear();
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + "NetworkContainers", "is", "(Ljava/lang/Object;)Z", false));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        return 1;
    }

    private static int nightVision(MethodNode method) {
        int edits = 0;
        for (AbstractInsnNode each : method.instructions.toArray()) {
            if (!(each instanceof MethodInsnNode)) continue;
            final MethodInsnNode call = (MethodInsnNode) each;
            if (!call.owner.equals(ANY_PLAYER) || !call.name.equals("func_70690_d")) continue;
            // The blindness that Industrial Craft 2 gives in bright light stays as it is.
            if (!shape(back(call, 9), call).equals("a2 new:PotionEffect dup field_76439_r field_76415_H 300 3 4 <init>() func_70690_d()")) continue;
            redirect(call, "NightVision", "renew", "(L" + ANY_PLAYER + ";Lnet/minecraft/potion/PotionEffect;)V");
            edits++;
        }
        return edits;
    }

    private static int jar(ClassNode node, MethodNode method) {
        final String mark = "a0 field_145850_b a0 field_145851_c a0 field_145848_d a0 field_145849_e func_147471_g()";
        final AbstractInsnNode start = next(method.instructions.getFirst());
        final JumpInsnNode client = (JumpInsnNode) first(start, Opcodes.IFNE);
        if (client == null) return 0;
        if (!shape(start, null).equals("a0 a0 networkName getAspect() copy() aspectList a0 field_145850_b field_72995_K j"
            + " a0 accessTicks j a0 dup accessTicks 4 100 accessTicks " + mark
            + " a0 aspect a0 aspectList getAspects() 3 50 j a0 80 accessTicks a0 a0 aspectList getAspects() 3 50 aspect " + mark
            + " a0 amount a0 aspectList a0 aspect getAmount() j a0 80 accessTicks a0 a0 aspectList a0 aspect getAmount() amount " + mark
            + " " + mark + " a0 func_145845_h() return")) return 0;
        MethodInsnNode last = null;
        for (AbstractInsnNode each = client; each != client.label; each = each.getNext()) {
            if (each instanceof MethodInsnNode && ((MethodInsnNode) each).name.equals("func_147471_g")) last = (MethodInsnNode) each;
        }
        final InsnList call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        keep(call, node, "JarNews", "(L" + WORLD + ";IIIL" + JAR + ";L" + HERE + "JarNews;)L" + HERE + "JarNews;");
        method.instructions.insertBefore(last, call);
        method.instructions.remove(last);
        return 1;
    }

    private static int horizons(MethodNode method) {
        // Each of them begins with "if this is a world of the server".
        final AbstractInsnNode start = next(method.instructions.getFirst());
        final AbstractInsnNode server = first(start, Opcodes.INSTANCEOF);
        if (server == null || !shape(start, next(server.getNext())).equals("a1 world is:WorldServer j")) return 0;
        final boolean load = method.name.equals("serverChunkLoadEvent");
        final String all = shape(start, null);
        if (load ? !all.equals("a1 world is:WorldServer j return a1 getChunk() A2 a1 GetEventLevel() getLevelWrapper() A3"
            + " new:ChunkWrapper dup a2 a3 <init>() A4 a2 field_76646_k j a2 field_150814_l j return INSTANCE a4 a3 serverChunkLoadEvent() return")
            : method.name.equals("serverChunkSaveEvent") ? !all.equals("a1 world is:WorldServer j return a1 world to:WorldServer a1 getChunk() onChunkSave() return")
            : !all.contains("isChunkAtBlockPosAlreadyUpdating() j return INSTANCE a2 i3 i4 a5 ")) return 0;
        final InsnList call = new InsnList();
        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
        call.add(new FieldInsnNode(Opcodes.GETFIELD, HORIZONS, "isDedicated", "Z"));
        if (load) call.add(new VarInsnNode(Opcodes.ALOAD, 1));
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HERE + "QuietHorizons", load ? "loaded" : "wanted",
            load ? "(ZZLnet/minecraftforge/event/world/ChunkEvent$Load;)Z" : "(ZZ)Z", false));
        method.instructions.insert(server, call);
        return 1;
    }

    private static void redirect(MethodInsnNode call, String helper, String method, String desc) {
        call.setOpcode(Opcodes.INVOKESTATIC);
        call.owner = HERE + helper;
        call.name = method;
        call.desc = desc;
        call.itf = false;
    }

    /** This instruction, or the first one after it that is not a label, a line or a frame. */
    private static AbstractInsnNode next(AbstractInsnNode from) {
        while (from != null && from.getOpcode() < 0) from = from.getNext();
        return from;
    }

    /** The instruction that is so many before this one. */
    private static AbstractInsnNode back(AbstractInsnNode from, int steps) {
        while (from != null && steps > 0) {
            from = from.getPrevious();
            if (from != null && from.getOpcode() >= 0) steps--;
        }
        return from;
    }

    private static AbstractInsnNode first(AbstractInsnNode from, int opcode) {
        while (from != null && from.getOpcode() != opcode) from = from.getNext();
        return from;
    }

    /** The instructions up to and with the last one (null: all) in short words: "a0 player" is this.player, "A2" a store, "j" a jump. */
    static String shape(AbstractInsnNode from, AbstractInsnNode last) {
        final StringBuilder all = new StringBuilder();
        for (AbstractInsnNode each = from; each != null; each = each.getNext()) {
            final int opcode = each.getOpcode();
            if (opcode >= 0) all.append(all.length() == 0 ? "" : " ").append(word(each, opcode));
            if (each == last) break;
        }
        return all.toString();
    }

    private static final Pattern SLOT = Pattern.compile("(?<=^| )([aAiI]|\\d\\d:)(\\d+)(?= |\\+|$)");

    /** A shape whose local variables, but "this", are numbered as they come: the same for two methods that differ in the numbers alone. */
    static String slots(String shape) {
        final Map<String, Integer> numbers = new HashMap<String, Integer>();
        numbers.put("0", 0);
        final Matcher slot = SLOT.matcher(shape);
        final StringBuffer all = new StringBuffer();
        while (slot.find()) {
            Integer number = numbers.get(slot.group(2));
            if (number == null) numbers.put(slot.group(2), number = numbers.size());
            slot.appendReplacement(all, slot.group(1) + number);
        }
        return slot.appendTail(all).toString();
    }

    private static String word(AbstractInsnNode each, int opcode) {
        if (each instanceof VarInsnNode) {
            final int slot = ((VarInsnNode) each).var;
            switch (opcode) {
                case Opcodes.ALOAD:
                    return "a" + slot;
                case Opcodes.ASTORE:
                    return "A" + slot;
                case Opcodes.ILOAD:
                    return "i" + slot;
                case Opcodes.ISTORE:
                    return "I" + slot;
                default:
                    return opcode + ":" + slot;
            }
        }
        if (each instanceof FieldInsnNode) return ((FieldInsnNode) each).name;
        if (each instanceof MethodInsnNode) return ((MethodInsnNode) each).name + "()";
        if (each instanceof JumpInsnNode) return "j";
        if (each instanceof IntInsnNode) return String.valueOf(((IntInsnNode) each).operand);
        if (each instanceof IincInsnNode) return "i" + ((IincInsnNode) each).var + "+" + ((IincInsnNode) each).incr;
        if (each instanceof LdcInsnNode) {
            final Object value = ((LdcInsnNode) each).cst;
            return value instanceof Type ? simple(((Type) value).getInternalName()) : String.valueOf(value);
        }
        if (each instanceof TypeInsnNode) {
            final String type = simple(((TypeInsnNode) each).desc);
            return opcode == Opcodes.NEW ? "new:" + type : opcode == Opcodes.INSTANCEOF ? "is:" + type : opcode == Opcodes.CHECKCAST ? "to:" + type : "189";
        }
        return opcode == Opcodes.DUP ? "dup" : opcode == Opcodes.POP ? "pop" : opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN ? "return" : String.valueOf(opcode);
    }

    private static String simple(String type) {
        return type.substring(type.lastIndexOf('/') + 1);
    }
}
