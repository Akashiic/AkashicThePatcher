package br.com.redeakashic.chromaabilities.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import br.com.redeakashic.chromaabilities.AkashicConfig;
import cpw.mods.fml.relauncher.FMLLaunchHandler;

/**
 * Registra os mixins do addon pelo GTNHMixins (UniMixins), do mesmo jeito que o ChromatiFixes faz.
 * Mixins "late" são aplicados antes das classes dos mods (ChromatiCraft) serem carregadas.
 */
@LateMixin
public class AkashicLateMixins implements ILateMixinLoader {

	@Override
	public String getMixinConfig() {
		return "mixins.akashicchroma.late.json";
	}

	@Override
	public List<String> getMixins(Set<String> loadedMods) {
		List<String> list = new ArrayList<String>();
		list.add("ChromaResearchMixin");
		list.add("ChromaResearchManagerMixin");
		list.add("ChromaGuiHandlerMixin");
		list.add("SacrificeCapMixin");
		list.add("SacrificeAbilityLockMixin");
		list.add("pendant.ChargeOverflowMixin");
		list.add("pendant.PassiveDrainOverflowMixin");
		list.add("pendant.CrystalChargerPendantMixin");
		list.add("pendant.ChromaDescriptionsItemPageMixin");
		// Vínculo Prismático: roubos que não soltam o item no chão (os que soltam são pegos no BondEvents)
		if (loadedMods.contains("OreSpawn"))
			list.add("bond.PoliticianBondMixin");
		if (loadedMods.contains("wizardry"))
			list.add("bond.WizardryPlayerInventoryBondMixin");
		if (loadedMods.contains("am2pg"))
			list.add("bond.StealArmorBondMixin");
		if (loadedMods.contains("witchery"))
			list.add("bond.WitcheryErosionBondMixin");
		list.add("cmd.ProgressModifyCommandMixin");
		list.add("cmd.PlaceStructureCommandMixin");
		// Proteções específicas: só entram se o mod alvo estiver instalado.
		if (loadedMods.contains("wizardry")) {
			list.add("compat.wizardry.WizardryEventHandlerMixin");
			list.add("compat.wizardry.PossessionManagerMixin");
			list.add("compat.wizardry.DarkLockManagerMixin");
			list.add("compat.wizardry.EntityDeathEyeMixin");
			list.add("compat.wizardry.BanishMixin");
		}
		if (loadedMods.contains("am2pg"))
			list.add("compat.am2pg.EntityBloodVortexMixin");
		// Lumen EMP: defesas de outros mods que a Fratura Cromática desliga.
		if (loadedMods.contains("DraconicEvolution"))
			list.add("compat.emp.DraconicArmorMixin");
		if (loadedMods.contains("Avaritia")) {
			list.add("compat.emp.AvaritiaInfinityMixin");
			list.add("compat.emp.AvaritiaInfinityArmorMixin");
		}
		if (loadedMods.contains("Thaumcraft"))
			list.add("compat.emp.ThaumcraftRunicMixin");
		if (loadedMods.contains("mo"))
			list.add("compat.emp.MatterOverdriveShieldMixin");
		if (loadedMods.contains("powersuits"))
			list.add("compat.emp.PowerSuitsEnergyShieldMixin");
		if (loadedMods.contains("IC2")) {
			list.add("compat.energy.IC2HazmatMixin");
			list.add("compat.energy.IC2FallMixin");
			list.add("compat.emp.IC2ElectricArmorMixin");
			list.add("compat.emp.IC2QuantumFallMixin");
		}
		if (loadedMods.contains("am2pg"))
			list.add("compat.emp.PlaygroundDefenseMixin");
		if (loadedMods.contains("Botania")) {
			list.add("compat.botania.BotaniaLaurelMixin");
			list.add("compat.botania.BotaniaOdinRingMixin");
			list.add("compat.botania.BotaniaCloakMixin");
			list.add("compat.botania.BotaniaPixieMixin");
			list.add("compat.botania.BotaniaBaubleMixin");
			list.add("compat.botania.BotaniaHealMixin");
			list.add("compat.botania.BotaniaSoulCrossMixin");
		}
		if (loadedMods.contains("AdvancedBotany")) {
			list.add("compat.advbotany.NebulaArmorMixin");
			list.add("compat.advbotany.NebulaHelmMixin");
		}
		if (loadedMods.contains("AWWayofTime")) {
			list.add("compat.bloodmagic.BloodMagicHooksMixin");
			list.add("compat.bloodmagic.OmegaParadigmMixin");
			list.add("compat.bloodmagic.SigilAffinityMixin");
			list.add("compat.bloodmagic.SigilArmourMixin");
			list.add("compat.bloodmagic.LpArmorMixin");
		}
		if (loadedMods.contains("BloodArsenal")) {
			list.add("compat.bloodmagic.LifeArmorMixin");
			list.add("compat.bloodmagic.LifeArmorHealMixin");
		}
		if (loadedMods.contains("thaumrev"))
			list.add("compat.thaum.WardenicMixin");
		if (loadedMods.contains("ThaumicTinkerer")) {
			list.add("compat.thaum.SoulHeartMixin");
			list.add("compat.thaum.KamiHelmHealMixin");
			list.add("compat.thaum.KamiLegsHealMixin");
			list.add("compat.thaum.FocusHealMixin");
			list.add("compat.thaum.VampirismHealMixin");
		}
		if (loadedMods.contains("ThaumicExploration"))
			list.add("compat.thaum.ExplorationTaintMixin");
		if (loadedMods.contains("ForbiddenMagic"))
			list.add("compat.thaum.ForbiddenHurtMixin");
		if (loadedMods.contains("ThaumicHorizons")) {
			list.add("compat.thaum.HorizonsMobRunicMixin");
			list.add("compat.thaum.HorizonsPlayerHurtMixin");
			list.add("compat.thaum.HorizonsAttackMixin");
			list.add("compat.thaum.HorizonsRegenMixin");
		}
		if (loadedMods.contains("ForgottenRelics")) {
			list.add("compat.thaum.RelicsAttackMixin");
			list.add("compat.thaum.RelicsHurtMixin");
			list.add("compat.thaum.RelicsDeathMixin");
			list.add("compat.thaum.RelicsWornMixin");
			list.add("compat.thaum.ObeliskDrainerMixin");
		}
		if (loadedMods.contains("WitchingGadgets"))
			list.add("compat.thaum.PrimordialArmorMixin");
		if (loadedMods.contains("TaintedMagic"))
			list.add("compat.thaum.KatanaHealMixin");
		if (loadedMods.contains("industrialupgrade")) {
			list.add("compat.energy.IUEnergyArmorMixin");
			list.add("compat.energy.IUFallMixin");
		}
		if (loadedMods.contains("Mekanism"))
			list.add("compat.energy.MekanismGearMixin");
		if (loadedMods.contains("arsmagica2")) {
			list.add("compat.arsmagica.AM2HooksMixin");
			list.add("compat.arsmagica.AM2ArmorImbuementMixin");
			list.add("compat.arsmagica.AM2AffinityMixin");
			list.add("compat.arsmagica.AM2TemporalAnchorMixin");
			list.add("compat.arsmagica.AM2HealSpellMixin");
			list.add("compat.arsmagica.AM2LifeDrainMixin");
		}
		if (loadedMods.contains("am2pg")) {
			list.add("compat.arsmagica.PGSprinklerHealMixin");
			list.add("compat.arsmagica.PGTemporalGuardianMixin");
		}
		if (loadedMods.contains("xreliquary"))
			list.add("compat.misc.ReliquaryMixin");
		if (loadedMods.contains("TwilightForest"))
			list.add("compat.misc.TwilightCharmMixin");
		if (loadedMods.contains("etfuturum"))
			list.add("compat.misc.TotemMixin");
		if (loadedMods.contains("aether_legacy")) {
			list.add("compat.misc.AetherEventsMixin");
			list.add("compat.misc.AetherHurtMixin");
			list.add("compat.misc.AetherAbilityMixin");
		}
		if (loadedMods.contains("atum"))
			list.add("compat.misc.AnubisMercyMixin");
		if (loadedMods.contains("allthemodiumlegacy"))
			list.add("compat.misc.AllthemodiumMixin");
		if (loadedMods.contains("dimdoors"))
			list.add("compat.misc.DimDoorsLimboMixin");
		if (loadedMods.contains("InfernalMobs")) {
			list.add("compat.misc.InfernalDeathMixin");
			list.add("compat.misc.InfernalHurtMixin");
		}
		if (loadedMods.contains("TConstruct")) {
			list.add("compat.misc.TinkerDodgeMixin");
			list.add("compat.misc.TinkerBattlesignMixin");
			list.add("compat.misc.TinkerBattlesignHurtMixin");
		}
		if (loadedMods.contains("RotaryCraft")) {
			list.add("compat.misc.RotaryBedrockMixin");
			list.add("compat.misc.RotaryBedrockAttackMixin");
			list.add("compat.misc.RotaryArmorMixin");
		}
		if (loadedMods.contains("Eln"))
			list.add("compat.misc.ElnArmorMixin");
		if (loadedMods.contains("witchery")) {
			list.add("compat.witchery.WitcheryHurtMixin");
			list.add("compat.witchery.WitcheryAttackMixin");
			list.add("compat.witchery.WitcheryPoppetMixin");
			list.add("compat.witchery.WitcheryVampireDeathMixin");
			list.add("compat.witchery.WitcheryFamiliarMixin");
			list.add("compat.witchery.WitcheryLilithMixin");
		}
		if (loadedMods.contains("wizardry")) {
			list.add("compat.emp.WizardryShadowWardMixin");
			list.add("compat.emp.WizardryFractureMixin");
			list.add("compat.emp.WizardryForcefieldMixin");
			list.add("compat.emp.WizardryGhostMixin");
			list.add("compat.emp.WizardryPossessionMixin");
			list.add("compat.emp.WizardryHealSpellMixin");
			list.add("compat.emp.WizardryHealAuraMixin");
			list.add("compat.emp.WizardryCureEffectsMixin");
		}
		// Correções de bugs (cada uma com liga/desliga em config/akashic_chromatic_expansion.cfg).
		AkashicConfig.load();
		if (AkashicConfig.fixCastingTuningMismatch)
			list.add("fix.chromaticraft.CastingTableTuningMismatchFix");
		// Otimizações da família Reika.
		if (AkashicConfig.perfJarHashCache)
			list.add("perf.dragonapi.JarHashCacheMixin");
		if (AkashicConfig.perfSkipIdleBlockHooks) {
			list.add("perf.chromaticraft.CrystalNetworkerTrackMixin");
			list.add("perf.chromaticraft.BroadcasterAirCacheMixin");
			list.add("perf.chromaticraft.FakeSkyColumnMixin");
			if (loadedMods.contains("RotaryCraft"))
				list.add("perf.rotarycraft.EMPResetMixin");
		}
		if (FMLLaunchHandler.side().isClient()) {
			if (AkashicConfig.fixRepeaterRangeDisplay)
				list.add("fix.chromaticraft.RepeaterRangeDisplayFix");
			if (AkashicConfig.perfPylonParticles)
				list.add("perf.chromaticraft.PylonParticleCullMixin");
			list.add("client.GuiRitualMixin");
			list.add("client.GuiAbilityDescMixin");
			list.add("client.GuiNavigationMixin");
			list.add("client.GuiToolDescriptionItemPageMixin");
			list.add("client.GuiStructureFoundryMixin");
			list.add("client.GuiDescriptionScrollMixin");
			list.add("client.ReikaGuiMouseMixin");
			list.add("client.HandbookThemeMixin");
			list.add("client.ChromaOverlaysPieMixin");
			list.add("client.AbilityHotkeySlotsMixin");
			list.add("client.ChromaClientKeysMixin");
			list.add("client.ChromaFontPtBrMixin");
			list.add("client.ChromaDescriptionsLangMixin");
			if (loadedMods.contains("journeymap"))
				list.add("client.CutsceneHideJourneyMapMixin");
			if (loadedMods.contains("arsmagica2"))
				list.add("client.CutsceneHideAM2Mixin");
			if (loadedMods.contains("futura3d"))
				list.add("client.CutsceneHideFuturaItemMixin");
		}
		return list;
	}
}
