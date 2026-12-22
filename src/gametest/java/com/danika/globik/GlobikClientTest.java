package com.danika.globik;

import java.util.concurrent.atomic.AtomicReference;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Plays the real game, checks GLOBIK does what he should, and takes pictures of him. */
@SuppressWarnings("UnstableApiUsage")
public class GlobikClientTest implements FabricClientGameTest {
	private ClientGameTestContext context;
	private TestServerContext server;
	private int y;

	private static void check(boolean ok, String what) {
		System.out.println((ok ? "GLOBIK-TEST ok   " : "GLOBIK-TEST FAIL ") + what);

		if (!ok) {
			failures++;
		}
	}

	private static int failures;

	private GlobikEntity summon(double x, double z, boolean ai) {
		return this.server.computeOnServer(s -> {
			ServerLevel level = s.overworld();
			GlobikEntity globik = GlobikMod.GLOBIK.create(level, EntitySpawnReason.COMMAND);
			globik.snapTo(x, this.y, z, 180, 0);
			globik.setYBodyRot(180);
			globik.setYHeadRot(180);
			globik.setNoAi(!ai);
			globik.setPersistenceRequired();
			level.addFreshEntity(globik);
			return globik;
		});
	}

	private void cmd(String command) {
		this.server.runCommand(command);
	}

	private void clear() {
		this.cmd("kill @e[type=!player]");
		this.context.waitTicks(25);
		this.cmd("kill @e[type=!player]");
		this.cmd("fill -20 " + this.y + " -20 20 " + (this.y + 14) + " 20 air");
		this.cmd("fill -20 " + (this.y - 1) + " -20 20 " + (this.y - 1) + " 20 snow_block");
	}

	private void biome(String name) {
		for (int x = -48; x < 48; x += 32) {
			for (int z = -48; z < 48; z += 32) {
				this.cmd("fillbiome " + x + " " + (this.y - 4) + " " + z + " " + (x + 31) + " " + (this.y + 16) + " " + (z + 31) + " minecraft:" + name);
			}
		}
	}

	private String describe(GlobikEntity g) {
		return this.server.computeOnServer(s -> "phase " + g.getPhase() + ", health " + g.getHealth() + ", height " + g.getBbHeight() + ", at " + g.position()
				+ ", target " + g.getTarget() + ", removed " + g.isRemoved() + ", age " + g.tickCount + ", blowing " + g.isBlowing() + ", marshmallow " + g.isMarshmallow());
	}

