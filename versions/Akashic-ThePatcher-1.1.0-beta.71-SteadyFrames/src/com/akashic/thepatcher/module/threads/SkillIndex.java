package com.akashic.thepatcher.module.threads;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import am2.api.SkillTreeEntry;
import am2.api.spell.component.interfaces.ISkillTreeEntry;

/**
 * Ars Magica 2 asks if a skill is turned off for each creature on each tick. To answer, it copied its four lists of skills and went
 * through them, which was the largest single source of memory for the collector to clean in a base with creatures.
 *
 * The answer is the same object, the first with that skill in the same order, kept in a table. The table is built again when a list
 * changes: Ars Magica only adds to the end of a list, or empties it and fills it with new objects.
 */
public final class SkillIndex {

    private static volatile SkillIndex index;

    private final Object[] marks;
    private final Map<ISkillTreeEntry, SkillTreeEntry> entries = new IdentityHashMap<>();

    private SkillIndex(List<?>[] trees) {
        marks = new Object[trees.length * 2];
        for (int i = 0; i < trees.length; i++) {
            marks[i * 2] = trees[i].size();
            marks[i * 2 + 1] = last(trees[i]);
            for (Object each : trees[i].toArray()) {
                final SkillTreeEntry entry = (SkillTreeEntry) each;
                if (entry.registeredItem != null && !entries.containsKey(entry.registeredItem)) {
                    entries.put(entry.registeredItem, entry);
                }
            }
        }
    }

    /** In place of SkillTreeManager.getSkillTreeEntry, with the lists in the order it goes through them. */
    public static SkillTreeEntry find(ISkillTreeEntry part, List<?> offense, List<?> defense, List<?> utility, List<?> talents) {
        SkillIndex now = index;
        if (now == null || now.changed(0, offense) || now.changed(1, defense) || now.changed(2, utility) || now.changed(3, talents)) {
            index = now = new SkillIndex(new List<?>[] {offense, defense, utility, talents});
        }
        return now.entries.get(part);
    }

    private boolean changed(int tree, List<?> list) {
        return (Integer) marks[tree * 2] != list.size() || marks[tree * 2 + 1] != last(list);
    }

    private static Object last(List<?> list) {
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }
}
