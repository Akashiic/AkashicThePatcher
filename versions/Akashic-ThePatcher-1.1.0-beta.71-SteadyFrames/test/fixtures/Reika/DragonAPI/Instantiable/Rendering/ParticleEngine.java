package Reika.DragonAPI.Instantiable.Rendering;

import java.util.ArrayList;
import java.util.Iterator;

/** The part of DragonAPI V33b that updates particles. */
public class ParticleEngine {

    public static Object list() {
        return new ParticleList();
    }

    private static class ParticleList {
        public final ArrayList<int[]> particles = new ArrayList<>();
        public String iterator;

        public void run() {
            tick();
        }

        private void tick() {
            Iterator<int[]> it = this.particles.iterator();
            iterator = it.getClass().getName();
            while (it.hasNext()) {
                int[] left = it.next();
                if (--left[0] <= 0) {
                    it.remove();
                }
            }
        }
    }
}
