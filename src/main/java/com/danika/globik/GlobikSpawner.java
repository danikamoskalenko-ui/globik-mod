package com.danika.globik;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Makes GLOBIK turn up when you least expect him: rarely, in snowy biomes, usually behind you, above or below ground. */
public final class GlobikSpawner {
	/** Biomes he can appear in, editable with a data pack. */
	public static final TagKey<Biome> SPAWN_BIOMES = TagKey.create(Registries.BIOME, GlobikMod.id("globik_spawns_in"));

	/** Once a minute each player in the snow has a 1 in 12 chance of a visit. */
	private static final int CHECK_EVERY = 1200;
	private static final int CHANCE = 12;
	private static final double ONE_PER_AREA = 160;

	private GlobikSpawner() {
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_EVERY != CHECK_EVERY / 2) {
			return;
		}

		for (ServerLevel level : server.getAllLevels()) {
			for (ServerPlayer player : level.players()) {
				if (!player.isSpectator() && level.getRandom().nextInt(CHANCE) == 0) {
					trySpawnNear(level, player);
				}
			}
		}
	}

	/** @return the GLOBIK that appeared, or null if this isn't a place or time for him */
	public static GlobikEntity trySpawnNear(ServerLevel level, ServerPlayer player) {
		if (level.getDifficulty() == Difficulty.PEACEFUL
				|| !level.getGameRules().get(GameRules.SPAWN_MOBS)
				|| !level.getGameRules().get(GameRules.SPAWN_MONSTERS)
				|| !level.getBiome(player.blockPosition()).is(SPAWN_BIOMES)
				|| !level.getEntitiesOfClass(GlobikEntity.class, player.getBoundingBox().inflate(ONE_PER_AREA)).isEmpty()) {
			return null;
		}

		return spawnAround(level, player, false);
	}

	/** Picks a spot he fits in near the player, preferably behind them. */
	static GlobikEntity spawnAround(ServerLevel level, ServerPlayer player, boolean anyBiome) {
		RandomSource random = level.getRandom();
		BlockPos at = player.blockPosition();
		boolean underground = at.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 6;

		for (int attempt = 0; attempt < 60; attempt++) {
			// Behind the player, give or take 100 degrees to either side.
			float angle = (player.getYRot() + 180 + (random.nextFloat() - 0.5f) * 200) * Mth.DEG_TO_RAD;
			double distance = (underground ? 12 : 20) + random.nextDouble() * 22;
			int x = Mth.floor(player.getX() - Mth.sin(angle) * distance);
			int z = Mth.floor(player.getZ() + Mth.cos(angle) * distance);

			if (!level.hasChunkAt(new BlockPos(x, at.getY(), z))) {
				continue;
			}

			BlockPos spot = underground
					? findFloor(level, new BlockPos(x, at.getY() + 8, z), 16, anyBiome)
					: new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);

			if (spot == null || !fits(level, spot, anyBiome)) {
				continue;
			}

			return spawnAt(level, spot);
		}

		return null;
	}

	static GlobikEntity spawnAt(ServerLevel level, BlockPos spot) {
		GlobikEntity globik = GlobikMod.GLOBIK.create(level, EntitySpawnReason.EVENT);

		if (globik != null) {
			globik.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
			level.addFreshEntity(globik);
		}

		return globik;
	}

	private static BlockPos findFloor(ServerLevel level, BlockPos from, int down, boolean anyBiome) {
		for (int i = 0; i < down; i++) {
			BlockPos pos = from.below(i);

			if (fits(level, pos, anyBiome)) {
				return pos;
			}
		}

		return null;
	}

	static boolean fits(ServerLevel level, BlockPos feet, boolean anyBiome) {
		if (!anyBiome && !level.getBiome(feet).is(SPAWN_BIOMES) || !level.isPositionEntityTicking(feet)
				|| !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) {
			return false;
		}

		AABB body = GlobikMod.GLOBIK.getSpawnAABB(feet.getX() + 0.5, feet.getY() + 0.13, feet.getZ() + 0.5);
		return level.noCollision(body) && !level.containsAnyLiquid(body);
	}
}
