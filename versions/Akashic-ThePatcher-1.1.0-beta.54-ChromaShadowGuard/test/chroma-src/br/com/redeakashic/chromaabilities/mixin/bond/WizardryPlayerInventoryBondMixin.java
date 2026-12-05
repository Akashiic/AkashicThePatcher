package br.com.redeakashic.chromaabilities.mixin.bond;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import br.com.redeakashic.chromaabilities.bond.PrismaticBond;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * Electroblob's Wizardry: a Telecinese num jogador (o petrificado, por exemplo) abre o inventário dele para quem
 * lançou. Os itens com Vínculo Prismático desse inventário não podem ser pegos, trocados nem jogados por outra pessoa.
 */
@Mixin(targets = "electroblob.wizardry.tileentity.ContainerPlayerInventory", remap = false)
public abstract class WizardryPlayerInventoryBondMixin extends Container {

	@Shadow @Final private EntityPlayer target;

	@Override
	public ItemStack func_75144_a(int index, int button, int mode, EntityPlayer clicker) {
		if (target != null && clicker != target && index >= 0 && index < field_75151_b.size()) {
			Object o = field_75151_b.get(index);
			if (o instanceof Slot && ((Slot) o).field_75224_c == target.field_71071_by) {
				ItemStack s = ((Slot) o).func_75211_c();
				if (PrismaticBond.isBonded(s))
					return null;
			}
		}
		return super.func_75144_a(index, button, mode, clicker);
	}
}
