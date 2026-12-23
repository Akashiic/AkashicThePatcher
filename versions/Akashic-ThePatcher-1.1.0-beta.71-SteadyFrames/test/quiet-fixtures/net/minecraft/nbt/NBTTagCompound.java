package net.minecraft.nbt;

import java.util.HashMap;
import java.util.Map;

public class NBTTagCompound {
    public static int made;
    private final Map<String, Object> tags = new HashMap<>();

    public NBTTagCompound() {
        made++;
    }

    public void put(String name, Object value) {
        tags.put(name, value);
    }

    public boolean func_150297_b(String name, int type) {
        return type == 10 && tags.get(name) instanceof NBTTagCompound;
    }

    public NBTTagCompound func_74775_l(String name) {
        return func_150297_b(name, 10) ? (NBTTagCompound) tags.get(name) : new NBTTagCompound();
    }

    public boolean func_74767_n(String name) {
        return Boolean.TRUE.equals(tags.get(name));
    }
}
