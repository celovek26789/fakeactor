package dev.fakeactor;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Простой разбор русских фраз без ИИ и без ключа: «подойди ко мне, скажи привет, превратись в крипера». */
public final class OfflinePlanner {
	private OfflinePlanner() {
	}

	public record Result(List<String> lines, List<String> unknown) {
	}

	private static final LinkedHashMap<String, String> MOBS = new LinkedHashMap<>();

	static {
		String[][] m = {
				{"зомби", "zombie"}, {"скелет", "skeleton"}, {"крипер", "creeper"}, {"крипир", "creeper"},
				{"паук", "spider"}, {"эндермен", "enderman"}, {"эндер", "enderman"}, {"свин", "pig"},
				{"коров", "cow"}, {"куриц", "chicken"}, {"овц", "sheep"}, {"волк", "wolf"},
				{"житель", "villager"}, {"деревенск", "villager"}, {"голем", "iron_golem"}, {"ведьм", "witch"},
				{"слайм", "slime"}, {"лошад", "horse"}, {"кролик", "rabbit"}, {"летучую мышь", "bat"},
				{"призрак", "ghast"}, {"гаст", "ghast"}, {"блейз", "blaze"}, {"дракон", "ender_dragon"},
				{"вардена", "warden"}, {"варден", "warden"}, {"кошк", "cat"}, {"панд", "panda"},
				{"лягуш", "frog"}, {"утк", "chicken"}, {"осьминог", "squid"}, {"кальмар", "squid"},
				{"пчел", "bee"}, {"лису", "fox"}, {"лис", "fox"}, {"медвед", "polar_bear"}
		};
		for (String[] e : m) MOBS.put(e[0], e[1]);
	}

	private static String mobIn(String clause) {
		for (var e : MOBS.entrySet()) if (clause.contains(e.getKey())) return e.getValue();
		return null;
	}

	private static final Pattern SPLIT = Pattern.compile(
			"\\s*(?:,|\\.|!|;|\\n|\\bа потом\\b|\\bи потом\\b|\\bпотом\\b|\\bзатем\\b|\\bпосле этого\\b|\\bтогда\\b|\\bthen\\b)\\s*",
			Pattern.CASE_INSENSITIVE);
	private static final Pattern SAY = Pattern.compile("^(?:скажи|напиши|say)\\b[:\\s-]*(?:в чат[:\\s-]*)?[\"«]?(.*?)[\"»]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern WAIT = Pattern.compile("(?:жди|подожди|ждать|пауза|wait)\\D*(\\d+(?:[.,]\\d+)?)");
	private static final Pattern MORPH = Pattern.compile("(?:превратись|стань|морф|morph)\\s+(?:в\\s+)?(.+)");
	private static final Pattern SKIN = Pattern.compile("(?:скин|skin)\\s+(?:на\\s+)?(\\S+)");

	public static Result plan(String text) {
		List<String> lines = new ArrayList<>();
		List<String> unknown = new ArrayList<>();
		for (String raw : SPLIT.split(text.trim())) {
			String orig = raw.trim();
			if (orig.isEmpty()) continue;
			String c = orig.toLowerCase(Locale.ROOT);
			boolean fast = c.contains("бегом") || c.contains("беги") || c.contains("быстро") || c.contains("sprint");

			Matcher m = SAY.matcher(orig);
			if (m.matches()) {
				String s = m.group(1).trim();
				if (s.isEmpty()) unknown.add(orig);
				else lines.add("say " + s);
				continue;
			}
			if ((m = WAIT.matcher(c)).find()) {
				lines.add("wait " + m.group(1).replace(',', '.'));
				continue;
			}
			if (c.startsWith("жди") || c.startsWith("подожди") || c.startsWith("пауза")) {
				lines.add("wait 2");
				continue;
			}
			if ((m = MORPH.matcher(c)).find()) {
				String t = m.group(1).trim();
				if (t.matches("обратно|назад|человек.*|игрок.*|себя|нормальн.*|off")) {
					lines.add("morph off");
				} else {
					String mob = mobIn(t);
					if (mob != null) lines.add("morph " + mob);
					else if (t.matches("[a-z0-9_:]+")) lines.add("morph " + t);
					else unknown.add(orig);
				}
				continue;
			}
			if ((m = SKIN.matcher(orig.toLowerCase(Locale.ROOT))).find()) {
				// ник берём с исходным регистром
				Matcher mo = Pattern.compile("(?:скин|skin)\\s+(?:на\\s+)?(\\S+)", Pattern.CASE_INSENSITIVE).matcher(orig);
				if (mo.find()) {
					lines.add("skin " + mo.group(1));
					continue;
				}
			}
			if (c.contains("телепорт") || c.startsWith("тп")) {
				lines.add("tp me");
			} else if (c.contains("за мной") || c.contains("следуй") || c.contains("следить за мной")) {
				lines.add("follow me");
			} else if (c.contains("ко мне") || c.contains("подойди") || c.contains("иди сюда") || c.contains("беги сюда") || c.contains("come")) {
				lines.add("goto me" + (fast ? " sprint" : ""));
			} else if ((c.contains("посмотри") || c.contains("смотри")) && c.contains("меня")) {
				lines.add("look me");
			} else if (c.contains("атакуй") || c.contains("ударь") || c.contains("бей") || c.contains("убей")
					|| c.contains("напади") || c.contains("сражайся") || c.contains("дерись") || c.contains("драться")) {
				String mob = mobIn(c);
				if (mob != null) lines.add("attack " + mob);
				else if (c.contains("моб") || c.contains("монстр") || c.contains("враг")) lines.add("attack hostile");
				else lines.add("attack nearest");
			} else if (c.contains("прыгни") || c.contains("прыгай") || c.contains("прыжок") || c.contains("подпрыгни")) {
				lines.add("jump");
			} else if (c.contains("присяд") || c.contains("красть") || c.contains("пригнись")) {
				lines.add("sneak on");
			} else if (c.contains("встань") || c.contains("выпрямись")) {
				lines.add("sneak off");
			} else if (c.contains("помаши") || c.contains("взмахни") || c.contains("махни")) {
				lines.add("swing");
			} else if (c.contains("беги") || c.contains("бежать")) {
				lines.add("sprint on");
			} else {
				unknown.add(orig);
			}
		}
		return new Result(lines, unknown);
	}
}
