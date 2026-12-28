package com.Zoko061602.SuperTic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The questions of SuperTiC 1.5.6 for the effect of a material, 2 for a part and 12 for a tool. */
public class TooltipEventHandler {

    public static final HashMap<Integer, Integer> EFFECTS = new HashMap<>();
    public static final HashMap<Integer, String> MATERIALS = new HashMap<>();

    public int addPartTooltips(int m) {
        return EFFECTS.get(m) * 100 + EFFECTS.get(m);
    }

    public List<Integer> addPotionTooltips(int a, int b, int c, int d) {
        final List<Integer> found = new ArrayList<>();
        if (EFFECTS.get(a) != 0) found.add(EFFECTS.get(a) + EFFECTS.get(a));
        if (EFFECTS.get(b) != 0) found.add(EFFECTS.get(b) + EFFECTS.get(b));
        if (EFFECTS.get(c) != 0) found.add(EFFECTS.get(c) + EFFECTS.get(c));
        if (EFFECTS.get(d) != 0) found.add(EFFECTS.get(d) + EFFECTS.get(d));
        return found;
    }

    public String addGregTooltips(int m) {
        return MATERIALS.get(m);
    }
}
