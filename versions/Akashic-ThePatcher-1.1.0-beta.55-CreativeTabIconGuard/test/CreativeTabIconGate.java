import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import java.lang.reflect.Method;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.jar.JarFile;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

public final class CreativeTabIconGate {
    private static final String CLASS = "net.minecraft.client.gui.inventory.GuiContainerCreative";
    private static final String CONFIG = "mixins.akashiccreativetabicon.json";
    private static final String RENDERER = "net/minecraft/client/renderer/entity/RenderItem";

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            String configs = jar.getManifest().getMainAttributes().getValue("MixinConfigs");
            check(configs != null && configs.endsWith("," + CONFIG), "manifest registration");
            check("1.1.0-beta.55".equals(jar.getManifest().getMainAttributes().getValue("Implementation-Version")),
                    "manifest version");
        }

        Launch.classLoader = new LaunchClassLoader(((URLClassLoader) ClassLoader.getSystemClassLoader()).getURLs());
        Launch.blackboard = new HashMap<>();
        // Initialise the real UniMixins transformer, isolating this config from other Patcher modules.
        Method start = MixinBootstrap.class.getDeclaredMethod("start");
        start.setAccessible(true);
        start.invoke(null);
        MixinExtrasBootstrap.init();
        MixinEnvironment.Side side = MixinEnvironment.Side.valueOf(args[1]);
        MixinEnvironment environment = MixinEnvironment.getDefaultEnvironment().setSide(side);
        Method gotoPhase = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        gotoPhase.setAccessible(true);
        gotoPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        Mixins.addConfiguration(CONFIG);
        MixinBootstrap.addProxy();
        IMixinTransformer transformer = (IMixinTransformer) environment.getActiveTransformer();

        byte[] target = Launch.classLoader.getClassBytes(CLASS);
        ClassNode node = new ClassNode();
        new ClassReader(transformer.transformClass(environment, CLASS, target)).accept(node, 0);
        MethodNode tab = node.methods.stream().filter(method -> method.name.equals("func_147051_a"))
                .findFirst().orElseThrow(AssertionError::new);
        List<String> guarded = new ArrayList<>();
        for (AbstractInsnNode instruction : tab.instructions) {
            if (!(instruction instanceof MethodInsnNode)
                    || !((MethodInsnNode) instruction).name.endsWith("$akashic$hasCreativeTabIcon")) {
                continue;
            }
            check(instruction.getNext() instanceof JumpInsnNode && instruction.getNext().getOpcode() == Opcodes.IFEQ,
                    "invalid stack must jump over the renderer");
            JumpInsnNode skip = (JumpInsnNode) instruction.getNext();
            AbstractInsnNode end = previousOpcode(skip.label);
            check(end.getOpcode() == Opcodes.GOTO && ((JumpInsnNode) end).label == skip.label,
                    "the paths must rejoin immediately after the renderer call");
            MethodInsnNode call = (MethodInsnNode) previousOpcode(end);
            check(call.owner.equals(RENDERER), "guard must wrap a RenderItem call");
            guarded.add(call.name);
        }
        if (side == MixinEnvironment.Side.CLIENT) {
            boolean mcp = args.length == 3 && args[2].equals("MCP");
            String icon = mcp ? "renderItemAndEffectIntoGUI" : "func_82406_b";
            String overlay = mcp ? "renderItemOverlayIntoGUI" : "func_77021_b";
            check(guarded.size() == 2 && guarded.get(0).equals(icon) && guarded.get(1).equals(overlay),
                    "both tab-icon render calls must be guarded: " + guarded);
        } else {
            check(guarded.isEmpty(), "dedicated server must not apply the mixin");
        }
        System.out.println("CREATIVE_TAB_ICON_GATE PASS " + side);
    }

    private static AbstractInsnNode previousOpcode(AbstractInsnNode instruction) {
        do {
            instruction = instruction.getPrevious();
        } while (instruction.getOpcode() < 0);
        return instruction;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
