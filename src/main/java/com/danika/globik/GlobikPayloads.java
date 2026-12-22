package com.danika.globik;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Messages the server sends to a player's game. */
public final class GlobikPayloads {
	private GlobikPayloads() {
	}

	/** Shake the player's screen. 1 is a strong shake. */
	public record Shake(float strength) implements CustomPacketPayload {
		public static final Type<Shake> TYPE = new Type<>(GlobikMod.id("shake"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Shake> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Shake::strength, Shake::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The creator pressed the summon key. The server decides whether anything happens. */
	public record Summon() implements CustomPacketPayload {
		public static final Summon INSTANCE = new Summon();
		public static final Type<Summon> TYPE = new Type<>(GlobikMod.id("summon"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Summon> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Shove the player, used for GLOBIK's breath and slams. */
	public record Push(float x, float y, float z) implements CustomPacketPayload {
		public static final Type<Push> TYPE = new Type<>(GlobikMod.id("push"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Push> CODEC = StreamCodec.composite(
				ByteBufCodecs.FLOAT, Push::x, ByteBufCodecs.FLOAT, Push::y, ByteBufCodecs.FLOAT, Push::z, Push::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
