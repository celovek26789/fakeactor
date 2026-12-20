package dev.fakeactor;

import com.mojang.authlib.properties.Property;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.command.CommandSource;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

import java.util.*;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class ActorCommand {
	private ActorCommand() {
	}

	private static final SuggestionProvider<ServerCommandSource> NAMES =
			(c, b) -> CommandSource.suggestMatching(FakeActorMod.MANAGER.names(), b);

	private static final SuggestionProvider<ServerCommandSource> MORPHS = (c, b) -> {
		List<String> l = new ArrayList<>();
		l.add("off");
		Registries.ENTITY_TYPE.getIds().forEach(i -> {
			if (i.getNamespace().equals("minecraft") && !i.getPath().equals("player")) l.add(i.getPath());
		});
		l.addAll(Arrays.asList(c.getSource().getServer().getPlayerNames()));
		return CommandSource.suggestMatching(l, b);
	};

	private static CommandSyntaxException err(String m) {
		return new SimpleCommandExceptionType(Text.literal(m)).create();
	}

	private static void ok(ServerCommandSource s, String m) {
		s.sendFeedback(() -> Text.literal(m), false);
	}

	public static void register(CommandDispatcher<ServerCommandSource> d) {
		d.register(literal("actor")
				.requires(s -> s.hasPermissionLevel(2) || s.getServer().isSingleplayer())
				.then(literal("help").executes(c -> {
					ok(c.getSource(), "/actor spawn <имя> [ник-для-скина] · remove · removeall · list\n"
							+ "/actor do <имя> <сценарий> · ai <имя> <текст> · stop <имя>\n"
							+ "/actor skin <имя> <ник> · morph <имя> <моб|ник|off> · tp <имя> · nametag <имя> on|off\n"
							+ "Команды сценария (через ; или с новой строки):\n" + Script.HELP);
					return 1;
				}))
				.then(literal("spawn")
						.then(argument("name", word())
								.executes(c -> spawn(c, null))
								.then(argument("skin", word()).executes(c -> spawn(c, getString(c, "skin"))))))
				.then(literal("remove")
						.then(argument("name", word()).suggests(NAMES).executes(c -> {
							ActorPlayer a = actor(c);
							FakeActorMod.MANAGER.remove(a);
							ok(c.getSource(), "Удалён " + a.actorName);
							return 1;
						})))
				.then(literal("removeall").executes(c -> {
					int n = FakeActorMod.MANAGER.all().size();
					FakeActorMod.MANAGER.removeAll();
					ok(c.getSource(), "Удалено: " + n);
					return n;
				}))
				.then(literal("list").executes(c -> {
					Collection<ActorPlayer> all = FakeActorMod.MANAGER.all();
					if (all.isEmpty()) ok(c.getSource(), "Фейк-игроков нет");
					for (ActorPlayer a : all) {
						ok(c.getSource(), a.actorName + " — " + String.format("%.0f %.0f %.0f", a.getX(), a.getY(), a.getZ())
								+ (a.morphId != null ? ", моб: " + a.morphId.getPath() : "")
								+ (a.isBusy() ? ", занят" : ""));
					}
					return all.size();
				}))
				.then(literal("stop")
						.then(argument("name", word()).suggests(NAMES).executes(c -> {
							actor(c).stopActions();
							ok(c.getSource(), "Остановлен");
							return 1;
						})))
				.then(literal("do")
						.then(argument("name", word()).suggests(NAMES)
								.then(argument("script", greedyString()).executes(ActorCommand::runScript))))
				.then(literal("ai")
						.then(argument("name", word()).suggests(NAMES)
								.then(argument("prompt", greedyString()).executes(ActorCommand::runAi))))
				.then(literal("skin")
						.then(argument("name", word()).suggests(NAMES)
								.then(argument("nick", word()).executes(c -> side(c, "skin " + getString(c, "nick"))))))
				.then(literal("morph")
						.then(argument("name", word()).suggests(NAMES)
								.then(argument("target", word()).suggests(MORPHS)
										.executes(c -> side(c, "morph " + getString(c, "target"))))))
				.then(literal("tp")
						.then(argument("name", word()).suggests(NAMES).executes(c -> side(c, "tp me"))))
				.then(literal("run")
						.then(argument("name", word()).suggests(NAMES)
								.then(argument("script", greedyString()).executes(c -> side(c, getString(c, "script"))))))
				.then(literal("record")
						.then(literal("start")
								.then(argument("anim", word()).executes(c -> recStart(c, null))
										.then(argument("scene", word()).executes(c -> recStart(c, getString(c, "scene"))))))
						.then(literal("stop").executes(ActorCommand::recStop)))
				.then(literal("anim")
						.then(literal("delete").then(argument("anim", word()).executes(c -> {
							boolean ok = AnimStore.delete(getString(c, "anim"));
							ok(c.getSource(), ok ? "Анимация удалена" : "Такой анимации нет");
							return ok ? 1 : 0;
						})))
						.then(literal("list").executes(c -> {
							for (Animation an : AnimStore.all()) ok(c.getSource(), an.name + " — " + an.ticks() / 20.0 + " с");
							return 1;
						})))
				.then(literal("scene")
						.then(literal("create").then(argument("scene", word()).executes(c -> {
							String n = getString(c, "scene");
							if (!AnimStore.validName(n)) throw err("Имя: латиница, цифры, _ - .");
							SceneStore.create(n);
							ok(c.getSource(), "Сцена создана: " + n);
							return 1;
						})))
						.then(literal("delete").then(argument("scene", word()).executes(c -> {
							boolean ok = SceneStore.delete(getString(c, "scene"));
							ok(c.getSource(), ok ? "Сцена удалена" : "Такой сцены нет");
							return ok ? 1 : 0;
						})))
						.then(literal("add").then(argument("scene", word())
								.then(argument("actor", word()).then(argument("anim", word())
										.then(argument("delay", DoubleArgumentType.doubleArg(0, 600))
												.then(argument("loop", BoolArgumentType.bool())
														.then(argument("relative", BoolArgumentType.bool()).executes(c -> {
															Scene sc = SceneStore.get(getString(c, "scene"));
															if (sc == null) throw err("Нет такой сцены");
															Scene.Entry e = new Scene.Entry();
															e.actor = getString(c, "actor");
															e.anim = getString(c, "anim");
															e.delay = DoubleArgumentType.getDouble(c, "delay");
															e.loop = BoolArgumentType.getBool(c, "loop");
															e.relative = BoolArgumentType.getBool(c, "relative");
															sc.entries.add(e);
															SceneStore.save(sc);
															ok(c.getSource(), "Добавлено в сцену " + sc.name);
															return 1;
														}))))))))
						.then(literal("remove").then(argument("scene", word())
								.then(argument("index", IntegerArgumentType.integer(0)).executes(c -> {
									Scene sc = SceneStore.get(getString(c, "scene"));
									int i = IntegerArgumentType.getInteger(c, "index");
									if (sc == null || i >= sc.entries.size()) throw err("Нет такой записи");
									sc.entries.remove(i);
									SceneStore.save(sc);
									return 1;
								}))))
						.then(literal("play").then(argument("scene", word()).executes(c -> {
							Scene sc = SceneStore.get(getString(c, "scene"));
							if (sc == null) throw err("Нет такой сцены");
							List<String> errs = new ArrayList<>();
							int n = SceneStore.play(FakeActorMod.MANAGER, sc, errs);
							for (String e : errs) c.getSource().sendError(Text.literal(e));
							ok(c.getSource(), "Сцена «" + sc.name + "»: запущено актёров — " + n);
							return n;
						})))
						.then(literal("stop").then(argument("scene", word()).executes(c -> {
							Scene sc = SceneStore.get(getString(c, "scene"));
							if (sc == null) throw err("Нет такой сцены");
							SceneStore.stop(FakeActorMod.MANAGER, sc);
							return 1;
						}))))
				.then(literal("nametag")
						.then(argument("name", word()).suggests(NAMES)
								.then(literal("on").executes(c -> side(c, "nametag on")))
								.then(literal("off").executes(c -> side(c, "nametag off"))))));
	}

	private static ActorPlayer actor(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ActorPlayer a = FakeActorMod.MANAGER.get(getString(c, "name"));
		if (a == null) throw err("Нет фейк-игрока с таким именем. Список: /actor list");
		ServerPlayerEntity sp = c.getSource().getPlayer();
		if (sp != null) a.ownerId = sp.getUuid();
		return a;
	}

	/** Мгновенные команды выполняются параллельно основному сценарию. */
	private static int side(CommandContext<ServerCommandSource> c, String script) throws CommandSyntaxException {
		ActorPlayer a = actor(c);
		List<String> errs = new ArrayList<>();
		for (Action act : Script.parse(script, errs)) a.runSide(act);
		for (String e : errs) c.getSource().sendError(Text.literal(e));
		return 1;
	}

	private static int spawn(CommandContext<ServerCommandSource> c, String skinNick) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		ActorManager m = FakeActorMod.MANAGER;
		String name = getString(c, "name");
		if (!name.matches("[A-Za-z0-9_]{1,16}")) throw err("Ник: 1–16 символов, латиница, цифры и _");
		if (m.get(name) != null || src.getServer().getPlayerManager().getPlayer(name) != null) {
			throw err("Игрок с ником " + name + " уже есть в игре");
		}
		ServerWorld world = src.getWorld();
		Vec3d pos = src.getPosition();
		Vec2f rot = src.getRotation();
		UUID owner = src.getPlayer() != null ? src.getPlayer().getUuid() : null;
		boolean explicit = skinNick != null;
		String nick = explicit ? skinNick : name;
		MinecraftServer server = src.getServer();

		ok(src, "Создаю " + name + " (запрашиваю скин «" + nick + "»)...");
		m.fetchSkin(nick).whenComplete((props, error) -> server.execute(() -> {
			List<Property> skin = error == null ? props : null;
			if (error != null && explicit) {
				src.sendError(Text.literal("Скин «" + nick + "» не найден, беру стандартный"));
			}
			if (m.get(name) != null || server.getPlayerManager().getPlayer(name) != null) return;
			try {
				m.create(world, pos, rot.y, rot.x, name, skin, owner);
				ok(src, name + " создан. Дальше: /actor do " + name + " goto me  или  /actor ai " + name + " <что делать>");
			} catch (Exception e) {
				FakeActorMod.LOG.error("spawn failed", e);
				src.sendError(Text.literal("Не удалось создать: " + e));
			}
		}));
		return 1;
	}

	private static int recStart(CommandContext<ServerCommandSource> c, String scene) throws CommandSyntaxException {
		ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
		String e = Recorder.start(p, getString(c, "anim"));
		if (e != null) throw err(e);
		ok(c.getSource(), "● Запись идёт. Остановить: /actor record stop (или клавиша O)");
		if (scene != null) {
			Scene sc = SceneStore.get(scene);
			if (sc == null) {
				c.getSource().sendError(Text.literal("Сцена " + scene + " не найдена"));
			} else {
				List<String> errs = new ArrayList<>();
				SceneStore.play(FakeActorMod.MANAGER, sc, errs);
				for (String er : errs) c.getSource().sendError(Text.literal(er));
			}
		}
		return 1;
	}

	private static int recStop(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
		Animation a = Recorder.stop(p);
		if (a == null) throw err("Запись не идёт или она пустая");
		ok(c.getSource(), "Записано «" + a.name + "»: " + a.ticks() + " кадров (" + String.format("%.1f", a.ticks() / 20.0) + " с)");
		return 1;
	}

	private static int runScript(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ActorPlayer a = actor(c);
		List<String> errs = new ArrayList<>();
		List<Action> acts = Script.parse(getString(c, "script"), errs);
		if (!errs.isEmpty()) {
			for (String e : errs) c.getSource().sendError(Text.literal(e));
			return 0;
		}
		a.setActions(acts);
		ok(c.getSource(), a.actorName + ": действий в сценарии — " + acts.size());
		return acts.size();
	}

	private static int runAi(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ActorPlayer a = actor(c);
		ServerCommandSource src = c.getSource();
		Config cfg = Config.load();
		if (cfg.apiKey().isBlank()) {
			// Без ключа работает простой разбор русских фраз
			OfflinePlanner.Result r = OfflinePlanner.plan(getString(c, "prompt"));
			if (r.lines().isEmpty()) {
				throw err("Не понял. Без ИИ-ключа понимаю простые фразы, например: «подойди ко мне, скажи привет, превратись в крипера». Или используйте /actor do. Полный ИИ: впишите anthropicApiKey в " + Config.path());
			}
			String script = String.join("\n", r.lines());
			List<String> perrs = new ArrayList<>();
			List<Action> pacts = Script.parse(script, perrs);
			a.setActions(pacts);
			src.sendFeedback(() -> Text.literal("Простой режим (без ИИ-ключа), план:\n" + script).formatted(Formatting.GRAY), false);
			for (String u : r.unknown()) src.sendError(Text.literal("Не понял: «" + u + "»"));
			for (String e : perrs) src.sendError(Text.literal("Пропущено: " + e));
			return pacts.size();
		}
		MinecraftServer server = src.getServer();
		ok(src, a.actorName + " думает...");
		Ai.plan(a, getString(c, "prompt"), cfg).whenComplete((text, error) -> server.execute(() -> {
			if (error != null) {
				Throwable root = error.getCause() != null ? error.getCause() : error;
				src.sendError(Text.literal("ИИ: " + root.getMessage()));
				return;
			}
			if (a.isRemoved()) return;
			List<String> errs = new ArrayList<>();
			List<Action> acts = Script.parse(text, errs);
			a.setActions(acts);
			src.sendFeedback(() -> Text.literal("План ИИ (" + acts.size() + " действий):\n" + text.trim()).formatted(Formatting.GRAY), false);
			for (String e : errs) src.sendError(Text.literal("Пропущено: " + e));
		}));
		return 1;
	}
}
