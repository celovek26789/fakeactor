package dev.fakeactor;

import net.minecraft.entity.EquipmentSlot;

import java.util.*;

/** Разбор текстового сценария в список действий. Команды разделяются переводом строки или «;». */
public final class Script {
	private Script() {
	}

	public static final String HELP = """
			goto <x y z | me | ник> [sprint]  — идти (координаты можно с ~)
			follow <me | ник>                 — идти за целью, пока не stop
			look <x y z | me | ник>           — повернуть голову
			wait <секунды>
			say <текст>                       — написать в чат от имени фейка
			jump | swing | sneak on/off | sprint on/off
			attack [nearest | hostile | ник | моб]  — драться до победы (до 30 с)
			mine <x y z>                      — сломать блок
			hold <предмет>                    — предмет в руку
			equip <head|chest|legs|feet|mainhand|offhand> <предмет|none>
			tp <x y z | me | ник>
			morph <моб | ник | off>           — превратиться в моба или показать скин игрока
			skin <ник>                        — сменить скин
			nametag on/off                    — ник над головой\n			play <анимация> [loop] [relative] — проиграть записанное движение""";

	private static final Map<String, String> ALIAS = new HashMap<>();

	static {
		for (String s : List.of("go", "walk", "иди", "идти", "подойди")) ALIAS.put(s, "goto");
		for (String s : List.of("следуй", "следовать", "иди_за")) ALIAS.put(s, "follow");
		for (String s : List.of("смотри", "посмотри", "смотреть")) ALIAS.put(s, "look");
		for (String s : List.of("жди", "ждать", "пауза", "sleep")) ALIAS.put(s, "wait");
		for (String s : List.of("chat", "скажи", "сказать", "говори")) ALIAS.put(s, "say");
		for (String s : List.of("прыгни", "прыжок", "прыгай")) ALIAS.put(s, "jump");
		for (String s : List.of("атакуй", "бей", "драться", "fight")) ALIAS.put(s, "attack");
		for (String s : List.of("копай", "сломай", "dig", "break")) ALIAS.put(s, "mine");
		for (String s : List.of("взмах", "махни")) ALIAS.put(s, "swing");
		for (String s : List.of("превратись", "морф")) ALIAS.put(s, "morph");
		for (String s : List.of("скин")) ALIAS.put(s, "skin");
		for (String s : List.of("тп", "teleport")) ALIAS.put(s, "tp");
		for (String s : List.of("играй", "анимация", "anim")) ALIAS.put(s, "play");
	}

	/**
	 * @param errors сюда пишутся сообщения об ошибках; строки с ошибками пропускаются
	 */
	public static List<Action> parse(String text, List<String> errors) {
		List<Action> out = new ArrayList<>();
		for (String raw : text.split("[\\n;]")) {
			String line = raw.trim();
			if (line.isEmpty() || line.startsWith("#") || line.startsWith("```")) continue;
			line = line.replaceFirst("^(?:[-*•]|\\d+[.)])\\s+", "");
			String[] parts = line.split("\\s+", 2);
			String verb = parts[0].toLowerCase(Locale.ROOT);
			verb = ALIAS.getOrDefault(verb, verb);
			String rest = parts.length > 1 ? parts[1].trim() : "";
			try {
				out.add(build(verb, rest));
			} catch (IllegalArgumentException e) {
				errors.add("«" + line + "»: " + e.getMessage());
			}
		}
		return out;
	}

