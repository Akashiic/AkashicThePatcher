package mekanism.client.model;

import java.lang.annotation.ElementType;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

import org.lwjgl.opengl.GL11;

/** A model in the way of Mekanism: a body, a glow over some of it, and one lamp for each side. */
public class ModelMachine extends ModelBase {
    public final ModelRenderer[] body = new ModelRenderer[12];
    public final ModelRenderer[] lamps = new ModelRenderer[6];
    public ModelRenderer door;

    public void render(float size, boolean glow) {
        body[0].func_78785_a(size);
        body[1].func_78785_a(size);
        for (int i = 2; i < body.length; i++) body[i].func_78785_a(size);
        if (glow) {
            GL11.glPushMatrix();
            GL11.glColor3d(0.5, 1, 0.25);
            GL11.glTranslatef(0, 1, 0);
            body[3].func_78785_a(size);
            body[4].func_78785_a(size);
            GL11.glPopMatrix();
        }
        door.func_78785_a(size);
        door.field_78808_h += 0.5f;
        door.func_78785_a(size);
        door.field_78808_h -= 0.5f;
        lamps[0].func_78785_a(size);
        if (!glow) return;
        lamp(size, 1);
        lamps[ElementType.METHOD.ordinal()].func_78785_a(size);
        lamps[ElementType.PARAMETER.ordinal()].func_78785_a(size);
        lamps[2].func_78785_a(2 * size);
        lamps[3].func_78785_a(size);
    }

    private void lamp(float size, int side) {
        lamps[side].func_78785_a(size);
    }
}
