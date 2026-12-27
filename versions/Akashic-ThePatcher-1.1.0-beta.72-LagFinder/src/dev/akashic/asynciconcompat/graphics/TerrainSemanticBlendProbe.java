package dev.akashic.asynciconcompat.graphics;

import com.gtnewhorizons.angelica.glsm.GLSMBlend;
import com.gtnewhorizons.angelica.glsm.backend.BackendManager;
import com.gtnewhorizons.angelica.rendering.celeritas.BlockRenderLayer;

/**
 * Before each layer of the terrain: the layers without translucent blocks are drawn with blending off, whatever a mod left on.
 *
 * Made again without the measuring of beta.25, which asked OpenGL for six values before each layer of each frame. A driver that
 * works on a thread of its own stops the game to answer such a question. Turning blending off needs no answer: what Angelica
 * remembers is corrected if it says "on", and what OpenGL has is set to "off" either way.
 *
 * -Dakashic.forceOpaqueTerrainBlendOff=false: off, as before.
 */
public final class TerrainSemanticBlendProbe {

    private static final int GL_BLEND = 3042;
    private static final boolean GUARD = Boolean.parseBoolean(System.getProperty("akashic.forceOpaqueTerrainBlendOff", "true"));

    private TerrainSemanticBlendProbe() {}

    public static void beforeLayer(BlockRenderLayer layer) {
        if (!GUARD || layer == null || layer == BlockRenderLayer.TRANSLUCENT) return;
        if (GLSMBlend.getBlendMode().isEnabled()) GLSMBlend.disableBlend();
        else BackendManager.RENDER_BACKEND.disable(GL_BLEND);
    }
}
