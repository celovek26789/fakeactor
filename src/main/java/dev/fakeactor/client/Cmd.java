package dev.fakeactor.client;

import net.minecraft.client.MinecraftClient;

public final class Cmd {
	private Cmd() {
	}

	/** Отправляет команду от имени игрока (без начального «/»). */
	public static void send(String command) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) mc.player.networkHandler.sendChatCommand(command);
	}
}
