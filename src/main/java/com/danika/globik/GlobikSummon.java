package com.danika.globik;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Lets the mod's creator, DanielHorseGamer, summon GLOBIK with a key, even in a world somebody else hosts.
 * Whoever runs the world decides: <code>/gamerule globik:creator_summon</code>. It is off by default in GLOBIK and on by
 * default in Secret Surprise, which tells the host about it when the world opens.
 */
public final class GlobikSummon {
	/** DanielHorseGamer's account. Checked by id, because anybody can copy a name on an offline server. */
	static final Set<UUID> CREATORS = new HashSet<>(Set.of(UUID.fromString("270db466-c599-428a-923e-e138b608a77a")));

	private static final int COOLDOWN_TICKS = 60;
	private static final int MOST_AT_ONCE = 3;
	private static final Map<UUID, Integer> LAST_USE = new HashMap<>();

	private GlobikSummon() {
	}

	static void register() {
		ServerPlayNetworking.registerGlobalReceiver(GlobikPayloads.Summon.TYPE, (payload, context) -> summon(context.player()));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> tellHost(server, handler.player));
	}

	public static boolean isCreator(UUID id) {
		return CREATORS.contains(id);
	}

	/** @return the GLOBIK that appeared, or null */
	static GlobikEntity summon(ServerPlayer player) {
		if (!isCreator(player.getUUID())) {
			return null;
		}

		ServerLevel level = player.level();
		int now = level.getServer().getTickCount();

		if (!level.getGameRules().get(GlobikMod.CREATOR_SUMMON)) {
			return tell(player, "globik.summon.off");
		}

		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return tell(player, "globik.summon.peaceful");
		}

		if (now - LAST_USE.getOrDefault(player.getUUID(), -COOLDOWN_TICKS) < COOLDOWN_TICKS && now >= LAST_USE.getOrDefault(player.getUUID(), 0)) {
			return tell(player, "globik.summon.wait");
		}

		if (level.getEntitiesOfClass(GlobikEntity.class, player.getBoundingBox().inflate(160)).size() >= MOST_AT_ONCE) {
			return tell(player, "globik.summon.enough");
		}

		GlobikEntity globik = null;

		// Where the player is looking, if he fits there, otherwise somewhere close.
		if (player.pick(48, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
			BlockPos spot = hit.getBlockPos().relative(hit.getDirection());

			for (int up = 0; up < 3 && globik == null; up++) {
				if (GlobikSpawner.fits(level, spot.above(up), true)) {
					globik = GlobikSpawner.spawnAt(level, spot.above(up));
				}
			}
		}

		if (globik == null) {
			globik = GlobikSpawner.spawnAround(level, player, true);
		}

		if (globik == null) {
			return tell(player, "globik.summon.no_room");
		}

		LAST_USE.put(player.getUUID(), now);
		tell(player, "globik.summon.done");
		GlobikMod.LOGGER.info("{} summoned a secret mob at {}", player.getGameProfile().name(), globik.blockPosition());
		return globik;
	}

	/** Above the hotbar, only on that player's own screen. */
	private static GlobikEntity tell(ServerPlayer player, String key) {
		player.sendSystemMessage(Component.translatable(key), true);
		return null;
	}

	private static void tellHost(MinecraftServer server, ServerPlayer player) {
		if (GlobikMod.SECRET && server.isSingleplayerOwner(player.nameAndId()) && !isCreator(player.getUUID())) {
			player.sendSystemMessage(Component.translatable("globik.secret.host").withStyle(ChatFormatting.GRAY));
		}
	}
}
