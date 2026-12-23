package journeymap.client.render.draw;

import journeymap.client.render.backend.DrawLayers;
import journeymap.client.render.backend.LayerSink;
import journeymap.client.render.backend.RenderContext;
import journeymap.client.render.backend.mc17.Mc17RenderContext;
import journeymap.client.render.map.Renderer;

/** drawCreature with the calls of JourneyMap's, in its order, without the entity and the window. */
public class DrawEntityStep implements DrawStep {
    public int icon;
    public int ring;
    public boolean dots;
    public boolean arrow;

    @Override
    public void draw(RenderContext ctx, Pass pass, double x, double y, Renderer renderer, double fontScale, double rotation) {
        drawCreature(ctx, pass, x, y);
    }

    private void drawCreature(RenderContext ctx, Pass pass, double x, double y) {
        final DrawLayers layers = (DrawLayers) ctx;
        if (pass == Pass.Object) {
            ctx.pushPose();
            ctx.translate(0, 0, -1);
        }
        if (pass == Pass.PreObject || pass == Pass.Object || pass == Pass.PostObject) {
            if (pass == Pass.Object && dots) square(ctx, ctx.layer(layers.icon(ring)), x, y);
            if (dots) {
                if (pass == Pass.PreObject && arrow) square(ctx, ctx.layer(layers.icon(icon)), x, y);
            } else {
                if (pass == Pass.Object) square(ctx, ctx.layer(layers.icon(ring)), x, y);
                if (pass == Pass.PreObject) square(ctx, ctx.layer(layers.icon(icon)), x, y);
                if (pass == Pass.PostObject) square(ctx, ctx.layer(layers.icon(ring + 1)), x, y);
                if (pass == Pass.PostObject) {
                    ctx.pushPose();
                    ctx.translate(0, 0, 900);
                    ctx.popPose();
                }
            }
        }
        ctx.flushLayers();
        if (pass == Pass.Object) {
            ctx.popPose();
        }
    }

    private static void square(RenderContext ctx, LayerSink sink, double x, double y) {
        if (sink != ctx) throw new AssertionError("wrong sink");
        ((Mc17RenderContext) sink).square(x, y);
    }
}
