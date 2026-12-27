package com.akashic.thepatcher.module.meshing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.CRC32;

import com.akashic.thepatcher.util.BundleLog;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Block renderers of mods that may draw on the worker threads of Angelica.
 *
 * Angelica builds a chunk section on a worker thread, but leaves every block whose renderer does not carry its
 * annotation ThreadSafeISBRH to the game's own thread. The renderers of the TABLE were read together with the block
 * methods they call: they keep no state that two threads could share, or the method that keeps it is locked here.
 *
 * Each row holds a checksum of the fields and methods the class had when it was read. A class is left as it is when
 * it has another shape, writes fields of its own without a lock, or already carries the annotation.
 *
 * Kill-switches: -Dakashic.safeRenderers.disable=true for all, or -Dakashic.safeRenderers.skip=thaumcraft,... for some
 * (mod names of the table or simple class names).
 */
public final class SafeRendererTransformer implements IClassTransformer {

    public static final String DISABLE = "akashic.safeRenderers.disable";
    public static final String SKIP = "akashic.safeRenderers.skip";

    static final String SAFE = "Lcom/gtnewhorizons/angelica/api/ThreadSafeISBRH;";

    /** The line of the log is written when no renderer came for this long. */
    private static final long QUIET = 60000L;

    /** One instance for all threads. */
    private static final String SHARED = "shared";
    /** Angelica makes one instance for each thread, so the class and its empty constructor must be public. */
    private static final String PER_THREAD = "perThread";
    /** Not a renderer: only a method of it is locked. */
    private static final String HELPER = "helper";

    private static final String DRAW = "renderWorldBlock(Lnet/minecraft/world/IBlockAccess;III"
        + "Lnet/minecraft/block/Block;ILnet/minecraft/client/renderer/RenderBlocks;)Z";
    private static final String RANDOM_ICON = "getRIcon(Lcom/cricketcraft/chisel/api/rendering/TextureType;"
        + "Lteam/chisel/ctmlib/TextureSubmap;IIII)Lnet/minecraft/util/IIcon;";
    private static final String FAKE_ICON = "getIcon(Lnet/minecraft/world/IBlockAccess;IIII)Lnet/minecraft/util/IIcon;";