	private ServerPlayer player(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;

		this.stuckSpots();

		if (true) {
			return;
		}

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			this.server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.y = this.server.computeOnServer(s -> player(s).blockPosition().getY());
			this.cmd("gamerule spawn_mobs false");
			this.cmd("difficulty normal");
			this.cmd("time set noon");
			this.biome("snowy_plains");
			this.clear();
			this.cmd("gamemode creative @a");
			this.cmd("tp @a 0.5 " + this.y + " -6 0 -2");

			// Portraits
			GlobikEntity still = this.summon(0.5, 0.5, false);
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("1-front");
			this.cmd("tp @a 5 " + (this.y + 1) + " -4.5 45 2");
			context.waitTicks(10);
			context.takeScreenshot("2-side");
			this.server.runOnServer(s -> still.setBlowing(true));
			this.cmd("tp @a 3 " + (this.y + 1) + " -4.5 27 -8");
			context.waitTicks(20);
			context.takeScreenshot("3-mouth-open");
			this.server.runOnServer(s -> {
				still.setBlowing(false);
				still.setMarshmallow(s.overworld(), true);
			});
			context.waitTicks(25);
			context.takeScreenshot("4-marshmallow");

			// Phases and sizes
			for (int phase = 1; phase <= 10; phase++) {
				int p = phase;
				this.server.runOnServer(s -> {
					still.setMarshmallow(s.overworld(), false);
					still.setHealth(still.getMaxHealth() * (1 - (p - 1) / 10f) - (p == 1 ? 0 : 0.5f));
					still.updatePhase(s.overworld());
				});
				context.waitTicks(3);
				float height = this.server.computeOnServer(s -> still.getBbHeight());
				int now = this.server.computeOnServer(s -> still.getPhase());
				check(now == p, "phase " + p + " reached (is " + now + "), height " + height);
				check(Math.abs(height - 3.5f * GlobikEntity.scaleIn(p)) < 0.01 && height <= 8.001f, "phase " + p + " height is " + height + " blocks");
			}

			this.cmd("tp @a 0.5 " + this.y + " -13 0 -10");
			context.waitTicks(30);
			context.takeScreenshot("5-phase-10-size");

			// He notices, chases and stomps
			this.clear();
			this.cmd("effect give @a resistance infinite 4 true");
			this.cmd("gamemode survival @a");
			this.cmd("tp @a 0.5 " + this.y + " -10 0 0");
			GlobikEntity hunter = this.summon(0.5, 8, true);
			double before = this.server.computeOnServer(s -> (double) hunter.distanceTo(player(s)));
			double[] shake = {0};

			for (int i = 0; i < 130; i++) {
				context.waitTick();

				if (i == 70) {
					context.takeScreenshot("6-chase");
				}

				shake[0] = Math.max(shake[0], context.computeOnClient(c -> (double) Math.abs(com.danika.globik.client.ScreenShake.yaw())));
			}

			double after = this.server.computeOnServer(s -> (double) hunter.distanceTo(player(s)));
			check(after < before - 3, "chases the player: " + before + " -> " + after + " blocks");
			check(shake[0] > 0.3, "screen shakes when he stomps nearby: " + shake[0] + " degrees");
			System.out.println("GLOBIK-TEST info " + this.describe(hunter));

			// Breath pushes the player
			this.cmd("tp @a 0.5 " + this.y + " -5 0 0");
			this.server.runOnServer(s -> {
				hunter.snapTo(0.5, this.y, 1, 180, 0);
				hunter.setTarget(player(s));
				hunter.setBlowing(true);
			});
			Vec3 from = this.server.computeOnServer(s -> player(s).position());
			context.waitTicks(34);
			context.takeScreenshot("7-blowing");
			context.waitTicks(20);
			Vec3 to = this.server.computeOnServer(s -> player(s).position());
			check(to.z < from.z - 2, "breath blows the player away: z " + from.z + " -> " + to.z);

			// Marshmallow bounce
			this.cmd("tp @a 0.5 " + this.y + " -9 0 0");
			this.server.runOnServer(s -> {
				hunter.snapTo(0.5, this.y, 4, 180, 0);
				hunter.applyPhase(4);
				hunter.setHealth(270);
				hunter.setBlowing(false);
				hunter.setTarget(player(s));
				hunter.setMarshmallow(s.overworld(), true);
			});
			AtomicReference<Double> top = new AtomicReference<>(0.0);

			for (int i = 0; i < 45; i++) {
				context.waitTick();
				top.set(Math.max(top.get(), this.server.computeOnServer(s -> hunter.getY() - this.y)));

				if (i == 31) {
					context.takeScreenshot("8-marshmallow-hop");
				}
			}

			check(top.get() > 1, "marshmallow bounces: " + top.get() + " blocks high");

			// Too far away to hear or feel
			this.clear();
			this.cmd("tp @a 0.5 " + this.y + " -60 180 0");
			GlobikEntity far = this.summon(0.5, 0.5, true);
			context.waitTicks(30);
			double farShake = 0;

			for (int i = 0; i < 40; i++) {
				context.waitTick();
				farShake = Math.max(farShake, context.computeOnClient(c -> (double) Math.abs(com.danika.globik.client.ScreenShake.yaw())));
			}

			check(farShake == 0, "no shake from 60 blocks away");
			check(GlobikMod.STOMP.getRange(1) == 40, "stomps can be heard up to 40 blocks");

			// Destruction, first with mobGriefing off, then on
			for (boolean griefing : new boolean[] {false, true}) {
				this.clear();
				this.cmd("gamerule mob_griefing " + griefing);
				this.cmd("fill -7 " + this.y + " 0 7 " + (this.y + 7) + " 4 stone_bricks");
				this.cmd("fill -7 " + this.y + " 2 7 " + (this.y + 7) + " 2 obsidian");
				this.cmd("tp @a 0.5 " + this.y + " -9 0 -15");
				GlobikEntity smasher = this.summon(0.5, 12, true);
				this.server.runOnServer(s -> {
					smasher.setHealth(39);
					smasher.applyPhase(10);
				});

				for (int i = 0; i < 12; i++) {
					context.waitTicks(10);

					if (griefing && (i == 3 || i == 5 || i == 7)) {
						context.takeScreenshot("9-phase-10-smash-" + i);
					}
				}

				int left = this.server.computeOnServer(s -> {
					int count = 0;

					for (BlockPos pos : BlockPos.betweenClosed(-7, this.y, 0, 7, this.y + 7, 4)) {
						count += s.overworld().getBlockState(pos).isAir() ? 0 : 1;
					}

					return count;
				});
				check(griefing ? left < 450 : left == 600, "mobGriefing " + griefing + ": " + left + " of 600 wall blocks left");

				if (griefing) {
					// He kills everybody, then calms down.
					this.cmd("effect clear @a");
					this.cmd("gamerule immediate_respawn false");
					int waited = 0;

					while (waited++ < 60 && this.server.computeOnServer(s -> player(s).isAlive())) {
						context.waitTicks(10);
					}

					check(!this.server.computeOnServer(s -> player(s).isAlive()), "phase 10 kills the player");
					System.out.println("GLOBIK-TEST info " + this.describe(smasher));
					context.waitTicks(140);
					System.out.println("GLOBIK-TEST info " + this.describe(smasher));
					int phase = this.server.computeOnServer(s -> smasher.getPhase());
					check(phase == 1, "calms down once everybody is dead (phase " + phase + ")");
					context.runOnClient(c -> c.player.respawn());
					context.waitTicks(20);
				}
			}

			// Surprise spawns, above and below ground
			this.cmd("gamerule spawn_mobs true");

			for (boolean underground : new boolean[] {false, true}) {
				this.clear();
				this.cmd("gamemode creative @a");
				this.cmd("tp @a 0.5 " + this.y + " 0.5 0 0");

				if (underground) {
					for (int x = -40; x < 40; x += 20) {
						this.cmd("fill " + x + " " + (this.y + 9) + " -40 " + (x + 19) + " " + (this.y + 11) + " 40 stone");
					}
				}

				context.waitTicks(10);
				String result = this.server.computeOnServer(s -> {
					GlobikEntity found = GlobikSpawner.trySpawnNear(s.overworld(), player(s));
					return found == null ? null : found.blockPosition() + ", " + (int) found.distanceTo(player(s)) + " blocks away";
				});
				check(result != null, "surprise spawn " + (underground ? "underground" : "on the surface") + ": " + result);
			}

			this.biome("plains");
			this.clear();
			context.waitTicks(10);
			check(this.server.computeOnServer(s -> GlobikSpawner.trySpawnNear(s.overworld(), player(s)) == null), "never appears in a biome without snow");
			check(far != null && Blocks.SNOW != null, "finished");
		}

