package dev.fakeactor.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Пути камеры хранятся на клиенте: config/fakeactor/cams/*.json */
public final class CamStore {
	private CamStore() {
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<String, CamPath> CACHE = new TreeMap<>();
	private static boolean loaded;

	private static Path dir() throws Exception {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("fakeactor").resolve("cams");
		Files.createDirectories(p);
		return p;
	}

	private static void ensure() {
		if (loaded) return;
		loaded = true;
		try (Stream<Path> s = Files.list(dir())) {
			for (Path f : s.toList()) {
				if (!f.getFileName().toString().endsWith(".json")) continue;
				try {
					CamPath c = GSON.fromJson(Files.readString(f), CamPath.class);
					if (c != null && !c.name.isEmpty()) CACHE.put(c.name, c);
				} catch (Exception ignored) {
				}
			}
		} catch (Exception ignored) {
		}
	}

	public static List<CamPath> all() {
		ensure();
		return new ArrayList<>(CACHE.values());
	}

	public static CamPath get(String name) {
		ensure();
		return CACHE.get(name);
	}

	public static CamPath create(String name) {
		ensure();
		CamPath c = CACHE.computeIfAbsent(name, n -> {
			CamPath p = new CamPath();
			p.name = n;
			return p;
		});
		save(c);
		return c;
	}

	public static void save(CamPath c) {
		ensure();
		CACHE.put(c.name, c);
		try {
			Files.writeString(dir().resolve(c.name + ".json"), GSON.toJson(c));
		} catch (Exception ignored) {
		}
	}

	public static void delete(String name) {
		ensure();
		CACHE.remove(name);
		try {
			Files.deleteIfExists(dir().resolve(name + ".json"));
		} catch (Exception ignored) {
		}
	}

	/** Текущее положение камеры игрока (глаза) как точка пути. */
	public static CamPath.CamPoint pointFromPlayer() {
		ClientPlayerEntity p = MinecraftClient.getInstance().player;
		if (p == null) return null;
		return new CamPath.CamPoint(p.getX(), p.getEyeY(), p.getZ(), p.getYaw(), p.getPitch());
	}
}
