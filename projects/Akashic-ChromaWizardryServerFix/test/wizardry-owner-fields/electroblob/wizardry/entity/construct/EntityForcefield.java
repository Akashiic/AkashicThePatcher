package electroblob.wizardry.entity.construct;
/** Gate shape: a Wizardry build with the fields the mixin expects (owner by name with a cache, isProtecting). */
public class EntityForcefield extends net.minecraft.entity.Entity {
    private String ownerName;
    private net.minecraft.entity.EntityLivingBase ownerCache;
    @Override public void func_70071_h_() {}
    public boolean isProtecting(net.minecraft.entity.Entity e) { return true; }
}
