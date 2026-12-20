package dev.fakeactor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** config/fakeactor.json */
public class Config {
	public String anthropicApiKey = "";
	public String model = "claude-sonnet-5-5";
	public boolean hideNametags = true;

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("fakeactor.json");
	}

	/** Читает конфиг заново при каждом вызове, поэтому ключ можно поменять без перезапуска игры. */
	public static Config load() {
		Gson gson = new GsonBuilder().setPrettyPrinting().create();
		Path p = path();
		try {
			if (Files.exists(p)) {
				Config c = gson.fromJson(Files.readString(p), Config.class);
				if (c != null) return c;
			}
			Config c = new Config();
			Files.writeString(p, gson.toJson(c));
			return c;
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось прочитать конфиг", e);
			return new Config();
		}
	}

	public String apiKey() {
		if (anthropicApiKey != null && !anthropicApiKey.isBlank()) return anthropicApiKey.trim();
		String env = System.getenv("ANTHROPIC_API_KEY");
		return env == null ? "" : env.trim();
	}
}
