package com.akashic.thepatcher.module.framecost;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

import com.akashic.thepatcher.util.BundleLog;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizons.angelica.glsm.GLSMDraws;
import com.gtnewhorizons.angelica.rendering.tesr.BatchEligibility;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.Vec3;

/**
 * Models made of many boxes, one draw for each (an energy cube of Mekanism takes 46). Angelica draws the parts of many
 * models together, but only when the renderer does nothing it cannot follow, and Mekanism's change the light in the
 * middle. The model classes send their parts here; the ones that come one after the other, with nothing in between, are
 * kept as one buffer. Every draw compares the position, the angles and the visibility of each part with the ones in the
 * buffer; parts that keep moving go back to one draw each, and so does everything Angelica does draw together.
 */
public final class PartRuns {

    public static final String DISABLE = "akashic.partRuns.disable";
    public static volatile boolean enabled = !Boolean.getBoolean(DISABLE);

    private static final int MAX_BUILDS = 8;
    /** Draws before the first buffer: Angelica needs to see a renderer once to know whether it can follow it. */
    private static final int WAIT = 40;
    private static final int VALUES = 10;
    private static final MethodHandle QUADS = quads();
    private static final boolean SUPPORTED = supported();

    private static final Map<ModelRenderer, Run> RUNS = new IdentityHashMap<>();
    private static ModelRenderer[] parts = new ModelRenderer[32];
    private static int count;
    private static float scale;

    private PartRuns() {}

