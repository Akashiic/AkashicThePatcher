package net.minecraftforge.client.model.obj;

import java.util.ArrayList;

import net.minecraft.client.renderer.Tessellator;

/** Compile-time shape only; Forge supplies the class. */
public class GroupObject {
    public String name;
    public ArrayList<Face> faces;
    public int glDrawingMode;

    public void render(Tessellator tessellator) {}
}
