package journeymap.client.ui.minimap;

import java.util.List;
import journeymap.client.render.backend.RenderContext;
import journeymap.client.render.draw.DrawStep;

public class MiniMap {
    public List<DrawStep> steps;

    public void drawOnMapEntities(RenderContext ctx, double rotation) {
        for (DrawStep.Pass pass : DrawStep.Pass.values()) {
            double z = 1;
            for (int i = 0; i < steps.size(); i++) {
                ctx.pushPose();
                ctx.translate(0, 0, z += 0.5);
                steps.get(i).draw(ctx, pass, i, -i, null, 1, rotation);
                ctx.popPose();
            }
        }
    }
}
