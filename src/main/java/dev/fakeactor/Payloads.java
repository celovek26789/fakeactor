package dev.fakeactor;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Payloads {
	private Payloads() {
	}

	/** Клиент просит свежее состояние. */
	public record RequestPayload() implements CustomPayload {
		public static final CustomPayload.Id<RequestPayload> ID = new CustomPayload.Id<>(Identifier.of(FakeActorMod.ID, "request"));
		public static final PacketCodec<RegistryByteBuf, RequestPayload> CODEC = PacketCodec.unit(new RequestPayload());

		@Override
		public CustomPayload.Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** Сервер отправляет состояние (JSON). */
	public record StatePayload(String json) implements CustomPayload {
		public static final CustomPayload.Id<StatePayload> ID = new CustomPayload.Id<>(Identifier.of(FakeActorMod.ID, "state"));
		public static final PacketCodec<RegistryByteBuf, StatePayload> CODEC =
				PacketCodec.tuple(PacketCodecs.STRING, StatePayload::json, StatePayload::new);

		@Override
		public CustomPayload.Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	/** Клиент включает/выключает режим съёмки камеры (сервер переводит в наблюдателя и обратно). */
	public record CamPayload(boolean on) implements CustomPayload {
		public static final CustomPayload.Id<CamPayload> ID = new CustomPayload.Id<>(Identifier.of(FakeActorMod.ID, "cam"));
		public static final PacketCodec<RegistryByteBuf, CamPayload> CODEC =
				PacketCodec.tuple(PacketCodecs.BOOLEAN, CamPayload::on, CamPayload::new);

		@Override
		public CustomPayload.Id<? extends CustomPayload> getId() {
			return ID;
		}
	}
}
