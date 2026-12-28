import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.akashic.thepatcher.module.framecost.DrawStates;
import com.akashic.thepatcher.module.framecost.PipeContents;

import codechicken.lib.vec.Vector3;
import mekanism.client.render.RenderPartTransmitter;
import mekanism.common.multipart.PartUniversalCable;

/** A game without Angelica, which is not in the class path here. With "old", the JAR of beta.73 has to fail. */
public final class NoAngelicaGate {

    private static final String PACKAGE = "com.akashic.thepatcher.module.framecost.";

    public static void main(String[] arguments) throws Exception {
        final boolean old = "old".equals(arguments[1]);
        try {
            Class.forName("com.gtnewhorizons.angelica.glsm.GLSMRasterizer", false, NoAngelicaGate.class.getClassLoader());
            throw new AssertionError("Angelica is in the class path");
        } catch (ClassNotFoundException expected) {
            // As in the game of the player.
        }

        check(stops(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 3; i++) DrawStates.frame();
            }
        }) == old, "the first frame");
        check(old || !DrawStates.enabled && DrawStates.repairs == 0, "the faces are left alone");
        check(stops(new Runnable() {
            @Override
            public void run() {
                final RenderPartTransmitter renderer = null;
                final PartUniversalCable cable = null;
                check(!PipeContents.cable(renderer, cable, new Vector3()), "the original draws a cable");
                check(!PipeContents.conductor(renderer, null, new Vector3()), "the original draws a conductor");
                check(!PipeContents.tube(renderer, null, new Vector3()), "the original draws a tube");
                check(!PipeContents.pipe(renderer, null, new Vector3()), "the original draws a pipe");
            }
        }) == old, "a cable of Mekanism");

        final Set<String> needing = needing(arguments[0]);
        final Set<String> expected = new TreeSet<>();
        for (String name : old ? new String[] {"DrawStates", "PipeContents", "PipeContents$Shape"}
            : new String[] {"FaceStates", "PipeMeshes", "PipeMeshes$Shape"}) expected.add(PACKAGE + name);
        check(needing.equals(expected), "classes that cannot be loaded without Angelica: " + needing);
        System.out.println("NO_ANGELICA PASS " + arguments[1]);
    }

    private static boolean stops(Runnable run) {
        try {
            run.run();
            return false;
        } catch (NoClassDefFoundError e) {
            check(e.getMessage().contains("ngelica") || e.getMessage().contains("initialize"), e.toString());
            return true;
        }
    }

    /** Java checks a class when it is first used. This does it for all, and gives those that miss a class of Angelica. */
    private static Set<String> needing(String jar) throws Exception {
        final Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        final sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
        final Set<String> found = new TreeSet<>();
        int classes = 0;
        try (ZipFile zip = new ZipFile(jar)) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (!entry.getName().startsWith("com/akashic/thepatcher/module/") || !entry.getName().endsWith(".class")) continue;
                final String name = entry.getName().substring(0, entry.getName().length() - 6).replace('/', '.');
                classes++;
                try {
                    unsafe.ensureClassInitialized(Class.forName(name, false, NoAngelicaGate.class.getClassLoader()));
                } catch (Throwable error) {
                    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                        if (String.valueOf(cause.getMessage()).contains("com/gtnewhorizons/angelica")) found.add(name);
                    }
                    if (name.startsWith(PACKAGE) && String.valueOf(error.getMessage()).startsWith("Could not initialize")) found.add(name);
                }
            }
        }
        check(classes > 100, "classes of the JAR: " + classes);
        return found;
    }

    private static void check(boolean right, String what) {
        if (!right) throw new AssertionError(what);
    }
}
