package electroblob.wizardry.entity.construct;
/** Gate shape: the server's EntityForcefield (owner by name with a cache, isProtecting). */
public class EntityForcefield extends net.minecraft.entity.Entity {
    private String ownerName;
    private net.minecraft.entity.EntityLivingBase ownerCache;
    @Override public void func_70071_h_() {}
    public boolean isProtecting(net.minecraft.entity.Entity e) { return true; }
}
