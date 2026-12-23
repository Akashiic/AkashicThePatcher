package com.akashic.thepatcher.module.framecost;

import java.util.List;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;

import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.client.model.obj.Face;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.TextureCoordinate;
import net.minecraftforge.client.model.obj.Vertex;

/**
 * One group of an OBJ model. Forge sends its faces again, vertex by vertex, at each renderPart, renderOnly and
 * renderAllExcept (the whole model, renderAll, already is a buffer with Angelica). From the second draw on, the group is
 * a buffer too. Each draw checks one of its faces, in turn, so a mod that changes the model (Immersive Engineering moves
 * the texture coordinates to an icon) gets a new buffer; a group that keeps changing goes back to the original draw.
 */
public final class ModelPart {

    public static final String DISABLE = "akashic.modelParts.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int MAX_BUILDS = 8;

    private IVertexArrayObject mesh;
    private int[] faces;
    private int mode;
    private int next;
    private int builds;
    private boolean seen;

    /** First thing in GroupObject.render(). @return whether the group was drawn */
    public boolean draw(final GroupObject group) {
        if (!enabled || builds > MAX_BUILDS) return false;
        if (!seen) {
            // Models drawn once go into display lists or chunks.
            seen = true;
            return false;
        }
        final List<Face> list = group.faces;
        if (list.isEmpty() || !GpuMesh.usable()) return false;
        if (mesh == null || changed(group, list)) {
            if (!build(group, list)) return false;
        }
        mesh.render();
        return true;
    }

    private boolean changed(GroupObject group, List<Face> list) {
        if (faces.length != list.size() || mode != group.glDrawingMode) return true;
        final int face = next;
        next = face + 1 == faces.length ? 0 : face + 1;
        return faces[face] != digest(list.get(face));
    }

    private boolean build(final GroupObject group, List<Face> list) {
        if (mesh != null) mesh.delete();
        mesh = null;
        if (++builds > MAX_BUILDS) {
            BundleLog.info("Model group " + group.name + " keeps changing: drawn as before.");
            return false;
        }
        try {
            mesh = GpuMesh.build(new GpuMesh.Shape() {
                @Override
                public void write(Tessellator tessellator) {
                    tessellator.func_78371_b(group.glDrawingMode);
                    group.render(tessellator);
                }
            });
            // After the draw, which fills in the normals that the file does not have.
            final int[] digests = new int[list.size()];
            for (int i = 0; i < digests.length; i++) digests[i] = digest(list.get(i));
            faces = digests;
            mode = group.glDrawingMode;
            next = 0;
            return true;
        } catch (RuntimeException e) {
            builds = MAX_BUILDS + 1;
            BundleLog.warn("Model group " + group.name + " drawn as before: " + e);
            return false;
        }
    }

    private static int digest(Face face) {
        int hash = vertex(1, face.faceNormal);
        for (Vertex vertex : face.vertices) hash = vertex(hash, vertex);
        final TextureCoordinate[] coordinates = face.textureCoordinates;
        if (coordinates != null) {
            for (TextureCoordinate at : coordinates) {
                hash = 31 * (31 * hash + Float.floatToRawIntBits(at.u)) + Float.floatToRawIntBits(at.v);
            }
        }
        return hash;
    }

    private static int vertex(int hash, Vertex at) {
        if (at == null) return 31 * hash;
        return 31 * (31 * (31 * hash + Float.floatToRawIntBits(at.x)) + Float.floatToRawIntBits(at.y))
            + Float.floatToRawIntBits(at.z);
    }
}
