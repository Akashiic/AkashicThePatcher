package am2.spell;

import java.util.ArrayList;

import am2.api.SkillTreeEntry;
import am2.api.spell.component.interfaces.ISkillTreeEntry;

public class SkillTreeManager {
    private final ArrayList<SkillTreeEntry> offenseTree = new ArrayList<>();
    private final ArrayList<SkillTreeEntry> defenseTree = new ArrayList<>();
    private final ArrayList<SkillTreeEntry> utilityTree = new ArrayList<>();
    private final ArrayList<SkillTreeEntry> talentTree = new ArrayList<>();
    public static final SkillTreeManager instance = new SkillTreeManager();
    /** Copies made, to know that the original did not run. */
    public static int copies;

    public ArrayList<SkillTreeEntry> getTree(int tree) {
        copies++;
        return new ArrayList<>(real(tree));
    }

    public ArrayList<SkillTreeEntry> real(int tree) {
        return tree == 0 ? offenseTree : tree == 1 ? defenseTree : tree == 2 ? utilityTree : talentTree;
    }

    public SkillTreeEntry getSkillTreeEntry(ISkillTreeEntry part) {
        return slowly(part);
    }

    public static SkillTreeEntry slowly(ISkillTreeEntry part) {
        for (int tree = 0; tree < 4; tree++) {
            for (SkillTreeEntry entry : instance.getTree(tree)) {
                final ISkillTreeEntry item = entry.registeredItem;
                if (item != null && item == part) return entry;
            }
        }
        return null;
    }
}
