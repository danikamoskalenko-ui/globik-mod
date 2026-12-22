package com.danika.globik.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** GLOBIK's boxes, 16 units per block. He stands 56 units (3.5 blocks) tall before scaling. */
final class GlobikGeometry {
	private GlobikGeometry() {
	}

	static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition globik = root.addOrReplaceChild("globik", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0f, 24f, 0f, 0f, 0f, 0f));
		globik.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(100, 95).addBox(-4f, -3f, -5f, 8f, 10f, 10f)
				.texOffs(450, 95).addBox(-4.5f, 7f, -6f, 9f, 3f, 12f),
				PartPose.offsetAndRotation(-7.5f, -10f, 0f, 0f, 0f, 0f));
		globik.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(136, 95).addBox(-4f, -3f, -5f, 8f, 10f, 10f)
				.texOffs(0, 117).addBox(-4.5f, 7f, -6f, 9f, 3f, 12f),
				PartPose.offsetAndRotation(7.5f, -10f, 0f, 0f, 0f, 0f));
		PartDefinition body = globik.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(208, 132).addBox(-5.5f, -28f, -3f, 11f, 2f, 6f)
				.texOffs(284, 152).addBox(-3.5f, -28f, -5f, 7f, 2f, 2f)
				.texOffs(302, 152).addBox(-3.5f, -28f, 3f, 7f, 2f, 2f)
				.texOffs(138, 117).addBox(-8f, -26f, -4.5f, 16f, 3f, 9f)
				.texOffs(356, 141).addBox(-5f, -26f, -6.5f, 10f, 3f, 2f)
				.texOffs(380, 141).addBox(-5f, -26f, 4.5f, 10f, 3f, 2f)
				.texOffs(188, 117).addBox(-10.5f, -23f, -5f, 21f, 2f, 10f)
				.texOffs(404, 141).addBox(-7.5f, -23f, -8f, 15f, 2f, 3f)
				.texOffs(440, 141).addBox(-7.5f, -23f, 5f, 15f, 2f, 3f)
				.texOffs(372, 95).addBox(-13f, -21f, -6.5f, 26f, 3f, 13f)
				.texOffs(320, 152).addBox(-9f, -21f, -9.5f, 18f, 3f, 1f)
				.texOffs(0, 147).addBox(-11f, -21f, -8.5f, 22f, 3f, 2f)
				.texOffs(48, 147).addBox(-11f, -21f, 6.5f, 22f, 3f, 2f)
				.texOffs(358, 152).addBox(-9f, -21f, 8.5f, 18f, 3f, 1f)
				.texOffs(198, 95).addBox(-15f, -18f, -7f, 30f, 4f, 14f)
				.texOffs(296, 132).addBox(-11f, -18f, -11f, 22f, 4f, 2f)
				.texOffs(344, 132).addBox(-13f, -18f, -9f, 26f, 4f, 2f)
				.texOffs(400, 132).addBox(-13f, -18f, 7f, 26f, 4f, 2f)
				.texOffs(456, 132).addBox(-11f, -18f, 9f, 22f, 4f, 2f)
				.texOffs(248, 66).addBox(-16f, -14f, -8f, 32f, 7f, 16f)
				.texOffs(378, 117).addBox(-12f, -14f, -12f, 24f, 7f, 2f)
				.texOffs(430, 117).addBox(-14f, -14f, -10f, 28f, 7f, 2f)
				.texOffs(0, 132).addBox(-14f, -14f, 8f, 28f, 7f, 2f)
				.texOffs(60, 132).addBox(-12f, -14f, 10f, 24f, 7f, 2f)
				.texOffs(286, 95).addBox(-14.5f, -7f, -7f, 29f, 3f, 14f)
				.texOffs(96, 147).addBox(-10.5f, -7f, -11f, 21f, 3f, 2f)
				.texOffs(142, 147).addBox(-12.5f, -7f, -9f, 25f, 3f, 2f)
				.texOffs(196, 147).addBox(-12.5f, -7f, 7f, 25f, 3f, 2f)
				.texOffs(250, 147).addBox(-10.5f, -7f, 9f, 21f, 3f, 2f)
				.texOffs(64, 117).addBox(-12.5f, -4f, -6f, 25f, 2f, 12f)
				.texOffs(264, 157).addBox(-8.5f, -4f, -9f, 17f, 2f, 1f)
				.texOffs(396, 152).addBox(-10.5f, -4f, -8f, 21f, 2f, 2f)
				.texOffs(442, 152).addBox(-10.5f, -4f, 6f, 21f, 2f, 2f)
				.texOffs(300, 157).addBox(-8.5f, -4f, 8f, 17f, 2f, 1f)
				.texOffs(298, 117).addBox(-10f, -2f, -4f, 20f, 2f, 8f)
				.texOffs(336, 157).addBox(-6f, -2f, -7f, 12f, 2f, 1f)
				.texOffs(0, 157).addBox(-8f, -2f, -6f, 16f, 2f, 2f)
				.texOffs(36, 157).addBox(-8f, -2f, 4f, 16f, 2f, 2f)
				.texOffs(362, 157).addBox(-6f, -2f, 6f, 12f, 2f, 1f),
				PartPose.offsetAndRotation(0f, -9f, 0f, 0f, 0f, 0f));
		body.addOrReplaceChild("neck", CubeListBuilder.create()
				.texOffs(242, 132).addBox(-2.5f, -2f, -2.5f, 5f, 3f, 5f),
				PartPose.offsetAndRotation(0f, -28f, -1f, 0f, 0f, 0f));
		body.addOrReplaceChild("bowtie", CubeListBuilder.create()
				.texOffs(0, 141).addBox(-1.5f, -1.5f, -1.8f, 3f, 3f, 3f)
				.texOffs(12, 141).addBox(-3.5f, -2f, -1.2f, 2f, 4f, 2f)
				.texOffs(354, 117).addBox(-6.5f, -3.5f, -1.5f, 3f, 7f, 3f)
				.texOffs(20, 141).addBox(1.5f, -2f, -1.2f, 2f, 4f, 2f)
				.texOffs(366, 117).addBox(3.5f, -3.5f, -1.5f, 3f, 7f, 3f),
				PartPose.offsetAndRotation(0f, -20f, -9.6f, -0.42f, 0f, 0f));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(172, 95).addBox(-4f, -15f, 0f, 8f, 15f, 5f)
				.texOffs(112, 132).addBox(-4f, -15f, -4f, 8f, 5f, 4f)
				.texOffs(136, 132).addBox(-3f, -17f, -3f, 6f, 2f, 7f)
				.texOffs(28, 141).addBox(-5f, -13.5f, -4.8f, 3f, 3f, 3f)
				.texOffs(40, 141).addBox(2f, -13.5f, -4.8f, 3f, 3f, 3f),
				PartPose.offsetAndRotation(0f, -30f, -1f, 0f, 0f, 0f));
		head.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(250, 117).addBox(-4f, 0f, -4f, 2f, 8f, 4f)
				.texOffs(262, 117).addBox(2f, 0f, -4f, 2f, 8f, 4f)
				.texOffs(52, 141).addBox(-4f, 8f, -4f, 8f, 2f, 4f)
				.texOffs(72, 157).addBox(-2f, 0f, -3.9f, 1f, 1f, 3f)
				.texOffs(80, 157).addBox(1f, 0f, -3.9f, 1f, 1f, 3f)
				.texOffs(162, 132).addBox(-2f, 0f, -1f, 4f, 8f, 1f),
				PartPose.offsetAndRotation(0f, -10f, 0f, 0f, 0f, 0f));
		PartDefinition marshmallow = root.addOrReplaceChild("marshmallow", CubeListBuilder.create()
				.texOffs(344, 66).addBox(-15f, -46f, -10f, 30f, 2f, 20f)
				.texOffs(88, 157).addBox(-10f, -46f, -15f, 20f, 2f, 2f)
				.texOffs(296, 147).addBox(-13f, -46f, -13f, 26f, 2f, 3f)
				.texOffs(354, 147).addBox(-13f, -46f, 10f, 26f, 2f, 3f)
				.texOffs(132, 157).addBox(-10f, -46f, 13f, 20f, 2f, 2f)
				.texOffs(0, 66).addBox(-18f, -44f, -13f, 36f, 3f, 26f)
				.texOffs(412, 147).addBox(-13f, -44f, -18f, 26f, 3f, 2f)
				.texOffs(76, 141).addBox(-16f, -44f, -16f, 32f, 3f, 3f)
				.texOffs(146, 141).addBox(-16f, -44f, 13f, 32f, 3f, 3f)
				.texOffs(0, 152).addBox(-13f, -44f, 16f, 26f, 3f, 2f)
				.texOffs(0, 0).addBox(-20f, -41f, -15f, 40f, 36f, 30f)
				.texOffs(296, 0).addBox(-15f, -41f, -20f, 30f, 36f, 2f)
				.texOffs(140, 0).addBox(-18f, -41f, -18f, 36f, 36f, 3f)
				.texOffs(218, 0).addBox(-18f, -41f, 15f, 36f, 36f, 3f)
				.texOffs(360, 0).addBox(-15f, -41f, 18f, 30f, 36f, 2f)
				.texOffs(124, 66).addBox(-18f, -5f, -13f, 36f, 3f, 26f)
				.texOffs(56, 152).addBox(-13f, -5f, -18f, 26f, 3f, 2f)
				.texOffs(216, 141).addBox(-16f, -5f, -16f, 32f, 3f, 3f)
				.texOffs(286, 141).addBox(-16f, -5f, 13f, 32f, 3f, 3f)
				.texOffs(112, 152).addBox(-13f, -5f, 16f, 26f, 3f, 2f)
				.texOffs(0, 95).addBox(-15f, -2f, -10f, 30f, 2f, 20f)
				.texOffs(176, 157).addBox(-10f, -2f, -15f, 20f, 2f, 2f)
				.texOffs(168, 152).addBox(-13f, -2f, -13f, 26f, 2f, 3f)
				.texOffs(226, 152).addBox(-13f, -2f, 10f, 26f, 2f, 3f)
				.texOffs(220, 157).addBox(-10f, -2f, 13f, 20f, 2f, 2f)
				.texOffs(172, 132).addBox(-12f, -40f, -22f, 6f, 6f, 3f)
				.texOffs(190, 132).addBox(6f, -40f, -22f, 6f, 6f, 3f)
				.texOffs(42, 117).addBox(-5f, -31f, -20.5f, 10f, 14f, 1f),
				PartPose.offsetAndRotation(0f, 24f, 0f, 0f, 0f, 0f));
		marshmallow.addOrReplaceChild("mm_bowtie", CubeListBuilder.create()
				.texOffs(282, 132).addBox(-2f, -2f, -2.4f, 4f, 4f, 3f)
				.texOffs(262, 132).addBox(-5f, -3f, -1.6f, 3f, 6f, 2f)
				.texOffs(274, 117).addBox(-9f, -5f, -2f, 4f, 10f, 2f)
				.texOffs(272, 132).addBox(2f, -3f, -1.6f, 3f, 6f, 2f)
				.texOffs(286, 117).addBox(5f, -5f, -2f, 4f, 10f, 2f),
				PartPose.offsetAndRotation(0f, -8f, -20f, 0f, 0f, 0f));
		return LayerDefinition.create(mesh, 512, 256);
	}

	/** Just the bow tie, for when he throws it. */
	static LayerDefinition createBowtie() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("bowtie", CubeListBuilder.create()
				.texOffs(0, 141).addBox(-1.5f, -1.5f, -1.8f, 3f, 3f, 3f)
				.texOffs(12, 141).addBox(-3.5f, -2f, -1.2f, 2f, 4f, 2f)
				.texOffs(354, 117).addBox(-6.5f, -3.5f, -1.5f, 3f, 7f, 3f)
				.texOffs(20, 141).addBox(1.5f, -2f, -1.2f, 2f, 4f, 2f)
				.texOffs(366, 117).addBox(3.5f, -3.5f, -1.5f, 3f, 7f, 3f),
				PartPose.offset(0, 20, 0));
		return LayerDefinition.create(mesh, 512, 256);
	}
}
