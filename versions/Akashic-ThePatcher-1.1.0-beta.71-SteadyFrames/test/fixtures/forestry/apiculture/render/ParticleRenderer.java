package forestry.apiculture.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The loop of Forestry 4.11.36 (update is private there), over particles that only count. */
public class ParticleRenderer {

    public static class Particle {
        public int left;
        public int updates;
        public Runnable also;

        public Particle(int left) {
            this.left = left;
        }

        boolean update() {
            updates++;
            if (also != null) also.run();
            return --left <= 0;
        }
    }

    public final List<Particle> particles = new ArrayList<>();
    public String iterator;

    public void run() {
        update();
    }

    private synchronized void update() {
        Iterator<Particle> it = this.particles.iterator();
        iterator = it.getClass().getName();
        while (it.hasNext()) {
            Particle particle = it.next();
            if (particle.update()) {
                it.remove();
            }
        }
    }
}
