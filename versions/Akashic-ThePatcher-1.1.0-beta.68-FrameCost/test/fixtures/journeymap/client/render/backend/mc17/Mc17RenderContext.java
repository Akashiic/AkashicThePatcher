package journeymap.client.render.backend.mc17;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import journeymap.client.render.backend.DrawLayer;
import journeymap.client.render.backend.DrawLayers;
import journeymap.client.render.backend.LayerSink;
import journeymap.client.render.backend.RenderContext;
import journeymap.client.render.draw.DrawUtil;

/** Writes down each square with the height it ends at, and counts the draws. */
public class Mc17RenderContext implements RenderContext, DrawLayers, LayerSink {
    private static DrawLayer activeLayer;
    private double z;
    private final ArrayDeque<Double> poses = new ArrayDeque<Double>();
    private final List<String> open = new ArrayList<String>();
    public final List<String> squares = new ArrayList<String>();
    public int draws;

    static final class Icon implements DrawLayer {
        final int texture;

        Icon(int texture) {
            this.texture = texture;
        }
    }

    public DrawLayer icon(int texture) {
        return new Icon(texture);
    }

    public void pushPose() {
        poses.push(z);
    }

    public void popPose() {
        z = poses.pop();
    }

    public void translate(double x, double y, double dz) {
        z += dz;
    }

    /** As in JourneyMap: another layer object ends the draw of the one before. */
    public LayerSink layer(DrawLayer layer) {
        if (layer != activeLayer) flushLayers();
        activeLayer = layer;
        return this;
    }

    /** What the matrix does to a batch when it is drawn: the whole batch has one matrix. */
    public void square(double x, double y) {
        open.add(((Icon) activeLayer).texture + "@" + x + "," + y + "," + DrawUtil.zLevel);
    }

    public void flushLayers() {
        if (!open.isEmpty()) {
            draws++;
            for (String square : open) {
                final int cut = square.lastIndexOf(',') + 1;
                squares.add(square.substring(0, cut) + (Double.parseDouble(square.substring(cut)) + z));
            }
            open.clear();
        }
        activeLayer = null;
    }

    public boolean settled() {
        return poses.isEmpty() && z == 0 && open.isEmpty();
    }
}
