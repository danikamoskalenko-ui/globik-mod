package com.danika.globik;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GlobikMod implements ModInitializer {
	public static final String MOD_ID = "globik";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** True in "Secret Surprise", the edition that keeps who the mob is a surprise. Same mob, so both can play together. */
	public static final boolean SECRET = FabricLoader.getInstance().isModLoaded("secret_surprise");

	/** Whether DanielHorseGamer may summon GLOBIK in this world. */
	public static final GameRule<Boolean> CREATOR_SUMMON = GameRuleBuilder.forBoolean(SECRET).category(GameRuleCategory.MOBS).buildAndRegister(id("creator_summon"));

	public static final ResourceKey<EntityType<?>> GLOBIK_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("globik"));
	public static final EntityType<GlobikEntity> GLOBIK = Registry.register(BuiltInRegistries.ENTITY_TYPE, GLOBIK_KEY,
			EntityType.Builder.<GlobikEntity>of(GlobikEntity::new, MobCategory.MONSTER)
					.sized(GlobikEntity.BASE_WIDTH, GlobikEntity.BASE_HEIGHT)
					.eyeHeight(2.95f)
					.clientTrackingRange(10)
					.updateInterval(2)
					.notInPeaceful()
					.fireImmune() // He charges in a straight line, so lava can't be an easy way out.
					.build(GLOBIK_KEY));

	private static final ResourceKey<EntityType<?>> MINI_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("mini_globik"));
	public static final EntityType<MiniGlobikEntity> MINI_GLOBIK = Registry.register(BuiltInRegistries.ENTITY_TYPE, MINI_KEY,
			EntityType.Builder.<MiniGlobikEntity>of(MiniGlobikEntity::new, MobCategory.MONSTER)
					.sized(0.6f, 1.05f)
					.eyeHeight(0.88f)
					.clientTrackingRange(8)
					.notInPeaceful()
					.fireImmune()
					.noLootTable()
					.build(MINI_KEY));

	private static final ResourceKey<EntityType<?>> BOWTIE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("bowtie"));
	public static final EntityType<BowtieEntity> BOWTIE = Registry.register(BuiltInRegistries.ENTITY_TYPE, BOWTIE_KEY,
			EntityType.Builder.<BowtieEntity>of(BowtieEntity::new, MobCategory.MISC)
					.sized(1.6f, 0.8f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.fireImmune()
					.noSave()
					.noSummon()
					.noLootTable()
					.build(BOWTIE_KEY));

	private static final ResourceKey<Item> EGG_KEY = ResourceKey.create(Registries.ITEM, id("globik_spawn_egg"));
	public static final Item GLOBIK_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, EGG_KEY,
			new SpawnEggItem(new Item.Properties().setId(EGG_KEY).spawns(GLOBIK)));

	/** Stomps carry 40 blocks. Any farther away than that and you can't hear him coming. */
	public static final SoundEvent STOMP = sound("stomp", 40);
	public static final SoundEvent BLOW = sound("blow", 32);
	public static final SoundEvent ROAR = sound("roar", 64);
	public static final SoundEvent AMBIENT = sound("ambient", 24);
	public static final SoundEvent HURT = sound("hurt", 24);
	public static final SoundEvent DEATH = sound("death", 48);
	public static final SoundEvent SQUISH = sound("squish", 32);
	public static final SoundEvent WHOOSH = sound("whoosh", 32);

	@Override
	public void onInitialize() {
		FabricDefaultAttributeRegistry.register(GLOBIK, GlobikEntity.createGlobikAttributes());
		FabricDefaultAttributeRegistry.register(MINI_GLOBIK, MiniGlobikEntity.createMiniAttributes());
		FabricDefaultAttributeRegistry.register(BOWTIE, BowtieEntity.createBowtieAttributes());

		if (SECRET) {
			LOGGER.info("Secret Surprise adds a very strong secret mob that can break blocks. Protect builds with /gamerule mob_griefing false. "
					+ "DanielHorseGamer can summon it here unless you use /gamerule globik:creator_summon false.");
		} else {
			CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(tab -> tab.accept(GLOBIK_SPAWN_EGG));
		}

		PayloadTypeRegistry.clientboundPlay().register(GlobikPayloads.Shake.TYPE, GlobikPayloads.Shake.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GlobikPayloads.Push.TYPE, GlobikPayloads.Push.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GlobikPayloads.Summon.TYPE, GlobikPayloads.Summon.CODEC);
		GlobikSummon.register();
		ServerTickEvents.END_SERVER_TICK.register(GlobikSpawner::tick);
	}

	private static SoundEvent sound(String name, float range) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createFixedRangeEvent(id(name), range));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
