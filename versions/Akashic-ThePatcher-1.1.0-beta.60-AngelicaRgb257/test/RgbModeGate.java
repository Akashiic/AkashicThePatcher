import com.akashic.thepatcher.module.rgb.RgbFontBridge;
import com.gtnewhorizons.angelica.config.AngelicaConfig;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;

/**
 * RgbFontBridge with a font renderer and an Angelica shaped like 2.2.57 (getListMode() only in GLSMDraws).
 *
 *   java RgbModeGate native|fallback     (fallback: the unfixed beta.59, which lowers every RGB colour)
 */
public final class RgbModeGate {
    private static final String RGB = "\u00a7x\u00a7f\u00a7f\u00a73\u00a71\u00a75\u00a7cHEX";

    /** Stands for net.minecraft.client.gui.FontRenderer with Angelica's mixin applied. */
    public static final class FontRenderer {
        public Object angelica$getBatcher() {
            return null;
        }
    }

    public static void main(String[] args) {
        final FontRenderer font = new FontRenderer();
        if (args[0].equals("fallback")) {
            check(!RgbFontBridge.prepare(font, RGB).contains("\u00a7x"), "beta.59 lowers RGB");
        } else {
            check(RgbFontBridge.prepare(font, RGB).equalsIgnoreCase(RGB), "RGB kept");
            GLSMDraws.listMode = 0x1300;
            check(!RgbFontBridge.prepare(font, RGB).contains("\u00a7x"), "lowered while a display list is compiled");
            GLSMDraws.listMode = 0;
            AngelicaConfig.enableRGBColors = false;
            check(!RgbFontBridge.prepare(font, RGB).contains("\u00a7x"), "lowered when Angelica's RGB option is off");
        }
        System.out.println("RGB_MODE PASS " + args[0]);
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new AssertionError(what);
        }
    }
}
