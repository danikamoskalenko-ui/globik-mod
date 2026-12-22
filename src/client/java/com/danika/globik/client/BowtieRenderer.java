package com.danika.globik.client;

import com.danika.globik.BowtieEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public class BowtieRenderer extends MobRenderer<BowtieEntity, LivingEntityRenderState, BowtieRenderer.Model> {
	private static final float SIZE = 2.2f;

	public BowtieRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(GlobikClient.BOWTIE_LAYER)), 0.6f);
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	protected void scale(LivingEntityRenderState state, PoseStack pose) {
		pose.scale(SIZE, SIZE, SIZE);
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return GlobikRenderer.TEXTURE;
	}

	static class Model extends EntityModel<LivingEntityRenderState> {
		private final ModelPart bowtie;

		Model(ModelPart root) {
			super(root);
			this.bowtie = root.getChild("bowtie");
		}

		@Override
		public void setupAnim(LivingEntityRenderState state) {
			super.setupAnim(state);
			this.bowtie.yRot = state.ageInTicks * 0.9f;
		}
	}
}
