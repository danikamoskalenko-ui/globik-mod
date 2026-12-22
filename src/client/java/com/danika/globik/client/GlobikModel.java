package com.danika.globik.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class GlobikModel extends EntityModel<GlobikRenderState> {
	private final ModelPart globik;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final ModelPart body;
	private final ModelPart neck;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart marshmallow;
	private final ModelPart bowtie;
	private final ModelPart marshmallowBowtie;

	public GlobikModel(ModelPart root) {
		super(root);
		this.globik = root.getChild("globik");
		this.rightLeg = this.globik.getChild("right_leg");
		this.leftLeg = this.globik.getChild("left_leg");
		this.body = this.globik.getChild("body");
		this.neck = this.body.getChild("neck");
		this.head = this.body.getChild("head");
		this.jaw = this.head.getChild("jaw");
		this.marshmallow = root.getChild("marshmallow");
		this.bowtie = this.body.getChild("bowtie");
		this.marshmallowBowtie = this.marshmallow.getChild("mm_bowtie");
	}

	@Override
	public void setupAnim(GlobikRenderState state) {
		super.setupAnim(state);
		float melt = Math.clamp(state.marshmallow, 0, 1);
		this.globik.visible = melt < 1;
		this.marshmallow.visible = melt > 0;
		this.bowtie.visible = state.bowtie;
		this.marshmallowBowtie.visible = state.bowtie;
		this.animateGlobik(state, 1 - melt);
		this.animateMarshmallow(state, melt);
	}

	private void animateGlobik(GlobikRenderState state, float size) {
		// Heavy waddle: big leg lifts, with the belly rolling over whichever foot is down.
		float amount = Math.min(state.walkAnimationSpeed * 1.4f, 1);
		float step = state.walkAnimationPos * 0.6662f / Math.max(state.scale, 1);
		float right = Mth.cos(step);
		float left = -right;
		this.rightLeg.xRot = right * 0.75f * amount;
		this.leftLeg.xRot = left * 0.75f * amount;
		this.rightLeg.y -= Math.max(0, -Mth.sin(step)) * 4 * amount;
		this.leftLeg.y -= Math.max(0, Mth.sin(step)) * 4 * amount;
		this.body.zRot = Mth.sin(step) * 0.09f * amount;
		this.body.y += Math.abs(Mth.sin(step)) * -1.2f * amount;

		float breath = Mth.sin(state.ageInTicks * 0.09f) * 0.012f;
		this.body.xScale = 1 + breath;
		this.body.zScale = 1 + breath;
		this.head.yRot = Math.clamp(state.yRot, -70, 70) * Mth.DEG_TO_RAD;
		this.head.xRot = Math.clamp(state.xRot, -35, 30) * Mth.DEG_TO_RAD;
		this.head.zRot = -this.body.zRot * 1.3f;

		// The mouth: neck stretches up, jaw drops to nearly twice its size, belly puffs out.
		float open = Mth.sin(Math.clamp(state.mouth, 0, 1) * Mth.HALF_PI);
		float shake = open * Mth.sin(state.ageInTicks * 2.4f) * 0.025f;
		this.jaw.xScale = 1 + 0.35f * open;
		this.jaw.yScale = 1 + 0.8f * open + shake;
		this.jaw.zScale = 1 + 0.35f * open;
		this.neck.yScale = 1 + 2.6f * open;
		this.neck.xScale = 1 + 0.2f * open;
		this.neck.zScale = 1 + 0.2f * open;
		this.head.y -= 6.5f * open;
		this.head.xRot = Mth.lerp(open, this.head.xRot, this.head.xRot * 0.4f);
		this.body.yScale = 1 - 0.16f * open;
		this.body.xScale += (0.08f + shake) * open;
		this.body.zScale += (0.08f + shake) * open;

		this.globik.xScale = this.globik.yScale = this.globik.zScale = Math.max(size, 0.01f);
	}

	private void animateMarshmallow(GlobikRenderState state, float size) {
		float stretch = Math.clamp(Math.abs(state.rising) * 0.28f, 0, 0.18f) - 0.42f * state.squash + Mth.sin(state.ageInTicks * 0.35f) * 0.015f;
		float grow = 1.18f * (size + Mth.sin(size * Mth.PI) * 0.12f);
		this.marshmallow.yScale = Math.max(grow * (1 + stretch), 0.01f);
		this.marshmallow.xScale = this.marshmallow.zScale = Math.max(grow * (1 - stretch * 0.55f), 0.01f);
	}
}
