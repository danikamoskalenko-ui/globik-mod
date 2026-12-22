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

		if (GlobikMod.SECRET) {
			this.powers();

			if (failures > 0) {
				throw new AssertionError(failures + " Secret Surprise checks failed");
			}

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
				hunter.setHealth(690);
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

		this.powers();
		this.stuckSpots();
		this.realTerrain();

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
					globik.setHealth(phase == 1 ? 1000 : 1000 - 100 * (phase - 1) - 1);
					globik.setPersistenceRequired();
					level.addFreshEntity(globik);
					globik.setTarget(player(s));
					return globik;
				});
				Vec3 start = walker.position();
				double before = this.server.computeOnServer(s -> (double) walker.distanceTo(player(s)));
				double closest = before;

				for (int i = 0; i < 200; i++) {
					this.context.waitTick();
					closest = Math.min(closest, this.server.computeOnServer(s -> (double) walker.distanceTo(player(s))));
				}

				this.context.takeScreenshot("terrain-" + run + "-phase-" + phase);
				check(closest < 10 || closest < before - 6, "hills, phase " + phase + ": closes in, " + before + " -> " + closest + " blocks, from " + start + " to " + walker.position());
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
		double[][] sides = {{-17.1, 4.2}, {10, -12}};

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

	private int count(Class<? extends net.minecraft.world.entity.Entity> type) {
		return this.server.computeOnServer(s -> s.overworld().getEntitiesOfClass(type, player(s).getBoundingBox().inflate(100)).size());
	}

	/** The special attacks and the creator's summon key. */
	private void powers() {
		try (TestSingleplayerContext world = this.context.worldBuilder().create()) {
			this.server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.y = this.server.computeOnServer(s -> player(s).blockPosition().getY());
			this.cmd("gamerule spawn_mobs false");
			this.cmd("difficulty normal");
			this.cmd("time set noon");
			this.cmd("effect give @a resistance infinite 4 true");
			this.clear();

			// F12
			boolean allowed = this.server.computeOnServer(s -> s.overworld().getGameRules().get(GlobikMod.CREATOR_SUMMON));
			check(allowed == GlobikMod.SECRET, "summoning is " + (allowed ? "on" : "off") + " by default in " + (GlobikMod.SECRET ? "Secret Surprise" : "GLOBIK"));

			GlobikEntity named = this.summon(0.5, 8, false);
			String shown = this.server.computeOnServer(s -> named.getDisplayName().getString());
			check(GlobikMod.SECRET ? shown.equals("???") : shown.equals("GLOBIK"), "his name shows as \"" + shown + "\" in " + (GlobikMod.SECRET ? "Secret Surprise" : "GLOBIK"));
			this.context.waitTicks(10);
			this.context.takeScreenshot("power-0-nameplate");
			this.clear();
			this.cmd("tp @a 0.5 " + this.y + " -10 0 10");
			this.cmd("gamerule globik:creator_summon false");
			this.context.waitTicks(5);
			this.pressF12();
			check(this.count(GlobikEntity.class) == 0, "F12 does nothing when the host has turned it off");
			this.cmd("gamerule globik:creator_summon true");
			this.pressF12();
			check(this.count(GlobikEntity.class) == 1, "F12 summons him for the creator, in " + (this.server.computeOnServer(s -> player(s).gameMode())) + " mode without a spawn egg");
			this.context.takeScreenshot("power-1-f12");
			this.pressF12();
			check(this.count(GlobikEntity.class) == 1, "F12 has to recharge");
			this.context.waitTicks(60);
			this.clear();
			this.server.runOnServer(s -> GlobikSummon.CREATORS.clear());
			this.pressF12();
			check(this.count(GlobikEntity.class) == 0, "the summon does nothing for anybody else");

			// GLOBIKs from version 1.0 keep their share of health
			this.cmd("summon globik:globik 0.5 " + this.y + " 8 {Health:300f,globik_phase:3,NoAI:1b}");
			this.context.waitTicks(3);
			float upgraded = this.server.computeOnServer(s -> s.overworld().getEntitiesOfClass(GlobikEntity.class, player(s).getBoundingBox().inflate(100)).get(0).getHealth());
			check(upgraded == 750, "a GLOBIK saved by version 1.0 with 300 of 400 health now has " + upgraded + " of 1000");
			this.clear();

			// Minis
			this.cmd("gamemode survival @a");
			this.cmd("tp @a 0.5 " + this.y + " -9 0 -5");
			GlobikEntity boss = this.summon(0.5, 3, true);
			this.server.runOnServer(s -> {
				boss.setHealth(690);
				boss.applyPhase(4);
				boss.setTarget(player(s));
				boss.startSpitting();
			});
			this.context.waitTicks(38);
			this.context.takeScreenshot("power-2-minis");
			this.context.waitTicks(15);
			int minis = this.count(MiniGlobikEntity.class);
			check(minis >= 3 && minis <= 10, "spits out mini-GLOBIKs: " + minis);
			this.context.waitTicks(30);
			this.context.takeScreenshot("power-3-minis-attack");

			// Feeding
			float before = this.server.computeOnServer(s -> {
				boss.setNoAi(true);
				boss.setHealth(500);
				net.minecraft.world.entity.monster.zombie.Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(), EntitySpawnReason.COMMAND);
				zombie.snapTo(boss.getX() + 3, boss.getY(), boss.getZ());
				s.overworld().addFreshEntity(zombie);
				zombie.hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(boss), 1000);
				return boss.getHealth();
			});
			check(before == 530, "a kill feeds him: 500 -> " + before + " health");

			// Minis go when he goes
			this.server.runOnServer(s -> boss.kill(s.overworld()));
			this.context.waitTicks(5);
			check(this.count(MiniGlobikEntity.class) == 0, "his minis pop when he dies");

			// Earthquake
			this.clear();
			this.cmd("tp @a 0.5 " + this.y + " -8 0 5");
			GlobikEntity shaker = this.summon(0.5, 0.5, true);
			this.server.runOnServer(s -> {
				shaker.setHealth(790);
				shaker.applyPhase(3);
				shaker.startQuake();
			});
			double top = 0;

			for (int i = 0; i < 45; i++) {
				this.context.waitTick();
				top = Math.max(top, this.context.computeOnClient(c -> c.player.getY()) - this.y);

				if (i == 24) {
					this.context.takeScreenshot("power-4-earthquake");
				}
			}

			check(top > 0.8, "the earthquake throws the player into the air: " + top + " blocks");

			// Bow tie
			this.clear();
			this.cmd("tp @a 0.5 " + this.y + " -14 0 -5");
			GlobikEntity thrower = this.summon(0.5, 0.5, true);
			this.server.runOnServer(s -> {
				thrower.setHealth(590);
				thrower.applyPhase(5);
				thrower.setTarget(player(s));
				thrower.throwBowtie(s.overworld(), player(s));
			});
			this.context.waitTicks(7);
			this.context.takeScreenshot("power-5-bowtie");
			check(this.count(BowtieEntity.class) == 1 && !thrower.hasBowtie(), "throws his bow tie");
			int back = 0;

			while (back++ < 150 && !this.server.computeOnServer(s -> thrower.hasBowtie())) {
				this.context.waitTick();
			}

			check(back < 140 && this.count(BowtieEntity.class) == 0, "the bow tie comes back after " + (back + 7) + " ticks");

			// Meteor
			this.clear();
			this.cmd("tp @a 0.5 " + this.y + " -14 0 -30");
			GlobikEntity meteor = this.summon(0.5, 0.5, true);
			this.server.runOnServer(s -> {
				meteor.setHealth(390);
				meteor.applyPhase(7);
				meteor.setTarget(player(s));
				meteor.setMarshmallow(s.overworld(), true);
			});
			double high = 0;
			boolean pictured = false;

			for (int i = 0; i < 175; i++) {
				this.context.waitTick();
				double now = this.server.computeOnServer(s -> meteor.getY()) - this.y;
				high = Math.max(high, now);

				if (now > 7 && !pictured) {
					pictured = true;
					this.context.takeScreenshot("power-6-meteor");
				}
			}

			check(high > 9, "marshmallow meteor goes " + high + " blocks up");
			this.context.takeScreenshot("power-7-after-meteor");
		}
	}

	private void pressF12() {
		this.context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F12);
		this.context.waitTicks(10);
	}
}
