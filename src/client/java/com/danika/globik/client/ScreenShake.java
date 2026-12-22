package com.danika.globik.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Rattles the camera when GLOBIK stomps. */
public final class ScreenShake {
	private static final float MAX_DEGREES = 3.2f;
	private static float strength;
	private static float strengthO;

	private ScreenShake() {
	}

	static void add(float amount) {
		strength = Math.clamp(Math.max(strength, amount) + amount * 0.15f, 0, 1.3f);
	}

	static void tick() {
		strengthO = strength;
		strength = strength < 0.01f ? 0 : strength * 0.8f;
	}

	public static float yaw() {
		return offset(57, 0);
	}

	public static float pitch() {
		return offset(71, 1.7f);
	}

	private static float offset(float speed, float phase) {
		if (strengthO <= 0) {
			return 0;
		}

		Minecraft minecraft = Minecraft.getInstance();
		// Follows the "Distortion Effects" slider, so anyone who gets motion sick can turn it down.
		float wanted = strengthO * minecraft.options.screenEffectScale().get().floatValue();
		double time = System.nanoTime() / 1.0e9;
		return (float) (Math.sin(time * speed + phase) * 0.7 + Math.sin(time * speed * 1.7 + phase * 3) * 0.3) * wanted * MAX_DEGREES;
	}
}
