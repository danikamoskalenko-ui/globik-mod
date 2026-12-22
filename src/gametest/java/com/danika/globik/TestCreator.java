package com.danika.globik;

import net.fabricmc.api.ModInitializer;
import net.minecraft.client.Minecraft;

/** In the play-tests only, the test player counts as the creator, so the summon key can be tried out. */
public class TestCreator implements ModInitializer {
	@Override
	public void onInitialize() {
		GlobikSummon.CREATORS.add(Minecraft.getInstance().getUser().getProfileId());
	}
}
