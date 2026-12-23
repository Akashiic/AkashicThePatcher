package Reika.DragonAPI.Libraries.IO;

import org.lwjgl.opengl.GL11;

/** DragonAPI's class loads textures itself and binds them in five places. */
public class ReikaTextureHelper {

    public static int bindTexture(int gl) {
        GL11.glBindTexture(3553, gl);
        return gl;
    }

    public static int bindRemote(Integer gl) {
        GL11.glBindTexture(3553, gl);
        return gl;
    }

    public static int bindFinalTexture(Integer gl) {
        GL11.glBindTexture(3553, gl);
        return gl;
    }

    public static int bindRawTexture(Integer gl) {
        if (gl != null) {
            GL11.glBindTexture(3553, gl);
        }
        return gl != null ? gl : 0;
    }

    public static int bindRawImage(Integer gl) {
        if (gl != null) GL11.glBindTexture(3553, gl);
        return gl != null ? gl : 0;
    }
}
