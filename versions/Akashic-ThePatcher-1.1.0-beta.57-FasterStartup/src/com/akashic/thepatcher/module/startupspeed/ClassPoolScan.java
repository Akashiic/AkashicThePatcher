package com.akashic.thepatcher.module.startupspeed;

/**
 * Reads only the constant pool strings of a class file and reports which of the gated transformers could care about it.
 *
 * Every condition those transformers test is an annotation descriptor, the class name or the super class name, and all of
 * them are whole Utf8 entries of the pool, so matching the start of the entries is enough. Anything unexpected
 * (bad magic, unknown tag, truncated data) answers ALL, which means "run the original transformer".
 */
final class ClassPoolScan {

    static final int STRIP = 1;
    static final int REPARENT = 2;
    static final int INJECT = 4;
    static final int BIOME_LAYER = 8;
    static final int STRUCTURE = 16;
    static final int ROTARY = 32;
    static final int INVTWEAKS = 64;
    static final int ALL = -1;

    private static final byte[] A_STRIP = ascii("LReika/DragonAPI/ASM/DependentMethodStripper$");
    private static final byte[] A_REPARENT = ascii("LReika/DragonAPI/ASM/ClassReparenter$");
    private static final byte[] A_INJECT = ascii("LReika/DragonAPI/ASM/InterfaceInjector$");
    private static final byte[] A_INVTWEAKS = ascii("Linvtweaks/");
    private static final byte[] C_INVTWEAKS = ascii("invtweaks/");
    private static final byte[] C_ROTARY = ascii("Reika/RotaryCraft/");
    private static final byte[] C_BIOME_LAYER = ascii("net/minecraft/world/gen/layer/GenLayerBiome");
    private static final byte[] C_STRUCTURE = ascii("net/minecraft/world/gen/structure/");

    /** The same array goes through several gates in a row: remember the last answer of this thread. */
    private static final ThreadLocal<Object[]> LAST = new ThreadLocal<Object[]>();

    private ClassPoolScan() {
    }

    static int flags(byte[] bytes) {
        Object[] last = LAST.get();
        if (last == null) {
            last = new Object[2];
            LAST.set(last);
        } else if (last[0] == bytes) {
            return ((Integer) last[1]).intValue();
        }
        int flags;
        try {
            flags = scan(bytes);
        } catch (RuntimeException malformed) {
            flags = ALL;
        }
        last[0] = bytes;
        last[1] = Integer.valueOf(flags);
        return flags;
    }

    static int scan(byte[] b) {
        if (b.length < 10 || b[0] != (byte) 0xCA || b[1] != (byte) 0xFE || b[2] != (byte) 0xBA || b[3] != (byte) 0xBE) {
            return ALL;
        }
        final int count = u2(b, 8);
        int flags = 0;
        int p = 10;
        for (int i = 1; i < count; i++) {
            switch (b[p]) {
                case 1: { // Utf8
                    final int length = u2(b, p + 1);
                    final int start = p + 3;
                    p = start + length;
                    if (length < 10) {
                        break;
                    }
                    if (p > b.length) {
                        return ALL;
                    }
                    flags |= match(b, start, length);
                    break;
                }
                case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
                    p += 5;
                    break;
                case 5: case 6: // long and double take two slots
                    p += 9;
                    i++;
                    break;
                case 7: case 8: case 16: case 19: case 20:
                    p += 3;
                    break;
                case 15:
                    p += 4;
                    break;
                default:
                    return ALL;
            }
        }
        return p + 6 <= b.length ? flags : ALL;
    }

    private static int match(byte[] b, int start, int length) {
        switch (b[start]) {
            case 'L':
                if (starts(b, start, length, A_STRIP)) return STRIP;
                if (starts(b, start, length, A_REPARENT)) return REPARENT;
                if (starts(b, start, length, A_INJECT)) return INJECT;
                return starts(b, start, length, A_INVTWEAKS) ? INVTWEAKS : 0;
            case 'R':
                return starts(b, start, length, C_ROTARY) ? ROTARY : 0;
            case 'i':
                return starts(b, start, length, C_INVTWEAKS) ? INVTWEAKS : 0;
            case 'n':
                if (starts(b, start, length, C_BIOME_LAYER)) return BIOME_LAYER;
                return starts(b, start, length, C_STRUCTURE) ? STRUCTURE : 0;
            default:
                return 0;
        }
    }

    private static boolean starts(byte[] b, int start, int length, byte[] prefix) {
        if (length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (b[start + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static int u2(byte[] b, int p) {
        return (b[p] & 0xFF) << 8 | b[p + 1] & 0xFF;
    }

    private static byte[] ascii(String s) {
        final byte[] out = new byte[s.length()];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) s.charAt(i);
        }
        return out;
    }
}
