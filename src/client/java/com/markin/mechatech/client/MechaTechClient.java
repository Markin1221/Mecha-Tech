package com.markin.mechatech.client;

import com.markin.mechatech.client.screen.AlloySmelterScreen;
import com.markin.mechatech.client.screen.CalibrationCabinScreen;
import com.markin.mechatech.client.screen.CombustionGeneratorScreen;
import com.markin.mechatech.client.screen.MechanicalWorkbenchScreen;
import com.markin.mechatech.client.screen.PartForgeScreen;
import com.markin.mechatech.menu.ModMenus;

import com.markin.mechatech.client.render.ExoArmorModel;
import com.markin.mechatech.client.render.PartForgeRenderer;
import com.markin.mechatech.block.entity.ModBlockEntities;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import com.markin.mechatech.client.render.ExoArmorRenderer;
import com.markin.mechatech.items.ModItems;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.markin.mechatech.entity.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

public class MechaTechClient implements ClientModInitializer {
	private static boolean wasRiding;
	/** Botões de habilidade apertados (0 = direito, 1 = R): ao soltar, o tiro carregado sai. */
	private static final boolean[] HELD = new boolean[2];

	public static void ability(int slot) {
		HELD[slot] = true;
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.markin.mechatech.network.MechaActionPayload(slot));
	}
	private static net.minecraft.client.CameraType previousCamera;

	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.MECHANICAL_WORKBENCH, MechanicalWorkbenchScreen::new);
		MenuScreens.register(ModMenus.COMBUSTION_GENERATOR, CombustionGeneratorScreen::new);
		MenuScreens.register(ModMenus.ALLOY_SMELTER, AlloySmelterScreen::new);
		MenuScreens.register(ModMenus.CALIBRATION_CABIN, CalibrationCabinScreen::new);
		MenuScreens.register(ModMenus.PART_FORGE, PartForgeScreen::new);

		// Montadora + mecha
		BlockEntityRenderers.register(ModBlockEntities.MECHA_ASSEMBLER, com.markin.mechatech.client.render.MechaAssemblerRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(com.markin.mechatech.entity.ModEntities.MECHA,
			com.markin.mechatech.client.render.MechaEntityRenderer::new);
		for (var type : java.util.List.of(ModEntities.SCRAP_DRONE, ModEntities.PATROL_MECHA, ModEntities.INFERNAL_MECHA, ModEntities.ETHER_COLOSSUS,
			ModEntities.BOMB_CRAWLER, ModEntities.SIEGE_TANK, ModEntities.ETHER_WASP, ModEntities.REAPER)) {
			net.minecraft.client.renderer.entity.EntityRenderers.register(type, com.markin.mechatech.client.render.MechaEntityRenderer::new);
		}
		net.minecraft.client.renderer.entity.EntityRenderers.register(com.markin.mechatech.colossal.ColossalEntities.COLOSSAL, com.markin.mechatech.client.render.ColossalRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(com.markin.mechatech.colossal.ColossalEntities.PART, net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(ModEntities.MISSILE, com.markin.mechatech.client.render.MissileRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(ModEntities.INVASION, net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(ModEntities.WRECK, com.markin.mechatech.client.render.MechaWreckRenderer::new);
		net.minecraft.client.renderer.entity.EntityRenderers.register(ModEntities.PLASMA, com.markin.mechatech.client.render.PlasmaRenderer::new);
		com.markin.mechatech.client.fx.HitFx.register();
		KeyMapping.Category keys = KeyMapping.Category.register(com.markin.mechatech.MechaTech.id("mechatech"));
		KeyMapping second = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mechatech.second_ability", org.lwjgl.glfw.GLFW.GLFW_KEY_R, keys));
		KeyMapping seat = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mechatech.next_seat", org.lwjgl.glfw.GLFW.GLFW_KEY_V, keys));
		KeyMapping overdrive = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mechatech.overdrive", org.lwjgl.glfw.GLFW.GLFW_KEY_G, keys));
		MenuScreens.register(com.markin.mechatech.menu.ModMenus.MECHA_ASSEMBLER, com.markin.mechatech.client.screen.MechaAssemblerScreen::new);
		// Câmera em 3ª pessoa enquanto pilota o mecha
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			boolean riding = mc.player != null && mc.player.getVehicle() instanceof com.markin.mechatech.entity.MechaEntity;
			boolean inside = riding || ColossalHud.colossal() != null;
			if (inside && !wasRiding) {
				previousCamera = mc.options.getCameraType();
				mc.options.setCameraType(riding ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			} else if (!inside && wasRiding && previousCamera != null) {
				mc.options.setCameraType(previousCamera);
			}
			wasRiding = inside;
			MechaHud.tick();
			ColossalClient.tick(mc, seat, second);
			DismantleClient.tick(mc);
			// Tecla R = 2ª habilidade
			while (second.consumeClick()) if (riding) ability(1);
			for (int i = 0; i < 2; i++) {
				if (!HELD[i] || riding && mc.screen == null && (i == 0 ? mc.options.keyUse : second).isDown()) continue;
				HELD[i] = false;
				if (riding) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.markin.mechatech.network.MechaActionPayload(com.markin.mechatech.network.MechaActionPayload.RELEASE + i));
			}
			while (overdrive.consumeClick()) if (riding) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.markin.mechatech.network.MechaActionPayload(com.markin.mechatech.network.MechaActionPayload.OVERDRIVE));
			ExoClient.tick(mc);
		});
		// Painel do piloto (e esconde os corações de montaria do vanilla)
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(com.markin.mechatech.MechaTech.id("mecha_hud"), MechaHud::render);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(com.markin.mechatech.MechaTech.id("colossal_hud"), ColossalHud::render);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(com.markin.mechatech.MechaTech.id("dismantle_hud"), DismantleClient::render);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
			net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.MOUNT_HEALTH,
			old -> (g, dt) -> { if (MechaHud.mecha() == null && ColossalHud.colossal() == null) old.extractRenderState(g, dt); });

		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(com.markin.mechatech.MechaTech.id("exo_hud"), ExoClient::renderHud);

		// Animação da Forja de Peças
		BlockEntityRenderers.register(ModBlockEntities.PART_FORGE, PartForgeRenderer::new);

		// Exoesqueleto 3D
		ModelLayerRegistry.registerModelLayer(ExoArmorModel.LAYER, ExoArmorModel::createLayer);
		ArmorRenderer.register(ExoArmorRenderer::new,
			ModItems.EXO_HELMET, ModItems.EXO_CHESTPLATE, ModItems.EXO_LEGGINGS, ModItems.EXO_BOOTS);
	}
}
