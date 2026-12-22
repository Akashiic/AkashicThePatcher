import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Arrays;

import com.akashic.thepatcher.module.mirai.MiraiFogLeakTransformer;

/**
 * FogLeakGate shape-classes [Mirai jar]: the end of a frame above the clouds, with Mirai's fog methods before and after
 * the fix. The Mirai jar is optional (it is not public); when given, its real RenderHelper must be accepted too.
 */
public final class FogLeakGate {

    static final String HELPER = "com.seibel.distanthorizons.forge17.RenderHelper";
    static final String COMMON = "com.seibel.distanthorizons.common.commonMixins.MixinVanillaFogCommon";
    static final String LWJGL = "com.seibel.distanthorizons.lwjgl.LWJGLServiceProvider";

    public static void main(String[] args) throws Exception {
        final URL shapes = new File(args[0]).toURI().toURL();
        final byte[] original = read(new URL(shapes, HELPER.replace('.', '/') + ".class"));
        final MiraiFogLeakTransformer transformer = new MiraiFogLeakTransformer();

        System.setProperty("akashic.miraiFogLeak.disable", "true");
        check(transformer.transform(HELPER, HELPER, original) == original, "kill-switch");
        System.clearProperty("akashic.miraiFogLeak.disable");
        check(transformer.transform("a.B", "a.B", original) == original, "other class");
        final byte[] patched = transformer.transform(HELPER, HELPER, original);
        check(patched != original && !Arrays.equals(patched, original), "not patched");
        check(transformer.transform(HELPER, HELPER, patched) == patched, "second pass must be refused");

        check(hudFog(shapes, original, false), "the leak was not reproduced with the original class");
        check(!hudFog(shapes, patched, false), "fog still on for the HUD");
        // Distant Horizons hides the vanilla fog: same result before and after.
        check(!hudFog(shapes, original, true) && !hudFog(shapes, patched, true), "hidden vanilla fog changed");

        if (args.length > 1) {
            final byte[] real = read(new URL("jar:" + new File(args[1]).toURI() + "!/" + HELPER.replace('.', '/') + ".class"));
            check(transformer.transform(HELPER, HELPER, real) != real, "the real Mirai RenderHelper was refused");
            System.out.println("FOG_LEAK_REAL_MIRAI PASS");
        }
        System.out.println("FOG_LEAK_GATE PASS java=" + System.getProperty("java.specification.version"));
    }

    /** renderCloudsCheck's end: glDisable(GL_FOG); setupFog(1) = enableFog() ... disableFogDuringSetup(). */
    static boolean hudFog(URL shapes, final byte[] helper, boolean cancel) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {shapes}, null) {
            @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                return HELPER.equals(name) ? defineClass(name, helper, 0, helper.length) : super.findClass(name);
            }
        }) {
            loader.loadClass(COMMON).getField("cancel").setBoolean(null, cancel);
            final Class<?> gl = loader.loadClass(LWJGL);
            gl.getField("fog").setBoolean(null, false);
            final Class<?> c = loader.loadClass(HELPER);
            final Method enable = c.getMethod("enableFog");
            final Method disable = c.getMethod("disableFogDuringSetup");
            enable.invoke(null);
            disable.invoke(null);
            return gl.getField("fog").getBoolean(null);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static byte[] read(URL url) throws Exception {
        try (InputStream in = url.openStream()) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }
}