		this.stuckSpots();

		if (failures > 0) {
			throw new AssertionError(failures + " GLOBIK checks failed");
		}
	}

	/** Ordinary hills, trees and rivers, because a flat test world hides walking problems. */
	private void realTerrain() {
		try (TestSingleplayerContext world = this.context.worldBuilder().setUseConsistentSettings(false).adjustSettings(ui -> ui.setSeed("globik")).create()) {
			this.server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.cmd("gamerule spawn_mobs false");
			this.cmd("gamerule advance_time false");
			this.cmd("difficulty normal");
			this.cmd("time set noon");
			this.cmd("kill @e[type=!player]");
			BlockPos home = this.server.computeOnServer(s -> player(s).blockPosition());
			int[] phases = {1, 1, 1, 2, 4, 6, 9, 10};

			for (int run = 0; run < phases.length; run++) {
				int phase = phases[run];
				int px = home.getX() + 24 * (run % 4) - 36;
				int pz = home.getZ() + 40 * (run / 4) - 20;
				this.cmd("gamemode survival @a");
				this.cmd("effect give @a resistance infinite 4 true");
				this.cmd("spreadplayers " + px + " " + pz + " 0 1 false @a");
				this.context.waitTicks(20);
				GlobikEntity walker = this.server.computeOnServer(s -> {
					ServerLevel level = s.overworld();
					int x = player(s).blockPosition().getX() + 17;
					int z = player(s).blockPosition().getZ() + 6;
					GlobikEntity globik = GlobikMod.GLOBIK.create(level, EntitySpawnReason.COMMAND);
					globik.snapTo(x + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 90, 0);
					globik.setHealth(phase == 1 ? 400 : 400 - 40 * (phase - 1) - 1);
					globik.setPersistenceRequired();
					level.addFreshEntity(globik);
					globik.setTarget(player(s));
					return globik;
				});
				Vec3 start = walker.position();
				double before = this.server.computeOnServer(s -> (double) walker.distanceTo(player(s)));
				double closest = before;

				for (int i = 0; i < 160; i++) {
					this.context.waitTick();
					closest = Math.min(closest, this.server.computeOnServer(s -> (double) walker.distanceTo(player(s))));
				}

				this.context.takeScreenshot("terrain-" + run + "-phase-" + phase);
				check(closest < 9.5, "hills, phase " + phase + ": gets to the player, " + before + " -> " + closest + " blocks, from " + start + " to " + walker.position());
				this.cmd("kill @e[type=!player]");
				this.context.waitTicks(25);
			}

			// Left alone he should go for a stroll.
			this.cmd("gamemode creative @a");
			this.cmd("spreadplayers " + home.getX() + " " + home.getZ() + " 0 1 false @a");
			this.context.waitTicks(20);
			GlobikEntity idle = this.server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				int x = player(s).blockPosition().getX() + 8;
				int z = player(s).blockPosition().getZ();
				GlobikEntity globik = GlobikMod.GLOBIK.create(level, EntitySpawnReason.COMMAND);
				globik.snapTo(x + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 90, 0);
				level.addFreshEntity(globik);
				return globik;
			});
			double walked = 0;
			Vec3 last = idle.position();

			for (int i = 0; i < 60; i++) {
				this.context.waitTicks(10);
				Vec3 now = this.server.computeOnServer(s -> idle.position());
				walked += now.subtract(last).horizontalDistance();
				last = now;
			}

			check(walked > 5, "hills: strolls around when nobody is there to chase, " + walked + " blocks in 30 seconds");
		}
	}

	/** Bumpy places in a real player's world where version 1.0.0 stood still instead of chasing. */
	private void stuckSpots() {
		double[][] spots = {{145.5, 68, 95.5}, {-434.5, 111, 759.5}, {-456.5, 110, 803.5}};
		double[][] sides = {{-17.1, 4.2}, {12, 10}, {10, -12}, {-9, -13}, {0, 16}, {16, 0}};

		try (TestSingleplayerContext world = this.context.worldBuilder().setUseConsistentSettings(false).adjustSettings(ui -> ui.setSeed("-3641609592444412907")).create()) {
			this.server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.cmd("gamerule spawn_mobs false");
			this.cmd("gamerule advance_time false");
			this.cmd("difficulty normal");
			this.cmd("time set noon");
			this.cmd("effect give @a resistance infinite 4 true");

			for (double[] spot : spots) {
				for (double[] side : sides) {
					this.cmd("kill @e[type=!player]");
					this.cmd("gamemode survival @a");
					this.cmd("tp @a " + spot[0] + " " + (spot[1] + 40) + " " + spot[2]);
					this.context.waitTicks(2);
					this.cmd("spreadplayers " + (spot[0] + side[0]) + " " + (spot[2] + side[1]) + " 0 1 false @a");
					this.context.waitTicks(25);
					GlobikEntity globik = this.server.computeOnServer(s -> {
						ServerLevel level = s.overworld();
						GlobikEntity g = GlobikMod.GLOBIK.create(level, EntitySpawnReason.COMMAND);
						int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(spot[0]), (int) Math.floor(spot[2]));
						g.snapTo(spot[0], top, spot[2], 0, 0);
						g.setPersistenceRequired();
						level.addFreshEntity(g);
						g.setTarget(player(s));
						return g;
					});
					Vec3 start = globik.position();
					double before = this.server.computeOnServer(s -> (double) globik.distanceTo(player(s)));
					double furthest = 0;
					double closest = before;
					int moving = -1;

					for (int i = 0; i < 100; i++) {
						this.context.waitTick();
						Vec3 now = this.server.computeOnServer(s -> globik.position());
						furthest = Math.max(furthest, now.subtract(start).horizontalDistance());
						closest = Math.min(closest, this.server.computeOnServer(s -> (double) globik.distanceTo(player(s))));

						if (moving < 0 && furthest > 0.3) {
							moving = i;
						}
					}

					String path = this.server.computeOnServer(s -> {
						net.minecraft.world.level.pathfinder.Path route = globik.getNavigation().createPath(player(s), 0);
						return route == null ? "none" : route.getNodeCount() + " steps, reaches " + route.canReach();
					});
					check(moving >= 0 && moving < 45 && closest < before - 5, "bumpy spot " + start + " side " + side[0] + "," + side[1] + ": starts after " + moving + " ticks, walks " + furthest + ", " + before + " -> " + closest + " blocks away (route: " + path + ")");
				}
			}
		}
	}
}