	private static Action build(String verb, String rest) {
		switch (verb) {
			case "goto": {
				boolean sprint = false;
				String r = rest;
				String low = r.toLowerCase(Locale.ROOT);
				for (String k : List.of("sprint", "run", "бегом")) {
					if (low.endsWith(" " + k) || low.equals(k)) {
						sprint = true;
						r = r.substring(0, r.length() - k.length()).trim();
						break;
					}
				}
				return new Actions.Goto(target(r), sprint);
			}
			case "follow":
				return new Actions.Follow(target(rest));
			case "look":
				return new Actions.Look(target(rest));
			case "tp":
				return new Actions.Tp(target(rest));
			case "wait": {
				try {
					return new Actions.Wait(Double.parseDouble(rest.replace(',', '.')));
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("wait ждёт число секунд");
				}
			}
			case "say":
				if (rest.isEmpty()) throw new IllegalArgumentException("say: пустой текст");
				return new Actions.Say(rest);
			case "jump":
				return new Actions.Jump();
			case "swing":
				return new Actions.Swing();
			case "sneak":
				return new Actions.Sneak(onOff(rest));
			case "sprint":
				return new Actions.Sprint(onOff(rest));
			case "nametag":
				return new Actions.Nametag(onOff(rest));
			case "attack":
				return new Actions.Attack(rest);
			case "mine":
				return new Actions.Mine(target(rest));
			case "hold":
				if (rest.isEmpty()) throw new IllegalArgumentException("hold: укажите предмет");
				return new Actions.Equip(EquipmentSlot.MAINHAND, rest.split("\\s+")[0]);
			case "equip": {
				String[] t = rest.split("\\s+");
				if (t.length < 2) throw new IllegalArgumentException("equip <слот> <предмет>");
				return new Actions.Equip(slot(t[0]), t[1]);
			}
			case "play": {
				String[] t = rest.split("\\s+");
				if (rest.isEmpty()) throw new IllegalArgumentException("play <анимация> [loop] [relative]");
				boolean loop = false, relative = false;
				for (int k = 1; k < t.length; k++) {
					String o = t[k].toLowerCase(Locale.ROOT);
					if (o.equals("loop") || o.equals("цикл")) loop = true;
					else if (o.equals("relative") || o.equals("rel") || o.equals("относительно")) relative = true;
				}
				return new Actions.Play(t[0], loop, relative);
			}
			case "morph":
				if (rest.isEmpty()) throw new IllegalArgumentException("morph: укажите моба, ник или off");
				return new Actions.Morph(rest.split("\\s+")[0]);
			case "skin":
				if (rest.isEmpty()) throw new IllegalArgumentException("skin: укажите ник");
				return new Actions.Skin(rest.split("\\s+")[0]);
			default:
				throw new IllegalArgumentException("неизвестная команда «" + verb + "» (список: /actor help)");
		}
	}

	private static boolean onOff(String s) {
		String v = s.trim().toLowerCase(Locale.ROOT);
		if (v.isEmpty() || v.equals("on") || v.equals("true") || v.equals("вкл")) return true;
		if (v.equals("off") || v.equals("false") || v.equals("выкл")) return false;
		throw new IllegalArgumentException("ожидалось on или off");
	}

	private static EquipmentSlot slot(String s) {
		switch (s.toLowerCase(Locale.ROOT)) {
			case "mainhand", "hand":
				return EquipmentSlot.MAINHAND;
			case "offhand":
				return EquipmentSlot.OFFHAND;
			case "head", "helmet":
				return EquipmentSlot.HEAD;
			case "chest", "chestplate":
				return EquipmentSlot.CHEST;
			case "legs", "leggings":
				return EquipmentSlot.LEGS;
			case "feet", "boots":
				return EquipmentSlot.FEET;
			default:
				throw new IllegalArgumentException("слот: head, chest, legs, feet, mainhand, offhand");
		}
	}

	private static Target target(String rest) {
		String r = rest.trim();
		if (r.isEmpty()) throw new IllegalArgumentException("не указана цель (x y z, me или ник)");
		String[] t = r.split("\\s+");
		if (t.length == 3 && Target.isCoord(t[0]) && Target.isCoord(t[1]) && Target.isCoord(t[2])) {
			return new Target.Point(t[0], t[1], t[2]);
		}
		if (t.length == 1) {
			String n = t[0].toLowerCase(Locale.ROOT);
			if (n.equals("me") || n.equals("owner") || n.equals("я") || n.equals("мне")) return new Target.Owner();
			return new Target.Named(t[0]);
		}
		throw new IllegalArgumentException("цель: три координаты, me или ник");
	}
}
