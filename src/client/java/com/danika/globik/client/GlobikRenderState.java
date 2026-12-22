package com.danika.globik.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class GlobikRenderState extends LivingEntityRenderState {
	/** 0 is his normal face, 1 is mouth wide open. */
	public float mouth;
	/** 0 is GLOBIK, 1 is a marshmallow. */
	public float marshmallow;
	/** 1 at the moment the marshmallow lands. */
	public float squash;
	/** Blocks per tick, up is positive. */
	public float rising;
	public boolean bowtie = true;
}
