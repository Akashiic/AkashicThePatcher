package Reika.DragonAPI.Instantiable.Event.Client;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;

/** DragonAPI calls its watchers before and after the renderer; one of them can draw in its place. */
public abstract class TileEntityRenderEvent {
    public static TileRenderWatcher[] listeners;

    public static void fire(TileEntitySpecialRenderer tesr, TileEntity te, double par2, double par4, double par6, float par8) {
        if (listeners != null) {
            for (TileRenderWatcher l : listeners) if (l.preTileRender(tesr, te, par2, par4, par6, par8)) return;
        }
        tesr.func_147500_a(te, par2, par4, par6, par8);
        if (listeners != null) {
            for (TileRenderWatcher l : listeners) l.postTileRender(tesr, te, par2, par4, par6, par8);
        }
    }

    public interface TileRenderWatcher {
        boolean preTileRender(TileEntitySpecialRenderer tesr, TileEntity te, double par2, double par4, double par6, float par8);

        void postTileRender(TileEntitySpecialRenderer tesr, TileEntity te, double par2, double par4, double par6, float par8);
    }
}
