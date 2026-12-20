package dev.fakeactor.client;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Запоминает, что туториал уже показывали: config/fakeactor/tutorial_seen */
public final class ClientSettings {
	private ClientSettings() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("fakeactor").resolve("tutorial_seen");
	}

	public static boolean tutorialSeen() {
		return Files.exists(file());
	}

	public static void markTutorialSeen() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), "1");
		} catch (Exception ignored) {
		}
	}
}
