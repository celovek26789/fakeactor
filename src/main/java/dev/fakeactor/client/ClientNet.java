package dev.fakeactor.client;

import com.google.gson.Gson;
import dev.fakeactor.Payloads;
import dev.fakeactor.State;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClientNet {
	private ClientNet() {
	}

	private static final Gson GSON = new Gson();
	private static int tick;

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.StatePayload.ID, (payload, ctx) -> {
			try {
				State s = GSON.fromJson(payload.json(), State.class);
				if (s != null) ClientState.state = s;
			} catch (Exception ignored) {
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || mc.world == null) return;
			if (++tick % 10 == 0 && ClientPlayNetworking.canSend(Payloads.RequestPayload.ID)) {
				ClientPlayNetworking.send(new Payloads.RequestPayload());
			}
		});
	}
}
