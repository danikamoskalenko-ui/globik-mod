package com.danika.globik.client;

import com.danika.globik.MiniGlobikEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** The same model as GLOBIK, at under a third of the size. */
public class MiniGlobikRenderer extends MobRenderer<MiniGlobikEntity, GlobikRenderState, GlobikModel> {
	private static final float SIZE = 0.3f;

	public MiniGlobikRenderer(EntityRendererProvider.Context context) {
		super(context, new GlobikModel(context.bakeLayer(GlobikClient.GLOBIK_LAYER)), 0.35f);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return GlobikRenderer.EYES;
			}
		});
	}

	@Override
	public GlobikRenderState createRenderState() {
		return new GlobikRenderState();
	}

	@Override
	public void extractRenderState(MiniGlobikEntity mini, GlobikRenderState state, float partialTick) {
		super.extractRenderState(mini, state, partialTick);
		state.mouth = mini.isAggressive() ? 0.6f : 0;
	}

	@Override
	protected void scale(GlobikRenderState state, PoseStack pose) {
		pose.scale(SIZE, SIZE, SIZE);
	}

	@Override
	public Identifier getTextureLocation(GlobikRenderState state) {
		return GlobikRenderer.TEXTURE;
	}
}
