package br.com.redeakashic.chromaabilities.mixin.compat.emp;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import br.com.redeakashic.chromaabilities.emp.Fracture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

/**
 * Electroblob's Wizardry: Force Field (versão do servidor), que deixa o dono invulnerável, cura, limpa
 * efeitos negativos, empurra criaturas e desvia projéteis.
 * Se o dono estiver Fraturado ou Uncolor, o campo se desfaz na hora (o próprio setDead do campo devolve a
 * invulnerabilidade ao normal); um campo novo se desfaz no primeiro tick. Ninguém Fraturado é "protegido".
 */
@Mixin(targets = "electroblob.wizardry.entity.construct.EntityForcefield", remap = false)
public abstract class WizardryForcefieldMixin {

	@Shadow private String ownerName;
	@Shadow private EntityLivingBase ownerCache;

	@Inject(method = "func_70071_h_", at = @At("HEAD"), cancellable = true)
	private void akashic$update(CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		World w = self.field_70170_p;
		if (w == null || w.field_72995_K || self.field_70128_L)
			return;
		EntityLivingBase owner = ownerCache;
		if (owner == null && ownerName != null)
			owner = w.func_72924_a(ownerName);
		if (owner == null || !Fracture.isFractured(owner))
			return;
		self.func_70106_y();
		if (owner instanceof EntityPlayer)
			((EntityPlayer) owner).func_145747_a(new ChatComponentTranslation("akashicchroma.emp.ebw.forcefield"));
		ci.cancel();
	}

	@Inject(method = "isProtecting", at = @At("HEAD"), cancellable = true)
	private void akashic$protecting(Entity e, CallbackInfoReturnable<Boolean> cir) {
		if (Fracture.isFractured(e))
			cir.setReturnValue(false);
	}
}
