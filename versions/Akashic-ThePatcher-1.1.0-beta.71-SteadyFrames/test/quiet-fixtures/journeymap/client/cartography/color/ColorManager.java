package journeymap.client.cartography.color;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** With texts in place of pictures. */
public class ColorManager {
    public static final Map<String, float[]> files = new HashMap<>();
    public int searches;
    private HashMap<String, float[]> iconColorCache = new HashMap<>();

    public void packsLoaded() {
        initDefaultBlockColors();
    }

    private void initDefaultBlockColors() {
        iconColorCache.clear();
    }

    public float[] getAverageColor(Collection<String> sprites) {
        if (sprites == null || sprites.isEmpty()) return null;
        final List<String> names = new ArrayList<>(sprites);
        final String name = String.join(",", names);
        float[] rgba;
        if (iconColorCache.containsKey(name)) {
            rgba = iconColorCache.get(name);
        } else {
            rgba = calculateAverageColor(sprites);
            if (rgba != null) iconColorCache.put(name, rgba);
        }
        return rgba;
    }

    private float[] calculateAverageColor(Collection<String> sprites) {
        searches++;
        return files.get(sprites.iterator().next());
    }
}
