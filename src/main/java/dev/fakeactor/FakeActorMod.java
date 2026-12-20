package dev.fakeactor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FakeActorMod implements ModInitializer {
	public static final String ID = "fakeactor";
	public static final Logger LOG = LoggerFactory.getLogger(ID);
	public static final ActorManager MANAGER = new ActorManager();

	private static final Map<UUID, GameMode> PREV_MODE = new HashMap<>();

	/** На время съёмки камеры игрок становится наблюдателем, потом режим возвращается. */
	static void setCamMode(ServerPlayerEntity p, boolean on) {
		if (!(p.hasPermissionLevel(2) || p.getServer().isSingleplayer())) return;
		if (on) {
			if (!PREV_MODE.containsKey(p.getUuid())) PREV_MODE.put(p.getUuid(), p.interactionManager.getGameMode());
			p.changeGameMode(GameMode.SPECTATOR);
		} else {
			GameMode m = PREV_MODE.remove(p.getUuid());
			if (m != null) p.changeGameMode(m);
		}
	}

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> ActorCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> MANAGER.server = server);
		// Убираем фейков до остановки сервера, чтобы сохранились их данные и не было ошибок при выходе из мира.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> MANAGER.removeAll());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			MANAGER.tickEnd();
			Recorder.tick(server);
		});

		PayloadTypeRegistry.playC2S().register(Payloads.RequestPayload.ID, Payloads.RequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(Payloads.CamPayload.ID, Payloads.CamPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(Payloads.StatePayload.ID, Payloads.StatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payloads.RequestPayload.ID, (payload, ctx) -> {
			try {
				ServerPlayNetworking.send(ctx.player(), new Payloads.StatePayload(StateBuilder.build(ctx.player())));
			} catch (Exception e) {
				LOG.warn("state", e);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Payloads.CamPayload.ID, (payload, ctx) -> setCamMode(ctx.player(), payload.on()));
		Config.load(); // создаст config/fakeactor.json
	}
}
