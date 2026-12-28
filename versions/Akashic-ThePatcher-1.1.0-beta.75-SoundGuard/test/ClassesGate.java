import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.akashic.forbiddenbackhand.util.PatchLog;
import com.akashic.thepatcher.module.soundguard.SoundGuardTransformer;

import com.Zoko061602.SuperTic.TooltipEventHandler;

/** Writes the changed codec to the given directory, and tests the rest: the shapes, the switches, the tooltips and the log of Backhand. */
public final class ClassesGate {

    static final String CODEC = "paulscode.sound.codecs.CodecJOrbis";
    static final String TOOLTIPS = "com.Zoko061602.SuperTic.TooltipEventHandler";

    public static void main(String[] args) throws Exception {
        final SoundGuardTransformer transformer = new SoundGuardTransformer();
        final byte[] codec = read(CODEC);
        final byte[] changed = transformer.transform(CODEC, CODEC, codec);
        check(changed != codec, "codec changed");
        final File out = new File(args[0], CODEC.replace('.', '/') + ".class");
        out.getParentFile().mkdirs();
        Files.write(out.toPath(), changed);

        // Changed once already, of another name, or skipped: as it was.
        check(transformer.transform(CODEC, CODEC, changed) == changed, "another shape");
        check(transformer.transform(TOOLTIPS, TOOLTIPS, codec) == codec, "not the tooltips");
        check(transformer.transform("a.B", "a.B", codec) == codec && transformer.transform(CODEC, CODEC, null) == null, "other classes");
        System.setProperty(SoundGuardTransformer.SKIP, "x,CodecJOrbis");
        check(transformer.transform(CODEC, CODEC, codec) == codec, "skip");
        System.clearProperty(SoundGuardTransformer.SKIP);
        final List<String> names = new ArrayList<>();
        SoundGuardTransformer.register(names);
        System.setProperty(SoundGuardTransformer.DISABLE, "true");
        SoundGuardTransformer.register(names);
        check(names.equals(Arrays.asList(SoundGuardTransformer.class.getName())), "register");

        TooltipEventHandler.EFFECTS.put(1, 0);
        TooltipEventHandler.EFFECTS.put(2, 7);
        final byte[] tooltips = read(TOOLTIPS);
        final byte[] calm = transformer.transform(TOOLTIPS, TOOLTIPS, tooltips);
        final Class<?> type = new ClassLoader(ClassesGate.class.getClassLoader()) {
            Class<?> define() {
                return defineClass(TOOLTIPS, calm, 0, calm.length);
            }

            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                return super.loadClass(name, resolve);
            }
        }.define();
        ((java.util.Map<Object, Object>) type.getField("EFFECTS").get(null)).putAll(TooltipEventHandler.EFFECTS);
        final Object handler = type.newInstance();
        final Method part = type.getMethod("addPartTooltips", int.class);
        final Method tool = type.getMethod("addPotionTooltips", int.class, int.class, int.class, int.class);
        final TooltipEventHandler original = new TooltipEventHandler();
        for (int m = 1; m <= 2; m++) check(part.invoke(handler, m).equals(original.addPartTooltips(m)), "part " + m);
        check(tool.invoke(handler, 1, 2, 1, 2).equals(original.addPotionTooltips(1, 2, 1, 2)), "tool");
        boolean thrown = false;
        try {
            original.addPartTooltips(3);
        } catch (NullPointerException error) {
            thrown = true;
        }
        check(thrown && part.invoke(handler, 3).equals(0), "unknown material of a part");
        check(tool.invoke(handler, 3, 2, 3, 3).equals(Arrays.asList(14)), "unknown material of a tool");
        check(type.getMethod("addGregTooltips", int.class).invoke(handler, 3) == null, "other questions are left alone");

        final PrintStream console = System.out;
        final ByteArrayOutputStream text = new ByteArrayOutputStream();
        System.setOut(new PrintStream(text, true));
        for (int i = 0; i < 5; i++) PatchLog.info("remote channel register: type=MODDED, proof=0/2, generation=" + i);
        PatchLog.info("remote channel register: type=MODDED, proof=1/2, generation=5");
        PatchLog.info("another line");
        PatchLog.info("another line");
        System.setOut(console);
        check(text.toString().split("\\R").length == 4 && text.toString().contains("generation=0") && !text.toString().contains("generation=4"),
            "log of Backhand: " + text);
        System.out.println("CLASSES_GATE PASS");
    }

    static byte[] read(String name) throws Exception {
        try (InputStream in = ClassesGate.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
