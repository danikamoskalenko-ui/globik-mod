package com.danika.globik.client;

import com.danika.globik.GlobikEntity;
import com.danika.globik.GlobikMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class GlobikRenderer extends MobRenderer<GlobikEntity, GlobikRenderState, GlobikModel> {
	static final Identifier TEXTURE = GlobikMod.id("textures/entity/globik.png");
	static final RenderType EYES = RenderTypes.eyes(GlobikMod.id("textures/entity/globik_eyes.png"));

	public GlobikRenderer(EntityRendererProvider.Context context) {
		super(context, new GlobikModel(context.bakeLayer(GlobikClient.GLOBIK_LAYER)), 1.1f);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES; // His red eyes glow in the dark.
			}
		});
	}

	@Override
	public GlobikRenderState createRenderState() {
		return new GlobikRenderState();
	}

	@Override
	public void extractRenderState(GlobikEntity globik, GlobikRenderState state, float partialTick) {
		super.extractRenderState(globik, state, partialTick);
		state.mouth = globik.mouthOpen(partialTick);
		state.marshmallow = globik.marshmallowAmount(partialTick);
		state.squash = globik.squashAmount(partialTick);
		state.bowtie = globik.hasBowtie();
		state.rising = (float) (globik.getY() - globik.yo);
	}

	@Override
	public Identifier getTextureLocation(GlobikRenderState state) {
		return TEXTURE;
	}
}
