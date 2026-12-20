package dev.fakeactor;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Хранилище анимаций: config/fakeactor/anims/*.json */
public final class AnimStore {
	private AnimStore() {
	}

	private static final Gson GSON = new Gson();
	private static final Map<String, Animation> CACHE = new TreeMap<>();
	private static boolean loaded;

	public static boolean validName(String n) {
		return n != null && n.matches("[A-Za-z0-9_.\\-]{1,40}");
	}

	private static Path dir() throws Exception {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("fakeactor").resolve("anims");
		Files.createDirectories(p);
		return p;
	}

	private static synchronized void ensure() {
		if (loaded) return;
		loaded = true;
		try (Stream<Path> s = Files.list(dir())) {
			for (Path f : s.toList()) {
				if (!f.getFileName().toString().endsWith(".json")) continue;
				try {
					Animation a = GSON.fromJson(Files.readString(f), Animation.class);
					if (a != null && validName(a.name)) CACHE.put(a.name, a);
				} catch (Exception e) {
					FakeActorMod.LOG.warn("Не удалось прочитать анимацию " + f, e);
				}
			}
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось прочитать папку анимаций", e);
		}
	}

	public static synchronized Animation get(String name) {
		ensure();
		return CACHE.get(name);
	}

	public static synchronized List<Animation> all() {
		ensure();
		return new ArrayList<>(CACHE.values());
	}

	public static synchronized void save(Animation a) {
		ensure();
		CACHE.put(a.name, a);
		try {
			Files.writeString(dir().resolve(a.name + ".json"), GSON.toJson(a));
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось сохранить анимацию", e);
		}
	}

	public static synchronized boolean delete(String name) {
		ensure();
		boolean had = CACHE.remove(name) != null;
		try {
			Files.deleteIfExists(dir().resolve(name + ".json"));
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось удалить анимацию", e);
		}
		return had;
	}
}