    /**
     * Mod, package, how it is shared, method to lock ("" for none), then classes with their checksum.
     * A method is only locked when it draws no other block, so that two locks are never held in different orders.
     */
    private static final String[][] TABLE = {
        {"forge", "net.minecraftforge.fluids", SHARED, "",
            "RenderBlockFluid:7e62e441"},
        {"chisel", "team.chisel.client.render", SHARED, "",
            "RendererCTM:44d3292e"},
        {"chisel", "com.cricketcraft.chisel.api.rendering", HELPER, RANDOM_ICON,
            "TextureType:11ecdf93"},
        {"chisel", "team.chisel.client.render", HELPER, FAKE_ICON,
            "SubmapManagerFakeController:928f6757"},
        {"thaumcraft", "thaumcraft.client.renderers.block", SHARED, "",
            "BlockCustomOreRenderer:a8d35898", "BlockMetalDeviceRenderer:a8d35898",
            "BlockStoneDeviceRenderer:a8d35898", "BlockEldritchRenderer:a8d35898", "BlockGasRenderer:75263d61",
            "BlockJarRenderer:a8d35898", "BlockArcaneFurnaceRenderer:a8d35898", "BlockLootCrateRenderer:a8d35898",
            "BlockLootUrnRenderer:a8d35898", "BlockEssentiaReservoirRenderer:a8d35898",
            "BlockTaintFibreRenderer:a8d35898", "BlockCandleRenderer:a8d35898", "BlockCrystalRenderer:a8d35898",
            "BlockTableRenderer:fc0b901a", "BlockChestHungryRenderer:a8d35898"},
        {"thaumcraft", "thaumcraft.client.renderers.block", SHARED, DRAW,
            "BlockWoodenDeviceRenderer:a8d35898"},
        {"twilightforest", "twilightforest.client.renderer.blocks", SHARED, "",
            "RenderBlockTFCastleMagic:baa4255a", "RenderBlockTFFieryMetal:72cec5b8",
            "RenderBlockTFFireflyJar:7109c980", "RenderBlockTFHugeLilyPad:b1ecc3f5",
            "RenderBlockTFKnightMetal:b6a7f863", "RenderBlockTFMagicLeaves:93900f51",
            "RenderBlockTFNagastone:32a56d7d", "RenderBlockTFPedestal:0513a869", "RenderBlockTFPlants:37013842",
            "RenderBlockTFThorns:66d78399", "RenderBlockTFCake:b080a719", "RenderBlockTFChest:b080a719",
            "RenderBlockTFCritters:b080a719", "RenderBlockTFGiantBlocks:e801dc5d"},
        {"botania", "vazkii.botania.client.render.block", SHARED, "",
            "RenderSpecialFlower:9cfa8808", "RenderDoubleFlower:e801dc5d", "RenderAltar:e801dc5d",
            "RenderAvatar:e801dc5d", "RenderBellows:e801dc5d", "RenderBrewery:e801dc5d", "RenderCocoon:e801dc5d",
            "RenderCorporeaCrystalCube:e801dc5d", "RenderCorporeaIndex:e801dc5d", "RenderFloatingFlower:e801dc5d",
            "RenderHourglass:e801dc5d", "RenderIncensePlate:e801dc5d", "RenderPool:e801dc5d", "RenderPump:e801dc5d",
            "RenderPylon:e801dc5d", "RenderSpawnerClaw:e801dc5d", "RenderSpreader:e801dc5d",
            "RenderTeruTeruBozu:e801dc5d", "RenderTinyPotato:e801dc5d"},
        {"gardenstuff", "com.jaquadro.minecraft.gardencore.client.renderer", SHARED, "",
            "SmallFireRenderer:da0176e0"},
        {"gardenstuff", "com.jaquadro.minecraft.gardentrees.client.renderer", SHARED, "",
            "FlowerLeafRenderer:46bf4598", "IvyRenderer:dbe9d1f3", "ThinLogFenceRenderer:2b992233"},
        {"netherlicious", "DelirusCrux.Netherlicious.Client.Render.Block", SHARED, "",
            "CrystalRenderer:9fa0fcf8", "FlatFlowerRenderer:e798c21d", "FlowerBushRender:12d280a1",
            "GroundCoverRenderer:7b76d692", "VentRenderer:029176da", "BlockNetherBeaconRenderer:e801dc5d",
            "ShroomFruitRenderer:d2c328d5"},
        {"netherlicious", "DelirusCrux.Netherlicious.Client.Render.Block.Chest", SHARED, "",
            "BarrelRenderer:e801dc5d"},
        {"netherlicious", "DelirusCrux.Netherlicious.Client.Render.Lantern", SHARED, "",
            "LanternModel:2734df43"},
        {"netherlicious", "DelirusCrux.Netherlicious.Client.Render.Block", PER_THREAD, "",
            "ShroomStalkRenderer:755605d1"},
        {"aether", "com.gildedgames.the_aether.client.renders.block", SHARED, "",
            "AetherFlowerRenderer:e801dc5d", "BerryBushRenderer:e801dc5d", "TreasureChestBlockRenderer:e801dc5d"},
        {"chromaticraft", "Reika.ChromatiCraft.Render.ISBRH", SHARED, "",
            "CliffStoneRenderer:ed1c8cb8", "DecoFlowerRenderer:1dffc058", "RuneRenderer:ed1c8cb8",
            "CrystalGlassRenderer:ed1c8cb8", "CrystalFenceRenderer:ed1c8cb8", "EverFluidRenderer:a6aca272",
            "CaveIndicatorRenderer:ed1c8cb8", "VoidRiftRenderer:1dffc058"},
        {"mekanism", "mekanism.client.render.block", SHARED, DRAW,
            "CTMRenderingHandler:ff5bf02c"},
        {"mekanism", "mekanism.client.render.block", SHARED, "",
            "PlasticRenderingHandler:e801dc5d"},
        {"minefactoryreloaded", "powercrystals.minefactoryreloaded.render.block", SHARED, "",
            "BlockTankRenderer:659ed81e", "DetCordRenderer:4416c970", "FactoryGlassPaneRenderer:4137f7ca",
            "FactoryGlassRenderer:e801dc5d"},
        {"minefactoryreloaded", "powercrystals.minefactoryreloaded.render.tileentity", SHARED, "",
            "RedNetHistorianRenderer:ffed89be", "RedNetLogicRenderer:d6420044"},
        {"witchery", "com.emoniph.witchery.brewing", SHARED, "",
            "RenderBrewGas:e801dc5d", "RenderBrewLiquid:3f6f5ce9"},
        {"witchery", "com.emoniph.witchery.client.renderer", SHARED, "",
            "RenderPitGrass:e801dc5d"},
        {"akashicfamily", "br.com.redeakashic.allthemodiumlegacy", SHARED, "",
            "FamilyRenderer:241f86d8", "LegacyPlantRenderer:d058cbef"},
        {"chromaticexpansion", "br.com.redeakashic.chromaabilities.client", SHARED, "",
            "LumenConduitRenderer:03554b70"},
        {"atum", "com.teammetallurgy.atum.client.render.tileentity", SHARED, "",
            "RenderPapyrus:46490e33", "RenderDate:3af8d049"},
        {"galacticraft", "micdoodle8.mods.galacticraft.core.client.render.block", SHARED, "",
            "BlockRendererBreathableAir:fa63fba0", "BlockRendererMachine:f64e6867", "BlockRendererMeteor:98a40872",
            "BlockRendererNasaWorkbench:da3ab00c", "BlockRendererUnlitTorch:1ecac79a",
            "BlockRendererParachest:ceb09a8d", "BlockRendererTreasureChest:d47a9830"},
        {"galacticraft", "micdoodle8.mods.galacticraft.planets.mars.client.render.block", SHARED, "",
            "BlockRendererCavernousVines:8513b738", "BlockRendererEgg:98a40872", "BlockRendererMachine:4e8fca30",
            "BlockRendererTier2TreasureChest:a0f6595e"},
        {"galacticraft", "micdoodle8.mods.galacticraft.planets.asteroids.client.render.block", SHARED, "",
            "BlockRendererTier3TreasureChest:6628d249"},
        {"extraplanets", "com.mjr.extraplanets.client.render.block", SHARED, "",
            "BlockRendererMachine:f64e6867", "BlockRendererTier4TreasureChest:ecda1a35",
            "BlockRendererTier5TreasureChest:16399313", "BlockRendererTier6TreasureChest:c26c0e38",
            "BlockRendererTier7TreasureChest:388f871e", "BlockRendererTier8TreasureChest:0b6e621b",
            "BlockRendererTier9TreasureChest:f18deb3d", "BlockRendererTier10TreasureChest:302e7982"},
        {"amunra", "de.katzenpapst.amunra.client.renderer", SHARED, "",
            "BlockRendererMultiOre:bcf205f8", "BlockRendererARChest:2df3ea0f", "BlockRendererDummy:e801dc5d",
            "BlockRendererMothershipBooster:85531798"},
        {"draconicevolution", "com.brandon3055.draconicevolution.client.render.block", SHARED, "",
            "RenderPortal:a80acb63", "RenderTeleporterStand:e801dc5d"},
        {"advancedbotany", "ab.client.render.block", SHARED, "",
            "RenderBlockABSpreader:e801dc5d", "RenderBlockEngineerHopper:e801dc5d", "RenderBlockManaCharger:e801dc5d",
            "RenderBlockManaContainer:e801dc5d", "RenderBlockManaCrystalCube:e801dc5d",
            "RenderBlockNidavellirForge:e801dc5d"},
        {"arsmagica", "am2.blocks.renderers", SHARED, "",
            "TechneBlockRenderHandler:30490f2e"},
        {"avaritia", "fox.spiteful.avaritia.compat.botania", SHARED, "",
            "RenderInfinitato:dfb2dcae"},
        {"thaumichorizons", "com.kentington.thaumichorizons.client.renderer.block", SHARED, "",
            "BlockBloodInfuserRender:a8d35898", "BlockEssentiaDynamoRender:a8d35898",
            "BlockInspiratronRender:a8d35898", "BlockNodeMonitorRender:a8d35898", "BlockRecombinatorRender:a8d35898",
            "BlockSlotRender:a8d35898", "BlockSoulBeaconRender:a8d35898", "BlockSoulSieveRender:a8d35898",
            "BlockSoulforgeRender:a8d35898", "BlockSpikeRenderer:a8d35898", "BlockSyntheticNodeRender:a8d35898",
            "BlockTransductionAmplifierRender:a8d35898", "BlockVatInteriorRender:a8d35898",
            "BlockVatMatrixRender:a8d35898", "BlockVisDynamoRender:a8d35898", "BlockVortexStabilizerRender:a8d35898"},
        {"thaumicexploration", "flaxbeard.thaumicexploration.client.render", SHARED, "",
            "BlockFloatyCandleRenderer:354f6842", "BlockSoulBrazierRenderer:a8d35898",
            "BlockTrashJarRenderer:a8d35898"},
        {"thaumictinkerer", "thaumic.tinkerer.client.render.block", SHARED, "",
            "RenderMagnet:e801dc5d", "RenderRepairer:e801dc5d"},
        {"thaumicinsurgence", "thaumicinsurgence.renderers.blockrenderers", SHARED, "",
            "BlockMatrixAlphaRenderer:a8d35898", "BlockPillarAlphaRenderer:a8d35898"},
        {"cookingforblockheads", "net.blay09.mods.cookingforblockheads.client.render.block", SHARED, "",
            "CabinetBlockRenderer:f73bebad", "CabinetCornerBlockRenderer:28b5005c",
            "CookingTableBlockRenderer:be1d2f55", "CounterBlockRenderer:09d5b9df",
            "CounterCornerBlockRenderer:b7095e18", "FridgeBlockRenderer:487dc8aa", "OvenBlockRenderer:be619901",
            "SinkBlockRenderer:aa8cbde1", "ToasterBlockRenderer:cdc3afe2", "ToolRackBlockRenderer:76ea9836"},
        {"waystones", "net.blay09.mods.waystones.client.render", SHARED, "",
            "WaystoneBlockRenderer:143e1fdf"},
        {"modularpowersuits", "net.machinemuse.powersuits.client.render.block", SHARED, "",
            "TinkerTableRenderer:43d10188"},
        {"customnpc", "noppes.npcs.client.renderer.blocks", SHARED, "",
            "BlockBannerRenderer:32dae3bc", "BlockBarrelRenderer:dba1e88b", "BlockBeamRenderer:095a391f",
            "BlockBigSignRenderer:afa33b84", "BlockBookRenderer:66da0236", "BlockCampfireRenderer:2d339f7a",
            "BlockCandleRenderer:09fc6d80", "BlockCarpentryBenchRenderer:277dfe82", "BlockChairRenderer:3f8a41f2",
            "BlockCouchWoodRenderer:ac87b998", "BlockCouchWoolRenderer:ff956ebf", "BlockCrateRenderer:a5d4a048",
            "BlockLanternRenderer:3eb332b3", "BlockMailboxRenderer:56311f39", "BlockPedestalRenderer:e0af110d",
            "BlockShelfRenderer:aaa6c20b", "BlockShortLampRenderer:ac063ab5", "BlockSignRenderer:79c8be31",
            "BlockStoolRenderer:98f72bf7", "BlockTableRenderer:93971a04", "BlockTallLampRenderer:5f18e664",
            "BlockTombstoneRenderer:e4f5f630", "BlockWallBannerRenderer:5592cb10", "BlockWeaponRackRenderer:ec46e39d"},
    };

