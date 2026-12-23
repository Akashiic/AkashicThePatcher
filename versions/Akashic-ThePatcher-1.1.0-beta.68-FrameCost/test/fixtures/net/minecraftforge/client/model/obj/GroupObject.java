package net.minecraftforge.client.model.obj;

import java.util.ArrayList;

import net.minecraft.client.renderer.Tessellator;

/** Same shape as Forge's. */
public class GroupObject {
    public String name = "part";
    public ArrayList<Face> faces = new ArrayList<>();
    public int glDrawingMode = 7;

    public void render() {
        if (faces.size() > 0) {
            final Tessellator tessellator = Tessellator.field_78398_a;
            tessellator.func_78371_b(glDrawingMode);
            render(tessellator);
            tessellator.func_78381_a();
        }
    }

    public void render(Tessellator tessellator) {
        for (Face face : faces) {
            if (face.faceNormal == null) face.faceNormal = new Vertex(0, 1, 0);
            for (int i = 0; i < face.vertices.length; i++) {
                final Vertex at = face.vertices[i];
                final TextureCoordinate to = face.textureCoordinates[i];
                tessellator.func_78374_a(at.x, at.y, at.z, to.u, to.v);
            }
        }
    }
}
