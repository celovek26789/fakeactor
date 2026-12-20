package dev.fakeactor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FakeActorMod implements ModInitializer {
	public static final String ID = "fakeactor";
	public static final Logger LOG = LoggerFactory.getLogger(ID);
	public static final ActorManager MANAGER = new ActorManager();

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> ActorCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> MANAGER.server = server);
		// Убираем фейков до остановки сервера, чтобы сохранились их данные и не было ошибок при выходе из мира.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> MANAGER.removeAll());
		ServerTickEvents.END_SERVER_TICK.register(server -> MANAGER.tickEnd());
		Config.load(); // создаст config/fakeactor.json
	}
}
