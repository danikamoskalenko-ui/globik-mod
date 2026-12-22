package com.danika.globik.client;

import com.danika.globik.GlobikMod;
import com.danika.globik.GlobikPayloads;
import com.danika.globik.GlobikSummon;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public class GlobikClient implements ClientModInitializer {
	static final ModelLayerLocation GLOBIK_LAYER = new ModelLayerLocation(GlobikMod.id("globik"), "main");
	static final ModelLayerLocation BOWTIE_LAYER = new ModelLayerLocation(GlobikMod.id("bowtie"), "main");

	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(GLOBIK_LAYER, GlobikGeometry::create);
		ModelLayerRegistry.registerModelLayer(BOWTIE_LAYER, GlobikGeometry::createBowtie);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GlobikMod.GLOBIK, GlobikRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GlobikMod.MINI_GLOBIK, MiniGlobikRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GlobikMod.BOWTIE, BowtieRenderer::new);
		ClientTickEvents.END_CLIENT_TICK.register(client -> ScreenShake.tick());
		ClientPlayNetworking.registerGlobalReceiver(GlobikPayloads.Shake.TYPE, (payload, context) -> ScreenShake.add(payload.strength()));
		ClientPlayNetworking.registerGlobalReceiver(GlobikPayloads.Push.TYPE, (payload, context) ->
				context.player().addDeltaMovement(new Vec3(payload.x(), payload.y(), payload.z())));

		// Only the creator gets the key. Everybody else's F12 stays free.
		if (GlobikSummon.isCreator(Minecraft.getInstance().getUser().getProfileId())) {
			KeyMapping summon = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.globik.summon", InputConstants.KEY_F12, KeyMapping.Category.MISC));
			ClientTickEvents.END_CLIENT_TICK.register(client -> {
				while (summon.consumeClick()) {
					if (client.player != null && ClientPlayNetworking.canSend(GlobikPayloads.Summon.TYPE)) {
						ClientPlayNetworking.send(GlobikPayloads.Summon.INSTANCE);
					}
				}
			});
		}
	}
}
