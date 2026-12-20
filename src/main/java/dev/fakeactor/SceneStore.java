package dev.fakeactor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** config/fakeactor/scenes/*.json */
public final class SceneStore {
	private SceneStore() {
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<String, Scene> CACHE = new TreeMap<>();
	private static boolean loaded;

	private static Path dir() throws Exception {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("fakeactor").resolve("scenes");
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
					Scene sc = GSON.fromJson(Files.readString(f), Scene.class);
					if (sc != null && AnimStore.validName(sc.name)) CACHE.put(sc.name, sc);
				} catch (Exception e) {
					FakeActorMod.LOG.warn("Не удалось прочитать сцену " + f, e);
				}
			}
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось прочитать папку сцен", e);
		}
	}

	public static synchronized Scene get(String name) {
		ensure();
		return CACHE.get(name);
	}

	public static synchronized List<Scene> all() {
		ensure();
		return new ArrayList<>(CACHE.values());
	}

	public static synchronized Scene create(String name) {
		ensure();
		Scene s = CACHE.computeIfAbsent(name, n -> {
			Scene sc = new Scene();
			sc.name = n;
			return sc;
		});
		save(s);
		return s;
	}

	public static synchronized void save(Scene s) {
		ensure();
		CACHE.put(s.name, s);
		try {
			Files.writeString(dir().resolve(s.name + ".json"), GSON.toJson(s));
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось сохранить сцену", e);
		}
	}

	public static synchronized boolean delete(String name) {
		ensure();
		boolean had = CACHE.remove(name) != null;
		try {
			Files.deleteIfExists(dir().resolve(name + ".json"));
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось удалить сцену", e);
		}
		return had;
	}

	/** Запускает всех актёров сцены одновременно (каждый со своей задержкой). */
	public static int play(ActorManager m, Scene s, List<String> errors) {
		int n = 0;
		for (Scene.Entry e : s.entries) {
			ActorPlayer a = m.get(e.actor);
			if (a == null) {
				errors.add("актёра " + e.actor + " нет в мире");
				continue;
			}
			if (AnimStore.get(e.anim) == null) {
				errors.add("нет анимации " + e.anim);
				continue;
			}
			List<Action> l = new ArrayList<>();
			if (e.delay > 0) l.add(new Actions.Wait(e.delay));
			l.add(new Actions.Play(e.anim, e.loop, e.relative));
			a.setActions(l);
			n++;
		}
		return n;
	}

	public static void stop(ActorManager m, Scene s) {
		for (Scene.Entry e : s.entries) {
			ActorPlayer a = m.get(e.actor);
			if (a != null) a.stopActions();
		}
	}
}
