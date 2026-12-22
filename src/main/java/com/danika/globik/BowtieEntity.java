package com.danika.globik;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** GLOBIK's bow tie, thrown like a boomerang. Flies through walls, cuts whoever it touches, and comes back to him. */
public class BowtieEntity extends Mob {
	private static final int OUTWARD_TICKS = 24;
	private static final int GIVE_UP_TICKS = 140;

	private final Map<LivingEntity, Integer> lastHit = new HashMap<>();
	private GlobikEntity owner;
	private Vec3 heading = Vec3.ZERO;
	private float damage;

	public BowtieEntity(EntityType<? extends BowtieEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createBowtieAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.FOLLOW_RANGE, 1);
	}

	void launch(GlobikEntity owner, Vec3 heading, float damage) {
		this.owner = owner;
		this.heading = heading;
		this.damage = damage;
	}

	@Override
	public void tick() {
		super.tick();

		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		if (this.owner == null || !this.owner.isAlive() || this.owner.level() != level || this.tickCount > GIVE_UP_TICKS) {
			if (this.owner != null) {
				this.owner.catchBowtie();
			}

			this.discard();
			return;
		}

		Vec3 step;

		if (this.tickCount <= OUTWARD_TICKS) {
			step = this.heading.scale(1.15 - 0.03 * this.tickCount); // slows down before turning back
		} else {
			Vec3 home = this.owner.position().add(0, this.owner.getBbHeight() * 0.6, 0).subtract(this.position());

			if (home.length() < this.owner.getBbWidth() * 0.5 + 1.2) {
				this.owner.catchBowtie();
				this.discard();
				return;
			}

			step = home.normalize().scale(Math.min(0.35 + 0.05 * (this.tickCount - OUTWARD_TICKS), 1.4));
		}

		this.setDeltaMovement(Vec3.ZERO);
		this.setPos(this.position().add(step));

		if (this.tickCount % 6 == 1) {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), GlobikMod.WHOOSH, SoundSource.HOSTILE, 1, 0.95f + this.random.nextFloat() * 0.15f);
		}

		if (this.tickCount % 2 == 0) {
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 0.3, this.getZ(), 1, 0, 0, 0, 0);
		}

		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.5), GlobikEntity::isFairGame)) {
			if (this.tickCount - this.lastHit.getOrDefault(victim, -20) < 12) {
				continue;
			}

			this.lastHit.put(victim, this.tickCount);
			victim.hurtServer(level, this.damageSources().mobAttack(this.owner), this.damage);
			GlobikEntity.shove(victim, step.x * 0.5, 0.25, step.z * 0.5);
		}
	}

	@Override
	public void travel(Vec3 input) {
		// Moves itself in tick().
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean passengers) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (this.owner != null) {
			this.owner.catchBowtie();
		}

		super.remove(reason);
	}
}
