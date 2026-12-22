package com.danika.globik;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * GLOBIK. He moves up a phase for every tenth of his health he loses, growing from 3.5 blocks to 8. Every phase makes him
 * bigger, faster and stronger, and most add something new:
 *
 * <pre>
 *  1  chases, stomps, blows you away     6  smashes wood and stone
 *  2  spits out mini-GLOBIKs             7  marshmallow meteor, slams leave craters
 *  3  earthquake rings, breaks blocks    8  smashes deepslate, iron and most other blocks
 *  4  giant marshmallow form             9  turns into a marshmallow far more often
 *  5  bow tie boomerang, longer breath  10  8 blocks tall, walks through anything until everyone is dead
 * </pre>
 */
public class GlobikEntity extends Monster {
	public static final int LAST_PHASE = 10;
	public static final float BASE_WIDTH = 1.95f;
	public static final float BASE_HEIGHT = 3.5f;
	public static final float MAX_HEIGHT = 8.0f;
	private static final double HEALTH = 1000;
	private static final double OLD_HEALTH = 400; // before version 1.1

	private static final int INHALE_TICKS = 16;
	private static final int MARSHMALLOW_TICKS = 180;
	private static final int BLOCKS_PER_SMASH = 220;
	private static final int MOST_MINIS = 10;

	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GlobikEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> BLOWING = SynchedEntityData.defineId(GlobikEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> BOWTIE_GONE = SynchedEntityData.defineId(GlobikEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> MARSHMALLOW = SynchedEntityData.defineId(GlobikEntity.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), barName(1), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);

	// Server side
	private double lastX;
	private double lastZ;
	private float strideLeft = 1;
	private int blowTicks;
	private int blowCooldown = 90;
	private int marshmallowTicks;
	private int marshmallowCooldown = 100;
	private int hopDelay;
	private int hops;
	private boolean meteor;
	private boolean spitting;
	private int quakeCooldown = 120;
	private int quakeWindup;
	private int bowtieCooldown = 100;
	private int shieldTicks;
	private final List<Quake> quakes = new ArrayList<>();
	private boolean hopping;
	private int alone;
	private boolean walking;
	private int stuckChecks;
	private Vec3 lastCheck = Vec3.ZERO;

	// Client side, eased every tick so the model never snaps
	private float mouth;
	private float mouthO;
	private float melt;
	private float meltO;
	private float squash;
	private float squashO;
	private boolean wasOnGround = true;

	public GlobikEntity(EntityType<? extends GlobikEntity> type, Level level) {
		super(type, level);
		this.xpReward = 120;
	}

	public static AttributeSupplier.Builder createGlobikAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, HEALTH)
				.add(Attributes.ARMOR, 12)
				.add(Attributes.ARMOR_TOUGHNESS, 6)
				.add(Attributes.MOVEMENT_SPEED, speedIn(1))
				.add(Attributes.ATTACK_DAMAGE, damageIn(1))
				.add(Attributes.FOLLOW_RANGE, 48)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.STEP_HEIGHT, 1.1);
	}

	private static Component barName(int phase) {
		return Component.translatable("globik.boss_bar", phase, LAST_PHASE);
	}

	private static double speedIn(int phase) {
		return 0.28 + 0.013 * (phase - 1);
	}

	private static double damageIn(int phase) {
		return 14 + 2.2 * (phase - 1);
	}

	/** 3.5 blocks tall in phase 1, exactly 8 in phase 10. */
	public static double scaleIn(int phase) {
		return Mth.lerp((phase - 1) / (double) (LAST_PHASE - 1), 1, MAX_HEIGHT / BASE_HEIGHT);
	}

	/** Toughest block he can break in each phase. */
	private static float smashStrength(int phase) {
		return phase >= 10 ? Float.MAX_VALUE : phase >= 8 ? 5 : phase >= 6 ? 2 : phase >= 3 ? 0.65f : -1;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new HuntGoal());
		this.goalSelector.addGoal(6, new WanderGoal());
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 1);
		builder.define(BLOWING, false);
		builder.define(MARSHMALLOW, false);
		builder.define(BOWTIE_GONE, false);
	}

	public int getPhase() {
		return this.entityData.get(PHASE);
	}

	public boolean isBlowing() {
		return this.entityData.get(BLOWING);
	}

	public boolean hasBowtie() {
		return !this.entityData.get(BOWTIE_GONE);
	}

	public boolean isMarshmallow() {
		return this.entityData.get(MARSHMALLOW);
	}

	// ---------------------------------------------------------------- phases

	void applyPhase(int phase) {
		this.entityData.set(PHASE, phase);
		this.getAttribute(Attributes.SCALE).setBaseValue(scaleIn(phase));
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speedIn(phase));
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damageIn(phase));
		this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1 + 0.1 * phase);
		this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(phase >= LAST_PHASE ? 128 : 48);
		this.bossBar.setName(barName(phase));
		this.bossBar.setColor(phase >= LAST_PHASE ? BossEvent.BossBarColor.RED : phase >= 5 ? BossEvent.BossBarColor.PINK : BossEvent.BossBarColor.WHITE);
		this.bossBar.setDarkenScreen(phase >= LAST_PHASE);
	}

	void updatePhase(ServerLevel level) {
		int earned = Math.clamp(1 + (int) ((1 - this.getHealth() / this.getMaxHealth()) * LAST_PHASE + 1.0e-4), 1, LAST_PHASE);

		if (earned > this.getPhase()) {
			this.applyPhase(earned);
			this.shieldTicks = 30; // Can't be hurt while he's changing.
			this.quakes.add(new Quake(this.position(), 7, 4));
			this.playGlobikSound(level, GlobikMod.ROAR, 1.15f - 0.05f * earned);
			this.shakeScreens(level, 40, 0.9f);
			level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 60, this.getBbWidth() * 0.5, this.getBbHeight() * 0.3, this.getBbWidth() * 0.5, 0.05);
			// Make room for his bigger body.
			this.smash(level, this.getBoundingBox().inflate(0.3, 0, 0.3), smashStrength(earned));
		}
	}

	/** Everyone is dead or gone, so he shrinks back down and goes for a walk. */
	private void calmDown(ServerLevel level) {
		this.setHealth(this.getMaxHealth());
		this.setBlowing(false);
		this.setMarshmallow(level, false);
		this.setTarget(null);
		this.applyPhase(1);
	}

	// ---------------------------------------------------------------- server brain

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		this.updatePhase(level);
		this.updateBossBar(level);
		this.updateTarget(level);
		this.stompIfStepped(level);
		this.tickQuakes(level);

		if (this.shieldTicks > 0) {
			this.shieldTicks--;
		}

		if (this.isMarshmallow()) {
			this.tickMarshmallow(level);
		} else {
			this.tickBlow(level);
			this.tickSpecials(level);

			if (!this.isBlowing() && this.quakeWindup == 0 && this.getPhase() >= 4 && this.getTarget() != null && --this.marshmallowCooldown <= 0) {
				this.setMarshmallow(level, true);
			}
		}

		this.checkProgress();

		if (this.tickCount % 4 == 0 && (this.getPhase() >= 3 || this.stuckChecks > 0) && this.getTarget() != null) {
			this.smashAhead(level);
		}
	}

	// ---------------------------------------------------------------- walking

	/**
	 * Heads straight for a spot. The game's route finding gives up on bumpy ground for anyone as wide as GLOBIK, so he
	 * mostly relies on this, his big steps, and barging through whatever is in the way.
	 */
	private void walkStraightTo(double x, double y, double z, double speed) {
		this.navigation.stop();
		this.getMoveControl().setWantedPosition(x, y, z, speed);
		this.walking = true;
	}

	/** Every second, checks that he's really getting somewhere when he is trying to walk. */
	private void checkProgress() {
		if (this.tickCount % 20 != 0) {
			return;
		}

		boolean moved = this.position().subtract(this.lastCheck).horizontalDistance() > 0.5;
		this.stuckChecks = this.walking && !moved ? this.stuckChecks + 1 : 0;
		this.lastCheck = this.position();
		this.walking = false;

		if (this.stuckChecks > 0 && this.onGround()) {
			this.getJumpControl().jump();
		}
	}

	/** Anything he may hurt: not himself, his minis or his bow tie, and nobody in creative or spectator mode. */
	static boolean isFairGame(Entity entity) {
		return entity instanceof LivingEntity living && isPrey(living)
				&& !(entity instanceof GlobikEntity) && !(entity instanceof MiniGlobikEntity) && !(entity instanceof BowtieEntity);
	}

	private static boolean isPrey(LivingEntity entity) {
		return entity.isAlive() && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	private void updateTarget(ServerLevel level) {
		LivingEntity target = this.getTarget();

		if (target != null && !isPrey(target)) {
			this.setTarget(null);
			target = null;
		}

		// In the last phase he always knows where everybody is.
		if (target == null && this.getPhase() >= LAST_PHASE) {
			ServerPlayer nearest = null;

			for (ServerPlayer player : level.players()) {
				if (isPrey(player) && player.distanceToSqr(this) < 128 * 128 && (nearest == null || player.distanceToSqr(this) < nearest.distanceToSqr(this))) {
					nearest = player;
				}
			}

			this.setTarget(nearest);
			target = nearest;
		}

		if (target != null || this.getPhase() == 1 && this.getHealth() >= this.getMaxHealth()) {
			this.alone = 0;
		} else if (++this.alone > (this.getPhase() >= LAST_PHASE ? 10 : 1200)) {
			this.alone = 0;
			this.calmDown(level);
		}
	}

	private void updateBossBar(ServerLevel level) {
		if (GlobikMod.SECRET) {
			return; // In Secret Surprise he's just there, with no boss bar to give him away.
		}

		this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());

		if (this.tickCount % 10 != 0) {
			return;
		}

		// Hidden until he has noticed someone, otherwise it would give away a GLOBIK sneaking up on you.
		boolean angry = this.getTarget() != null || this.getPhase() > 1;

		for (ServerPlayer player : List.copyOf(this.bossBar.getPlayers())) {
			if (!angry || player.level() != level || player.distanceToSqr(this) > 80 * 80) {
				this.bossBar.removePlayer(player);
			}
		}

		if (angry) {
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(this) < 64 * 64) {
					this.bossBar.addPlayer(player);
				}
			}
		}
	}

	// ---------------------------------------------------------------- stomping

	private void stompIfStepped(ServerLevel level) {
		double moved = Math.sqrt(Mth.square(this.getX() - this.lastX) + Mth.square(this.getZ() - this.lastZ));
		this.lastX = this.getX();
		this.lastZ = this.getZ();

		if (this.isMarshmallow() || !this.onGround() || moved > 3) {
			return;
		}

		this.strideLeft -= (float) moved;

		if (this.strideLeft <= 0) {
			this.strideLeft = 1.25f * this.getScale();
			this.stomp(level, 0.32f + 0.05f * this.getPhase());
		}
	}

	private void stomp(ServerLevel level, float strength) {
		this.playGlobikSound(level, GlobikMod.STOMP, 1.12f - 0.04f * this.getPhase() + this.random.nextFloat() * 0.08f);
		this.shakeScreens(level, 14 + 2 * this.getPhase(), strength);
		BlockState ground = level.getBlockState(this.getOnPos());

		if (!ground.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1, this.getZ(),
					10 + 4 * this.getPhase(), this.getBbWidth() * 0.4, 0.05, this.getBbWidth() * 0.4, 0.1);
		}
	}

	/** Full strength next to him, fading to nothing at the edge. */
	private void shakeScreens(ServerLevel level, double radius, float strength) {
		for (ServerPlayer player : level.players()) {
			double closeness = 1 - player.distanceTo(this) / radius;

			if (closeness > 0 && ServerPlayNetworking.canSend(player, GlobikPayloads.Shake.TYPE)) {
				ServerPlayNetworking.send(player, new GlobikPayloads.Shake((float) (strength * closeness)));
			}
		}
	}

	private void playGlobikSound(ServerLevel level, SoundEvent sound, float pitch) {
		level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, 1, pitch);
	}

	// ---------------------------------------------------------------- blowing

	void setBlowing(boolean blowing) {
		this.entityData.set(BLOWING, blowing);
		this.blowTicks = 0;
		this.spitting = false;
		this.blowCooldown = 150 - 9 * this.getPhase();
	}

	void startSpitting() {
		this.setBlowing(true);
		this.spitting = true;
	}

	void startQuake() {
		this.quakeWindup = 1;
		this.setDeltaMovement(this.getDeltaMovement().x, 0.55, this.getDeltaMovement().z);
		this.needsSync = true;
	}

	private double blowRange() {
		return 11 + this.getPhase();
	}

	private void tickBlow(ServerLevel level) {
		LivingEntity target = this.getTarget();

		if (!this.isBlowing()) {
			if (--this.blowCooldown <= 0 && target != null && this.onGround()
					&& this.distanceTo(target) > this.getBbWidth() * 0.5 + 1 && this.distanceTo(target) < this.blowRange() * 0.7 // close enough that it really throws you
					&& this.hasLineOfSight(target)) {
				if (this.getPhase() >= 2 && this.random.nextFloat() < 0.45f && this.minisNearby(level) + 2 <= MOST_MINIS) {
					this.startSpitting();
				} else {
					this.setBlowing(true);
				}
			}

			return;
		}

		int length = this.spitting ? 6 * Math.min(2 + this.getPhase() / 2, 6) : this.getPhase() >= 5 ? 64 : 44;
		this.blowTicks++;

		if (target != null) {
			this.lookAt(target, 12, 30);
			this.yBodyRot = this.getYRot();
		}

		if (this.blowTicks == INHALE_TICKS - 4 && !this.spitting) {
			this.playGlobikSound(level, GlobikMod.BLOW, 1.1f - 0.03f * this.getPhase());
		}

		if (this.blowTicks > INHALE_TICKS) {
			if (!this.spitting) {
				this.blow(level, target);
			} else if ((this.blowTicks - INHALE_TICKS) % 6 == 1) {
				this.spitMini(level, target);
			}
		}

		if (this.blowTicks >= INHALE_TICKS + length || target == null && this.blowTicks > INHALE_TICKS) {
			this.setBlowing(false);
		}
	}

	private void blow(ServerLevel level, LivingEntity target) {
		float scale = this.getScale();
		Vec3 forward = Vec3.directionFromRotation(0, this.getYRot());
		Vec3 mouthPos = this.position().add(0, 2.55 * scale, 0).add(forward.scale(0.7 * scale));
		Vec3 aim = target == null ? forward : target.getBoundingBox().getCenter().subtract(mouthPos).normalize();
		double range = this.blowRange();

		for (int i = 0; i < 5; i++) {
			Vec3 way = aim.add((this.random.nextDouble() - 0.5) * 0.45, (this.random.nextDouble() - 0.5) * 0.45, (this.random.nextDouble() - 0.5) * 0.45);
			level.sendParticles(i == 0 && this.blowTicks % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, mouthPos.x, mouthPos.y, mouthPos.z, 0, way.x, way.y, way.z, 0.9);
		}

		double power = 0.09 + 0.014 * this.getPhase();

		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range), v -> isFairGame(v) && !v.isSpectator())) {
			Vec3 to = victim.getBoundingBox().getCenter().subtract(mouthPos);
			double distance = to.length();

			if (distance > range || distance > 2 && to.normalize().dot(aim) < 0.82 || !this.hasLineOfSight(victim)) {
				continue;
			}

			double strength = power * (1 - 0.5 * distance / range);
			this.shove(victim, aim.x * strength, 0.02 + Math.max(0, aim.y) * strength, aim.z * strength);

			if (this.blowTicks % 12 == 0 && isPrey(victim)) {
				victim.hurtServer(level, this.damageSources().freeze(), 2 + this.getPhase() * 0.5f);
			}
		}
	}

	static void shove(Entity victim, double x, double y, double z) {
		if (victim instanceof ServerPlayer player) {
			if (!player.getAbilities().flying && ServerPlayNetworking.canSend(player, GlobikPayloads.Push.TYPE)) {
				ServerPlayNetworking.send(player, new GlobikPayloads.Push((float) x, (float) y, (float) z));
			}
		} else if (isFairGame(victim)) {
			victim.push(x, y, z);
		}
	}

	private int minisNearby(ServerLevel level) {
		return level.getEntitiesOfClass(MiniGlobikEntity.class, this.getBoundingBox().inflate(48)).size();
	}

	/** Fires a mini-GLOBIK out of his mouth at the target. */
	private void spitMini(ServerLevel level, LivingEntity target) {
		MiniGlobikEntity mini = GlobikMod.MINI_GLOBIK.create(level, EntitySpawnReason.REINFORCEMENT);

		if (mini == null || this.minisNearby(level) >= MOST_MINIS) {
			return;
		}

		float scale = this.getScale();
		Vec3 forward = Vec3.directionFromRotation(0, this.getYRot());
		Vec3 mouthPos = this.position().add(0, 2.3 * scale, 0).add(forward.scale(0.9 * scale));
		Vec3 to = target == null ? forward.scale(6) : target.position().subtract(mouthPos);
		double distance = Math.min(to.horizontalDistance(), 16);
		Vec3 aim = to.multiply(1, 0, 1).normalize().yRot((this.random.nextFloat() - 0.5f) * 0.6f).scale(0.12 + distance * 0.06);
		mini.snapTo(mouthPos.x, mouthPos.y, mouthPos.z, this.getYRot(), 0);
		mini.setDeltaMovement(aim.x, 0.3, aim.z);
		mini.setTarget(target);
		level.addFreshEntity(mini);
		level.sendParticles(ParticleTypes.CLOUD, mouthPos.x, mouthPos.y, mouthPos.z, 6, 0.2, 0.2, 0.2, 0.05);
		this.playGlobikSound(level, GlobikMod.SQUISH, 1.4f);
	}

	// ---------------------------------------------------------------- earthquakes and the bow tie

	private void tickSpecials(ServerLevel level) {
		LivingEntity target = this.getTarget();

		if (this.quakeWindup > 0) {
			// He hops up, and the ring starts when he lands.
			if (++this.quakeWindup > 4 && this.onGround() || this.quakeWindup > 40) {
				this.quakeWindup = 0;
				this.stomp(level, 0.8f + 0.05f * this.getPhase());
				this.quakes.add(new Quake(this.position(), 9 + this.getPhase(), 7 + this.getPhase()));
			}

			return;
		}

		if (this.quakeCooldown > 0) {
			this.quakeCooldown--;
		}

		if (this.bowtieCooldown > 0) {
			this.bowtieCooldown--;
		}

		if (target == null || this.isBlowing() || !this.onGround()) {
			return;
		}

		double distance = this.distanceTo(target);

		if (this.getPhase() >= 3 && this.quakeCooldown == 0 && distance < 9 + this.getPhase()) {
			this.quakeCooldown = 200 - 10 * this.getPhase();
			this.startQuake();
		} else if (this.getPhase() >= 5 && this.bowtieCooldown == 0 && this.hasBowtie() && distance > 5 && distance < 28) {
			this.throwBowtie(level, target);
		}
	}

	void throwBowtie(ServerLevel level, LivingEntity target) {
		BowtieEntity bowtie = GlobikMod.BOWTIE.create(level, EntitySpawnReason.MOB_SUMMONED);

		if (bowtie == null) {
			return;
		}

		Vec3 from = this.position().add(0, this.getBbHeight() * 0.55, 0);
		bowtie.snapTo(from.x, from.y, from.z, 0, 0);
		bowtie.launch(this, target.getBoundingBox().getCenter().subtract(from).normalize(), 9 + 1.2f * this.getPhase());
		level.addFreshEntity(bowtie);
		this.entityData.set(BOWTIE_GONE, true);
		this.bowtieCooldown = 220 - 10 * this.getPhase();
		this.playGlobikSound(level, GlobikMod.WHOOSH, 0.7f);
	}

	void catchBowtie() {
		this.entityData.set(BOWTIE_GONE, false);
	}

	/** A ring of cracking ground that rolls outwards. Jump over it, or be thrown into the air. */
	private static final class Quake {
		private final Vec3 centre;
		private final double reach;
		private final float damage;
		private final Set<UUID> hit = new HashSet<>();
		private double radius = 1;

		private Quake(Vec3 centre, double reach, float damage) {
			this.centre = centre;
			this.reach = reach;
			this.damage = damage;
		}
	}

	private void tickQuakes(ServerLevel level) {
		this.quakes.removeIf(quake -> quake.radius > quake.reach);

		for (Quake quake : this.quakes) {
			quake.radius += 0.6;
			int points = Math.min((int) (quake.radius * 5), 60);

			for (int i = 0; i < points; i++) {
				double angle = Math.PI * 2 * i / points;
				double x = quake.centre.x + Math.cos(angle) * quake.radius;
				double z = quake.centre.z + Math.sin(angle) * quake.radius;
				BlockPos.MutableBlockPos pos = BlockPos.containing(x, quake.centre.y + 1, z).mutable();

				for (int down = 0; down < 4 && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); down++) {
					pos.move(0, -1, 0);
				}

				BlockState ground = level.getBlockState(pos);

				if (!ground.isAir()) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, pos.getY() + 1.1, z, 2, 0.1, 0.2, 0.1, 0.15);
				}
			}

			AABB area = new AABB(quake.centre, quake.centre).inflate(quake.radius + 1, 2.5, quake.radius + 1);

			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, GlobikEntity::isFairGame)) {
				Vec3 away = victim.position().subtract(quake.centre);

				if (victim.onGround() && Math.abs(away.horizontalDistance() - quake.radius) < 0.8 && quake.hit.add(victim.getUUID())) {
					victim.hurtServer(level, this.damageSources().mobAttack(this), quake.damage);
					Vec3 push = away.multiply(1, 0, 1).normalize().scale(0.35);
					shove(victim, push.x, 0.75, push.z);
				}
			}
		}
	}

	// ---------------------------------------------------------------- marshmallow form

	void setMarshmallow(ServerLevel level, boolean marshmallow) {
		if (marshmallow == this.isMarshmallow()) {
			return;
		}

		this.entityData.set(MARSHMALLOW, marshmallow);
		this.marshmallowTicks = 0;
		this.hopping = false;
		this.meteor = false;
		this.hops = 0;
		this.quakeWindup = 0;
		this.hopDelay = 20;
		this.marshmallowCooldown = this.getPhase() >= 9 ? 160 : 420;
		this.navigation.stop();
		this.playGlobikSound(level, GlobikMod.SQUISH, 0.8f);
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(0.5), this.getZ(), 50, this.getBbWidth() * 0.5, this.getBbHeight() * 0.3, this.getBbWidth() * 0.5, 0.08);
	}

	/** Bounces after you and flattens whatever he lands on. */
	private void tickMarshmallow(ServerLevel level) {
		this.marshmallowTicks++;

		if (this.hopping) {
			LivingEntity below = this.getTarget();

			if (this.onGround()) {
				this.hopping = false;
				this.hopDelay = this.meteor ? 22 : 9;
				this.slam(level, this.meteor ? 1.7f : 1);
				this.meteor = false;
			} else if (this.meteor && below != null) {
				// Steers towards you on the way down, so keep running.
				Vec3 to = below.position().subtract(this.position()).multiply(1, 0, 1);
				Vec3 now = this.getDeltaMovement();
				Vec3 steer = to.scale(0.05);
				this.setDeltaMovement(now.x * 0.85 + Math.clamp(steer.x, -0.35, 0.35), now.y, now.z * 0.85 + Math.clamp(steer.z, -0.35, 0.35));
				this.needsSync = true;
			}

			return;
		}

		LivingEntity target = this.getTarget();

		if (this.marshmallowTicks > MARSHMALLOW_TICKS || target == null) {
			this.setMarshmallow(level, false);
			return;
		}

		this.lookAt(target, 40, 30);

		if (this.onGround() && --this.hopDelay <= 0) {
			Vec3 to = target.position().subtract(this.position()).multiply(1, 0, 1);
			double reach = Math.min(to.length() * 0.075, 0.55 + 0.03 * this.getPhase());
			Vec3 jump = to.lengthSqr() < 0.01 ? Vec3.ZERO : to.normalize().scale(reach);
			// From phase 7 every third hop goes sky-high.
			this.meteor = ++this.hops % 3 == 0 && this.getPhase() >= 7 && level.canSeeSky(this.blockPosition());
			this.setDeltaMovement(jump.x, this.meteor ? 1.75 : 0.72 + 0.02 * this.getPhase(), jump.z);
			this.needsSync = true;
			this.hopping = true;
			this.setOnGround(false);
			this.playGlobikSound(level, GlobikMod.SQUISH, 1.05f);
		}
	}

	private void slam(ServerLevel level, float power) {
		float scale = this.getScale();
		double radius = (2.5 + 1.6 * scale) * power;
		this.stomp(level, 0.7f + 0.06f * this.getPhase());
		this.playGlobikSound(level, GlobikMod.SQUISH, 0.7f);
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.2, this.getZ(), 40, radius * 0.5, 0.1, radius * 0.5, 0.12);

		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(radius, 1, radius), GlobikEntity::isFairGame)) {
			double closeness = 1 - victim.distanceTo(this) / (radius + this.getBbWidth());

			if (closeness > 0) {
				victim.hurtServer(level, this.damageSources().mobAttack(this), (float) (damageIn(this.getPhase()) * power * (0.5 + 0.6 * closeness)));
				Vec3 away = victim.position().subtract(this.position()).multiply(1, 0, 1).normalize().scale(0.5 + 0.5 * closeness);
				this.shove(victim, away.x, 0.45, away.z);
			}
		}

		if (this.getPhase() >= 7) {
			AABB crater = this.getBoundingBox().inflate(0.8 * power, 0, 0.8 * power);
			this.smash(level, new AABB(crater.minX, this.getY() - (power > 1 ? 2 : 1), crater.minZ, crater.maxX, this.getY() + 1, crater.maxZ), smashStrength(this.getPhase()));
		}
	}

	// ---------------------------------------------------------------- smashing

	private void smashAhead(ServerLevel level) {
		int phase = this.getPhase();
		// Stuck behind something? He barges through it, even in the early phases.
		float strength = Math.max(smashStrength(phase), this.stuckChecks >= 3 ? 2 : this.stuckChecks > 0 ? 0.65f : -1);
		Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot()).scale(phase >= LAST_PHASE ? 1.6 : 0.9);
		AABB body = this.getBoundingBox().inflate(phase >= LAST_PHASE ? 0.7 : 0.35, 0, phase >= LAST_PHASE ? 0.7 : 0.35).expandTowards(ahead.x, 0, ahead.z);
		LivingEntity target = this.getTarget();
		double bottom = this.getY();

		if (phase < LAST_PHASE && this.stuckChecks < 2) {
			bottom += 1; // He just steps over anything lower.
		} else if (phase >= LAST_PHASE && target != null && this.onGround() && target.getY() < this.getY() - 1.5 && target.position().subtract(this.position()).horizontalDistance() < this.getBbWidth() + 4) {
			bottom -= 1; // No hiding in a hole: he digs down to you.
		}

		this.smash(level, new AABB(body.minX, bottom, body.minZ, body.maxX, body.maxY, body.maxZ), strength);
	}

	/** Obeys the mobGriefing game rule, so worlds can switch his destruction off. */
	private void smash(ServerLevel level, AABB area, float strength) {
		if (strength < 0 || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return;
		}

		int broken = 0;

		for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(area.minX), Mth.floor(area.minY + 0.01), Mth.floor(area.minZ), Mth.floor(area.maxX), Mth.floor(area.maxY), Mth.floor(area.maxZ))) {
			BlockState state = level.getBlockState(pos);

			if (!canSmash(level, pos, state, strength)) {
				continue;
			}

			if (broken % 16 == 0) {
				level.destroyBlock(pos, false, this); // with the breaking sound and particles
			} else {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
			}

			if (++broken >= BLOCKS_PER_SMASH) {
				return;
			}
		}
	}

	private static boolean canSmash(ServerLevel level, BlockPos pos, BlockState state, float strength) {
		if (state.isAir() || state.liquid() || state.is(BlockTags.WITHER_IMMUNE)) {
			return false;
		}

		float hardness = state.getDestroySpeed(level, pos);
		return hardness >= 0 && hardness <= strength;
	}

	// ---------------------------------------------------------------- getting hurt

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (this.shieldTicks > 0 || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FREEZE)) {
				return false;
			}

			if (this.isMarshmallow()) {
				amount *= 0.5f; // Soft and squishy.
			}

			// One hit can't skip a whole phase.
			amount = Math.min(amount, this.getMaxHealth() / LAST_PHASE);
		}

		return super.hurtServer(level, source, amount);
	}

	/** Every kill feeds him. It doesn't take him back a phase. */
	@Override
	public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
		this.heal(this.getMaxHealth() * 0.03f);
		return super.killedEntity(level, victim, source);
	}

	/** His minis can't live without him. */
	@Override
	public void die(DamageSource source) {
		super.die(source);

		if (this.level() instanceof ServerLevel level && level.getEntitiesOfClass(GlobikEntity.class, this.getBoundingBox().inflate(64), other -> other != this && other.isAlive()).isEmpty()) {
			level.getEntitiesOfClass(MiniGlobikEntity.class, this.getBoundingBox().inflate(64)).forEach(mini -> mini.pop(level));
		}
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return this.getPhase() < LAST_PHASE;
	}

	/** In Secret Surprise he has no name, so death messages and the like never say GLOBIK. */
	@Override
	public Component getDisplayName() {
		return GlobikMod.SECRET ? Component.literal("???") : super.getDisplayName();
	}

	@Override
	public Component getTypeName() {
		return GlobikMod.SECRET ? Component.literal("???") : super.getTypeName();
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		this.bossBar.removeAllPlayers();
		super.remove(reason);
	}

	// ---------------------------------------------------------------- saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("globik_phase", this.getPhase());
		output.putInt("globik_version", 2);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.applyPhase(Math.clamp(input.getInt("globik_phase").orElse(1), 1, LAST_PHASE));

		// Older GLOBIKs had less health. Keep them just as hurt as they were.
		if (input.getInt("globik_version").orElse(input.getInt("globik_phase").isPresent() ? 1 : 2) < 2) {
			this.setHealth((float) (this.getHealth() * HEALTH / OLD_HEALTH));
		}
	}

	// ---------------------------------------------------------------- sounds

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		// His stomps replace normal footsteps.
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return GlobikMod.AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return GlobikMod.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return GlobikMod.DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.1f - 0.04f * this.getPhase() + (this.random.nextFloat() - 0.5f) * 0.08f;
	}

	// ---------------------------------------------------------------- animation (client)

	@Override
	public void tick() {
		super.tick();

		if (this.level().isClientSide()) {
			this.mouthO = this.mouth;
			this.meltO = this.melt;
			this.squashO = this.squash;
			this.mouth = Mth.approach(this.mouth, this.isBlowing() ? 1 : 0, 0.1f);
			this.melt = Mth.approach(this.melt, this.isMarshmallow() ? 1 : 0, 0.12f);
			boolean landed = this.onGround() && !this.wasOnGround;
			this.wasOnGround = this.onGround();
			this.squash = landed && this.isMarshmallow() ? 1 : this.squash * 0.72f;
		}
	}

	public float mouthOpen(float partialTick) {
		return Mth.lerp(partialTick, this.mouthO, this.mouth);
	}

	public float marshmallowAmount(float partialTick) {
		return Mth.lerp(partialTick, this.meltO, this.melt);
	}

	public float squashAmount(float partialTick) {
		return Mth.lerp(partialTick, this.squashO, this.squash);
	}

	// ---------------------------------------------------------------- hunting

	/** Follows a route to his target if there is one, otherwise marches straight at them. */
	private class HuntGoal extends Goal {
		private int nextPath;
		private int nextHit;
		private boolean straight;

		HuntGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return GlobikEntity.this.getTarget() != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			this.nextPath = 0;
			GlobikEntity.this.setAggressive(true);
		}

		@Override
		public void stop() {
			GlobikEntity.this.setAggressive(false);
			GlobikEntity.this.navigation.stop();
		}

		@Override
		public void tick() {
			GlobikEntity self = GlobikEntity.this;
			LivingEntity target = self.getTarget();

			if (target == null) {
				return;
			}

			self.getLookControl().setLookAt(target, 30, 30);
			this.nextHit--;

			if (self.isMarshmallow()) {
				return;
			}

			if (self.isBlowing() || self.quakeWindup > 0) {
				self.navigation.stop();
				return;
			}

			if (--this.nextPath <= 0) {
				this.nextPath = 10;
				Path path = self.getPhase() < LAST_PHASE && self.stuckChecks == 0 ? self.navigation.createPath(target, 1) : null;
				this.straight = path == null || !path.canReach() || !self.navigation.moveTo(path, 1);
			}

			if (this.straight) {
				self.walkStraightTo(target.getX(), target.getY(), target.getZ(), 1);
			} else {
				self.walking = !self.navigation.isDone();
			}

			if (this.nextHit <= 0 && self.isWithinMeleeAttackRange(target) && self.level() instanceof ServerLevel level) {
				this.nextHit = 24;
				self.doHurtTarget(level, target);
				self.stomp(level, 0.5f + 0.05f * self.getPhase());
				Vec3 away = target.position().subtract(self.position()).multiply(1, 0, 1).normalize().scale(0.4 + 0.06 * self.getPhase());
				self.shove(target, away.x, 0.25, away.z);
			}
		}
	}

	/** A slow, stomping stroll when he has nobody to chase. Stays out of water and lava and away from cliffs. */
	private class WanderGoal extends Goal {
		private Vec3 direction = Vec3.ZERO;
		private int ticks;

		WanderGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			GlobikEntity self = GlobikEntity.this;

			if (self.getTarget() != null || !self.onGround() || self.random.nextInt(reducedTickDelay(25)) != 0) {
				return false;
			}

			for (int attempt = 0; attempt < 8; attempt++) {
				this.direction = Vec3.directionFromRotation(0, self.random.nextFloat() * 360);
				Player nosy = self.level().getNearestPlayer(self, 40);

				// He often wanders over to have a look at you, even in creative mode.
				if (attempt < 2 && nosy != null && !nosy.isSpectator() && self.distanceTo(nosy) > 6 && self.random.nextInt(3) > 0) {
					this.direction = nosy.position().subtract(self.position()).multiply(1, 0, 1).normalize();
				}

				if (self.canWalkTowards(this.direction)) {
					return true;
				}
			}

			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return this.ticks > 0 && GlobikEntity.this.getTarget() == null && GlobikEntity.this.stuckChecks == 0
					&& (!GlobikEntity.this.onGround() || GlobikEntity.this.canWalkTowards(this.direction));
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			this.ticks = 60 + GlobikEntity.this.random.nextInt(100);
		}

		@Override
		public void stop() {
			GlobikEntity.this.stopInPlace();
		}

		@Override
		public void tick() {
			this.ticks--;
			Vec3 to = GlobikEntity.this.position().add(this.direction.scale(4));
			GlobikEntity.this.walkStraightTo(to.x, to.y, to.z, 0.7);
		}
	}

	private boolean canWalkTowards(Vec3 direction) {
		Vec3 ahead = this.position().add(direction.scale(this.getBbWidth() * 0.5 + 1));

		for (int down = -1; down < 5; down++) {
			BlockPos pos = BlockPos.containing(ahead.x, this.getY() - down, ahead.z);
			BlockState state = this.level().getBlockState(pos);

			if (!state.getFluidState().isEmpty()) {
				return false;
			}

			if (!state.getCollisionShape(this.level(), pos).isEmpty()) {
				return down >= 0 || this.maxUpStep() >= 1;
			}
		}

		return false;
	}
}
