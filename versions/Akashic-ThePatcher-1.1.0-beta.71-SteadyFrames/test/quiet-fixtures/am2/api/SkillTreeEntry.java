package am2.api;

import am2.api.spell.component.interfaces.ISkillTreeEntry;

public class SkillTreeEntry {
    public ISkillTreeEntry registeredItem;
    public boolean enabled = true;

    public SkillTreeEntry(ISkillTreeEntry item) {
        registeredItem = item;
    }
}