    private static final Map<String, Entry> ENTRIES = read(TABLE);

    private static int annotated;
    private static final TreeSet<String> MODS = new TreeSet<String>();
    private static final TreeSet<String> LEFT = new TreeSet<String>();
    private static boolean waiting;

    static final class Entry {
        final String mod;
        final String simple;
        final String mode;
        final String locked;
        final String shape;

        Entry(String mod, String simple, String mode, String locked, String shape) {
            this.mod = mod;
            this.simple = simple;
            this.mode = mode;
            this.locked = locked;
            this.shape = shape;
        }
    }

    private final Map<String, Entry> entries;

    public SafeRendererTransformer() {
        this(ENTRIES);
    }

    SafeRendererTransformer(Map<String, Entry> entries) {
        this.entries = entries;
    }

    public static void register(List<String> transformers) {
        if (Boolean.getBoolean(DISABLE)) {
            BundleLog.info("Safe renderers: off by -D" + DISABLE + "=true.");
            return;
        }
        transformers.add(SafeRendererTransformer.class.getName());
    }

    static Map<String, Entry> read(String[][] table) {
        Map<String, Entry> entries = new HashMap<String, Entry>();
        for (String[] row : table) {
            for (int i = 4; i < row.length; i++) {
                int colon = row[i].indexOf(':');
                String simple = row[i].substring(0, colon);
                String shape = row[i].substring(colon + 1);
                entries.put(row[1] + '.' + simple, new Entry(row[0], simple, row[2], row[3], shape));
            }
        }
        return Collections.unmodifiableMap(entries);
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) {
            return bytes;
        }
        Entry entry = entries.get(transformedName);
        if (entry == null || Boolean.getBoolean(DISABLE) || skipped(entry)) {
            return bytes;
        }
        try {
            ClassReader reader = new ClassReader(bytes);
            Shape shape = new Shape();
            reader.accept(shape, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (shape.safe) {
                return bytes;
            }
            if (!shape.checksum().equals(entry.shape) || !shape.suits(entry)) {
                left(entry.simple);
                return bytes;
            }
            ClassWriter writer = new ClassWriter(reader, 0);
            Marker marker = new Marker(writer, entry);
            reader.accept(marker, 0);
            if (!entry.locked.isEmpty() && marker.locks != 1) {
                left(entry.simple);
                return bytes;
            }
            byte[] changed = writer.toByteArray();
            if (!HELPER.equals(entry.mode)) {
                done(entry.mod);
            }
            return changed;
        } catch (RuntimeException error) {
            BundleLog.error("Safe renderers: rejected " + transformedName + "; original bytecode retained.", error);
            return bytes;
        }
    }