    private static MethodHandle quads() {
        try {
            final Field field = ModelBox.class.getDeclaredField("field_78254_i");
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field).asType(MethodType.methodType(TexturedQuad[].class, ModelBox.class));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static boolean supported() {
        if (QUADS == null) return false;
        try {
            BatchEligibility.batchingAllowed();
            return GLSMDraws.drawCalls >= 0;
        } catch (LinkageError e) {
            BundleLog.info("Models are drawn part by part: no Angelica batches (" + e + ").");
            return false;
        }
    }

    /** In the place of ModelRenderer.render in the model classes. */
    public static void add(ModelRenderer part, float size) {
        if (!enabled || !SUPPORTED || part == null) {
            if (count > 0) flush();
            part.func_78785_a(size);
            return;
        }
        if (count > 0 && size != scale) flush();
        if (count == parts.length) parts = Arrays.copyOf(parts, 2 * count);
        scale = size;
        parts[count++] = part;
    }

    /** Before any other call of the model classes, and at the end of their methods. */
    public static void flush() {
        if (count == 0) return;
        final int n = count;
        count = 0;
        if (n > 1 && together(n)) return;
        for (int i = 0; i < n; i++) parts[i].func_78785_a(scale);
    }

    private static boolean together(int n) {
        if (BatchEligibility.batchingAllowed()) return false;
        Run run = RUNS.get(parts[0]);
        while (run != null && !run.has(parts, n)) run = run.next;
        if (run == null) {
            run = new Run(Arrays.copyOf(parts, n), scale, RUNS.get(parts[0]));
            RUNS.put(parts[0], run);
        }
        if (run.waited < WAIT) {
            run.waited++;
            return false;
        }
        if (run.builds > MAX_BUILDS || run.scale != scale || !GpuMesh.usable()) return false;
        if ((run.mesh == null || run.moved()) && !run.build()) return false;
        BatchEligibility.beginExpectedDraws(GLSMDraws.drawCalls);
        try {
            run.mesh.render();
        } finally {
            BatchEligibility.endExpectedDraws(GLSMDraws.drawCalls);
        }
        return true;
    }

    private static final class Run implements GpuMesh.Shape {

        final ModelRenderer[] parts;
        final float scale;
        /** Another run that starts with the same part. */
        final Run next;
        final float[] values;
        IVertexArrayObject mesh;
        int waited;
        int builds;

        Run(ModelRenderer[] parts, float scale, Run next) {
            this.parts = parts;
            this.scale = scale;
            this.next = next;
            values = new float[parts.length * VALUES];
        }

        boolean has(ModelRenderer[] others, int n) {
            if (n != parts.length) return false;
            for (int i = 0; i < n; i++) if (parts[i] != others[i]) return false;
            return true;
        }

        boolean moved() {
            final float[] was = values;
            int i = 0;
            for (ModelRenderer part : parts) {
                if (was[i] != shown(part) || was[i + 1] != part.field_78795_f || was[i + 2] != part.field_78796_g
                    || was[i + 3] != part.field_78808_h || was[i + 4] != part.field_78800_c || was[i + 5] != part.field_78797_d
                    || was[i + 6] != part.field_78798_e || was[i + 7] != part.field_82906_o || was[i + 8] != part.field_82908_p
                    || was[i + 9] != part.field_82907_q) return true;
                i += VALUES;
            }
            return false;
        }

        /** The boxes of a part that is drawn, plus one; 0 for a hidden one. */
        private static float shown(ModelRenderer part) {
            return part.field_78807_k || !part.field_78806_j ? 0 : 1 + part.field_78804_l.size();
        }

        boolean build() {
            if (mesh != null) mesh.delete();
            mesh = null;
            if (++builds > MAX_BUILDS || !plain()) {
                builds = MAX_BUILDS + 1;
                return false;
            }
            int i = 0;
            for (ModelRenderer part : parts) {
                values[i] = shown(part);
                values[i + 1] = part.field_78795_f;
                values[i + 2] = part.field_78796_g;
                values[i + 3] = part.field_78808_h;
                values[i + 4] = part.field_78800_c;
                values[i + 5] = part.field_78797_d;
                values[i + 6] = part.field_78798_e;
                values[i + 7] = part.field_82906_o;
                values[i + 8] = part.field_82908_p;
                values[i + 9] = part.field_82907_q;
                i += VALUES;
            }
            try {
                mesh = GpuMesh.build(this);
                return true;
            } catch (RuntimeException e) {
                builds = MAX_BUILDS + 1;
                BundleLog.warn("Model drawn part by part: " + e);
                return false;
            }
        }

        /** Whether the parts are what the game makes: no classes of a mod, no parts inside parts, something to draw. */
        private boolean plain() {
            boolean any = false;
            for (ModelRenderer part : parts) {
                if (part.getClass() != ModelRenderer.class || part.field_78805_m != null && !part.field_78805_m.isEmpty()) return false;
                for (Object box : part.field_78804_l) {
                    if (box.getClass() != ModelBox.class) return false;
                    any |= shown(part) != 0;
                }
            }
            return any;
        }

        @Override
        public void write(Tessellator to) {
            to.func_78382_b();
            for (ModelRenderer part : parts) {
                if (shown(part) == 0) continue;
                final Place place = new Place(part, scale);
                for (Object box : part.field_78804_l) {
                    for (TexturedQuad quad : quadsOf((ModelBox) box)) place.write(to, quad);
                }
            }
        }

        private static TexturedQuad[] quadsOf(ModelBox box) {
            try {
                return (TexturedQuad[]) QUADS.invokeExact(box);
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Where a part goes: turned around X, then Y, then Z, and moved, as ModelRenderer does it with OpenGL. */
    private static final class Place {

        private final double scale;
        private final double x, y, z;
        private final double sinX, cosX, sinY, cosY, sinZ, cosZ;
        private double atX, atY, atZ;

        Place(ModelRenderer part, float scale) {
            this.scale = scale;
            x = part.field_82906_o + part.field_78800_c * scale;
            y = part.field_82908_p + part.field_78797_d * scale;
            z = part.field_82907_q + part.field_78798_e * scale;
            sinX = Math.sin(part.field_78795_f);
            cosX = Math.cos(part.field_78795_f);
            sinY = Math.sin(part.field_78796_g);
            cosY = Math.cos(part.field_78796_g);
            sinZ = Math.sin(part.field_78808_h);
            cosZ = Math.cos(part.field_78808_h);
        }

        private void turn(double px, double py, double pz) {
            final double y1 = py * cosX - pz * sinX, z1 = py * sinX + pz * cosX;
            final double x2 = px * cosY + z1 * sinY;
            atZ = z1 * cosY - px * sinY;
            atX = x2 * cosZ - y1 * sinZ;
            atY = x2 * sinZ + y1 * cosZ;
        }

        void write(Tessellator to, TexturedQuad quad) {
            final PositionTextureVertex[] corners = quad.field_78239_a;
            final Vec3 a = corners[1].field_78243_a.func_72444_a(corners[0].field_78243_a);
            final Vec3 b = corners[1].field_78243_a.func_72444_a(corners[2].field_78243_a);
            final Vec3 normal = b.func_72431_c(a).func_72432_b();
            turn(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
            to.func_78375_b((float) atX, (float) atY, (float) atZ);
            for (int i = 0; i < 4; i++) {
                final Vec3 corner = corners[i].field_78243_a;
                turn(corner.field_72450_a * scale, corner.field_72448_b * scale, corner.field_72449_c * scale);
                to.func_78374_a(atX + x, atY + y, atZ + z, corners[i].field_78241_b, corners[i].field_78242_c);
            }
        }
    }
}
