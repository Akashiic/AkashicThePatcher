package fossilsarcheology.server.entity;

import java.util.ArrayList;
import java.util.List;

/** The part of a dinosaur's tick that looks around, with the conditions in the order of the mod. */
public class EntityPrehistoric {
    public final List<EntityPrehistoric> flockMembers = new ArrayList<>();
    public EntityPrehistoric leader;
    public boolean plants;
    public boolean crowded;
    public boolean mood_noplants;
    public boolean mood_nospace;
    public int mood;
    public int field_70173_aa;
    public int looked;

    public boolean arePlantsNearby(int range) {
        for (int r = 1; r <= range; r++) looked++;
        return plants;
    }

    public boolean isThereNearbyTypes() {
        looked++;
        return crowded;
    }

    public void func_70636_d() {
        if (!this.arePlantsNearby(16) && !mood_noplants && field_70173_aa % 1200 == 0) {
            mood_noplants = true;
            mood -= 50;
        }
        if (this.arePlantsNearby(16) && field_70173_aa % 1200 == 0) {
            if (mood_noplants) mood += 50;
            mood_noplants = false;
        }
        if (this.isThereNearbyTypes() && !mood_nospace && field_70173_aa % 1200 == 0) {
            mood_nospace = true;
            mood -= 50;
        }
        if (!this.isThereNearbyTypes() && field_70173_aa % 1200 == 0) {
            if (mood_nospace) mood += 50;
            mood_nospace = false;
        }
        if (leader != null) leader.flockMembers.add(this);
    }
}