    private static boolean skipped(Entry entry) {
        String skip = "," + System.getProperty(SKIP, "").replace(" ", "").toLowerCase(Locale.ROOT) + ",";
        return skip.contains("," + entry.mod + ",")
            || skip.contains("," + entry.simple.toLowerCase(Locale.ROOT) + ",");
    }

    private static synchronized void done(String mod) {
        annotated++;
        MODS.add(mod);
        tellLater();
    }

    private static synchronized void left(String simple) {
        LEFT.add(simple);
        tellLater();
    }

    /**
     * One line for all renderers. They load one by one during the start-up, and no class that loads after them can be
     * used as a sign: the class vault (module/startupspeed) hands out unchanged classes without the transformers.
     */
    private static void tellLater() {
        if (waiting) {
            return;
        }
        waiting = true;
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    int before;
                    do {
                        before = seen();
                        Thread.sleep(QUIET);
                    } while (seen() != before);
                    tell();
                } catch (InterruptedException stopped) {
                    // The game ends.
                }
            }
        }, "Akashic-SafeRenderers");
        thread.setDaemon(true);
        thread.start();
    }

    private static synchronized int seen() {
        return annotated + LEFT.size();
    }

    private static synchronized void tell() {
        waiting = false;
        BundleLog.info("Safe renderers: " + annotated + " block renderers of " + MODS.size()
            + " mods may draw on the worker threads"
            + (LEFT.isEmpty() ? "." : "; other shape, left as they are: " + LEFT + "."));
    }

    /** The checksum of the fields and methods of a class, as in the TABLE. */
    static String shapeOf(byte[] bytes) {
        Shape shape = new Shape();
        new ClassReader(bytes).accept(shape, ClassReader.SKIP_CODE);
        return shape.checksum();
    }

    private static final class Shape extends ClassVisitor {
        private final List<String> members = new ArrayList<String>();
        private String self;
        private boolean isPublic;
        private boolean canBeMade;
        private boolean writes;
        boolean safe;

        Shape() {
            super(Opcodes.ASM5);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String parent, String[] interfaces) {
            self = name;
            isPublic = (access & Opcodes.ACC_PUBLIC) != 0;
            members.add("extends " + parent);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String type, boolean visible) {
            safe |= SAFE.equals(type);
            return null;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String type, String signature, Object value) {
            add("field", access, name, type);
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String type, String signature, String[] thrown) {
            add("method", access, name, type);
            canBeMade |= isPublic && (access & Opcodes.ACC_PUBLIC) != 0 && "<init>".equals(name) && "()V".equals(type);
            return name.charAt(0) == '<' ? null : new MethodVisitor(Opcodes.ASM5) {
                @Override
                public void visitFieldInsn(int code, String owner, String field, String fieldType) {
                    writes |= (code == Opcodes.PUTFIELD || code == Opcodes.PUTSTATIC) && owner.equals(self);
                }
            };
        }

        /** State of its own is fine for a class made once for each thread, or behind a lock. */
        boolean suits(Entry entry) {
            return PER_THREAD.equals(entry.mode) ? canBeMade : !writes || !entry.locked.isEmpty();
        }

        /** Names with a dollar sign are made by the compiler or by mixins, which may run before or after this. */
        private void add(String kind, int access, String name, String type) {
            if (name.indexOf('$') < 0) {
                members.add(kind + ((access & Opcodes.ACC_STATIC) != 0 ? " static " : " ") + name + ' ' + type);
            }
        }

        String checksum() {
            Collections.sort(members);
            CRC32 sum = new CRC32();
            for (String member : members) {
                for (int i = 0; i < member.length(); i++) {
                    sum.update(member.charAt(i) >> 8);
                    sum.update(member.charAt(i));
                }
                sum.update('\n');
            }
            return String.format("%08x", sum.getValue());
        }
    }

    private static final class Marker extends ClassVisitor {
        private final Entry entry;
        private boolean marked;
        int locks;

        Marker(ClassVisitor next, Entry entry) {
            super(Opcodes.ASM5, next);
            this.entry = entry;
            this.marked = HELPER.equals(entry.mode);
        }

        private void mark() {
            if (!marked) {
                marked = true;
                AnnotationVisitor annotation = super.visitAnnotation(SAFE, true);
                annotation.visit("perThread", PER_THREAD.equals(entry.mode));
                annotation.visitEnd();
            }
        }

        @Override
        public void visitInnerClass(String name, String outer, String inner, int access) {
            mark();
            super.visitInnerClass(name, outer, inner, access);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String type, String signature, Object value) {
            mark();
            return super.visitField(access, name, type, signature, value);
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String type, String signature, String[] thrown) {
            mark();
            if ((name + type).equals(entry.locked)) {
                access |= Opcodes.ACC_SYNCHRONIZED;
                locks++;
            }
            return super.visitMethod(access, name, type, signature, thrown);
        }

        @Override
        public void visitEnd() {
            mark();
            super.visitEnd();
        }
    }
}
