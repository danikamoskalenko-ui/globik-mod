package com.danika.globik.client;

import com.danika.globik.GlobikMod;
import com.danika.globik.GlobikPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.phys.Vec3;

public class GlobikClient implements ClientModInitializer {
	static final ModelLayerLocation GLOBIK_LAYER = new ModelLayerLocation(GlobikMod.id("globik"), "main");

	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(GLOBIK_LAYER, GlobikGeometry::create);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GlobikMod.GLOBIK, GlobikRenderer::new);
		ClientTickEvents.END_CLIENT_TICK.register(client -> ScreenShake.tick());
		ClientPlayNetworking.registerGlobalReceiver(GlobikPayloads.Shake.TYPE, (payload, context) -> ScreenShake.add(payload.strength()));
		ClientPlayNetworking.registerGlobalReceiver(GlobikPayloads.Push.TYPE, (payload, context) ->
				context.player().addDeltaMovement(new Vec3(payload.x(), payload.y(), payload.z())));
	}
}
