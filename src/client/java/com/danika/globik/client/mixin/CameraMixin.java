package com.danika.globik.client.mixin;

import com.danika.globik.client.ScreenShake;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float globik$shakeYaw(float yRot) {
		return yRot + ScreenShake.yaw();
	}

	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float globik$shakePitch(float xRot) {
		return xRot + ScreenShake.pitch();
	}
}
