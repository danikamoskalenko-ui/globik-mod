package com.danika.globik;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A knee-high GLOBIK, spat out by the big one. Fast, bitey, and gone in a puff after a minute. */
public class MiniGlobikEntity extends Monster {
	private static final int LIFETIME = 1200;

	public MiniGlobikEntity(EntityType<? extends MiniGlobikEntity> type, Level level) {
		super(type, level);
		this.xpReward = 0;
	}

	public static AttributeSupplier.Builder createMiniAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20)
				.add(Attributes.ARMOR, 4)
				.add(Attributes.MOVEMENT_SPEED, 0.36)
				.add(Attributes.ATTACK_DAMAGE, 5)
				.add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.45f));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);

		if (this.tickCount > LIFETIME) {
			this.pop(level);
		}
	}

	/** Bursts into a cloud of sugar. */
	void pop(ServerLevel level) {
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(0.5), this.getZ(), 12, 0.25, 0.3, 0.25, 0.04);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), GlobikMod.SQUISH, SoundSource.HOSTILE, 1, 1.7f);
		this.discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		return !source.is(DamageTypes.FREEZE) && !(attacker instanceof GlobikEntity) && !(attacker instanceof MiniGlobikEntity) && super.hurtServer(level, source, amount);
	}

	@Override
	public Component getDisplayName() {
		return GlobikMod.SECRET ? Component.literal("???") : super.getDisplayName();
	}

	@Override
	public Component getTypeName() {
		return GlobikMod.SECRET ? Component.literal("???") : super.getTypeName();
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !(target instanceof GlobikEntity) && !(target instanceof MiniGlobikEntity) && super.canAttack(target);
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
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(GlobikMod.SQUISH, 0.15f, 1.9f);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return GlobikMod.AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return GlobikMod.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return GlobikMod.SQUISH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5f;
	}

	@Override
	public float getVoicePitch() {
		return 1.75f + this.random.nextFloat() * 0.25f;
	}
}
