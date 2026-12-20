package dev.fakeactor.client;

import dev.fakeactor.Scene;
import dev.fakeactor.State;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Главное меню Fake Actor (клавиша K). */
public class MenuScreen extends Screen {
	enum Tab {
		ACTORS("Актёры"), ANIMS("Анимации"), SCENES("Сцены"), CAMERA("Камера");
		final String title;

		Tab(String t) {
			title = t;
		}
	}

	enum Page {
		LOOK("Вид"), ACT("Действия"), ANIM("Анимация");
		final String title;

		Page(String t) {
			title = t;
		}
	}

	static Tab tab = Tab.ACTORS;
	static Page page = Page.LOOK;
	static String selActor = "", selAnim = "", selScene = "", selCam = "", sceneCam = "", sceneActor = "", sceneAnim = "";
	static int selEntry = -1, selPoint = -1;
	static boolean loop = false, relative = true, recWithScene = false, sceneLoop = false, sceneRel = true;
	static String tSpawn = "", tSkin = "", tMorph = "", tPrompt = "", tScript = "", tRec = "", tSceneNew = "",
			tDelay = "0", tCamNew = "", tDur = "2";

	private final ListView listA = new ListView(), listB = new ListView();
	private int px, pw, top;

	public MenuScreen() {
		super(Text.literal("Fake Actor"));
	}

	// ---------------------------------------------------------------- помощники

	private static String san(String s) {
		return s.trim().replaceAll("[^A-Za-z0-9_.\\-]", "_");
	}

	private static State st() {
		return ClientState.state;
	}

	private static State.ActorInfo actorInfo(String n) {
		for (State.ActorInfo a : st().actors) if (a.name.equalsIgnoreCase(n)) return a;
		return null;
	}

	private static List<String> animNames() {
		List<String> l = new ArrayList<>();
		for (State.AnimInfo a : st().anims) l.add(a.name);
		return l;
	}

	private static List<String> actorNames() {
		List<String> l = new ArrayList<>();
		for (State.ActorInfo a : st().actors) l.add(a.name);
		return l;
	}

	private static List<String> mobList() {
		List<String> l = new ArrayList<>();
		for (EntityType<?> t : Registries.ENTITY_TYPE) {
			if (t.getSpawnGroup() != SpawnGroup.MISC) l.add(Registries.ENTITY_TYPE.getId(t).getPath());
		}
		Collections.sort(l);
		return l;
	}

	private ButtonWidget add(int x, int y, int w, int h, String label, Runnable r) {
		return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> r.run()).dimensions(x, y, w, h).build());
	}

	private TextFieldWidget field(int x, int y, int w, String hint, String val, Consumer<String> onChange) {
		TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(hint));
		f.setMaxLength(240);
		f.setPlaceholder(Text.literal(hint).formatted(Formatting.GRAY));
		f.setText(val);
		f.setChangedListener(onChange);
		addDrawableChild(f);
		return f;
	}

	private static String onOff(boolean b) {
		return b ? "вкл" : "выкл";
	}

	private void pick(String title, List<String> options, Consumer<String> then) {
		client.setScreen(new PickerScreen(this, title, options, then));
	}

	// ---------------------------------------------------------------- построение

	@Override
	protected void init() {
		top = 30;
		int lw = Math.min(140, width / 3);
		listA.set(8, top, lw, Math.max(40, height - top - 56));
		px = 8 + lw + 10;
		pw = Math.max(100, width - px - 8);

		int tw = Math.min(92, (width - 100) / 4 - 4);
		int x = 8;
		for (Tab t : Tab.values()) {
			final Tab tt = t;
			add(x, 6, tw, 18, (t == tab ? "§e" : "") + t.title, () -> {
				tab = tt;
				clearAndInit();
			});
			x += tw + 4;
		}
		add(width - 78, 6, 70, 18, "? Туториал", () -> client.setScreen(new TutorialScreen(this)));
		switch (tab) {
			case ACTORS -> buildActors();
			case ANIMS -> buildAnims();
			case SCENES -> buildScenes();
			case CAMERA -> buildCamera();
		}
	}

	private void buildActors() {
		int ly = listA.y + listA.h + 6;
		field(listA.x, ly, listA.w - 62, "Имя нового актёра", tSpawn, s -> tSpawn = s);
		add(listA.x + listA.w - 58, ly, 58, 18, "Создать", () -> {
			String n = san(tSpawn);
			if (n.length() > 16) n = n.substring(0, 16);
			if (!n.isEmpty()) {
				Cmd.send("actor spawn " + n);
				tSpawn = "";
				selActor = n;
				clearAndInit();
			}
		});
		add(listA.x, ly + 22, listA.w, 18, "Удалить выбранного", () -> {
			if (!selActor.isEmpty()) Cmd.send("actor remove " + selActor);
		});

		int sw = Math.min(100, (pw - 8) / 3);
		int sx = px;
		for (Page p : Page.values()) {
			final Page pp = p;
			add(sx, top, sw, 18, (p == page ? "§e" : "") + p.title, () -> {
				page = pp;
				clearAndInit();
			});
			sx += sw + 4;
		}
		if (selActor.isEmpty()) return;
		final String a = selActor;
		int y = top + 28;
		switch (page) {
			case LOOK -> {
				field(px, y, pw - 66, "Ник игрока для скина", tSkin, s -> tSkin = s);
				add(px + pw - 62, y, 62, 18, "Скин", () -> {
					if (!tSkin.isBlank()) Cmd.send("actor run " + a + " skin " + tSkin.trim());
				});
				y += 24;
				add(px, y, pw / 2 - 2, 18, "Выбрать моба...", () ->
						pick("Превратить в моба", mobList(), m -> Cmd.send("actor run " + a + " morph " + m)));
				add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "Вернуть вид игрока", () -> Cmd.send("actor run " + a + " morph off"));
				y += 24;
				field(px, y, pw - 66, "Моб или ник игрока", tMorph, s -> tMorph = s);
				add(px + pw - 62, y, 62, 18, "Морф", () -> {
					if (!tMorph.isBlank()) Cmd.send("actor run " + a + " morph " + tMorph.trim());
				});
				y += 24;
				State.ActorInfo ai = actorInfo(a);
				boolean visible = ai != null && ai.nametag;
				add(px, y, pw / 2 - 2, 18, "Ник над головой: " + onOff(visible), () ->
						Cmd.send("actor run " + a + " nametag " + (visible ? "off" : "on")));
				add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "Экипировка...", () -> client.setScreen(new EquipScreen(this, a)));
			}
			case ACT -> {
				int bw = (pw - 6) / 4;
				add(px, y, bw, 18, "Ко мне (тп)", () -> Cmd.send("actor run " + a + " tp me"));
				add(px + bw + 2, y, bw, 18, "Идти ко мне", () -> Cmd.send("actor do " + a + " goto me"));
				add(px + 2 * (bw + 2), y, bw, 18, "За мной", () -> Cmd.send("actor do " + a + " follow me"));
				add(px + 3 * (bw + 2), y, bw, 18, "Стоп", () -> Cmd.send("actor stop " + a));
				y += 26;
				field(px, y, pw - 84, "Что делать (обычным текстом)", tPrompt, s -> tPrompt = s);
				add(px + pw - 80, y, 80, 18, "Выполнить", () -> {
					if (!tPrompt.isBlank()) Cmd.send("actor ai " + a + " " + tPrompt.trim());
				});
				y += 24;
				field(px, y, pw - 84, "Сценарий: goto 10 64 10; wait 2; say Привет", tScript, s -> tScript = s);
				add(px + pw - 80, y, 80, 18, "Выполнить", () -> {
					if (!tScript.isBlank()) Cmd.send("actor do " + a + " " + tScript.trim());
				});
			}
			case ANIM -> {
				add(px, y, pw, 18, "Анимация: " + (selAnim.isEmpty() ? "выбрать..." : selAnim), () ->
						pick("Анимация", animNames(), s -> selAnim = s));
				y += 24;
				add(px, y, pw / 2 - 2, 18, "Цикл: " + onOff(loop), () -> {
					loop = !loop;
					clearAndInit();
				});
				add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "От места актёра: " + onOff(relative), () -> {
					relative = !relative;
					clearAndInit();
				});
				y += 24;
				add(px, y, pw / 2 - 2, 18, "▶ Играть", () -> playAnim(a));
				add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "■ Стоп", () -> Cmd.send("actor stop " + a));
			}
		}
	}

	private void playAnim(String actor) {
		if (selAnim.isEmpty()) return;
		Cmd.send("actor do " + actor + " play " + selAnim + (loop ? " loop" : "") + (relative ? " relative" : ""));
	}

	private void buildAnims() {
		int y = top;
		field(px, y, pw, "Имя новой записи (латиница)", tRec, s -> tRec = s);
		y += 22;
		add(px, y, pw / 2 - 2, 18, "● Начать запись", () -> {
			String n = san(tRec);
			if (n.isEmpty()) return;
			Cmd.send("actor record start " + n + (recWithScene && !selScene.isEmpty() ? " " + selScene : ""));
			onClose();
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "■ Остановить запись", () -> Cmd.send("actor record stop"));
		y += 22;
		add(px, y, pw, 18, "Вместе со сценой «" + (selScene.isEmpty() ? "—" : selScene) + "»: " + onOff(recWithScene), () -> {
			recWithScene = !recWithScene;
			clearAndInit();
		});
		y += 30;
		add(px, y, pw, 18, "Проиграть актёру: " + (selActor.isEmpty() ? "выбрать..." : selActor), () ->
				pick("Актёр", actorNames(), s -> selActor = s));
		y += 22;
		add(px, y, pw / 2 - 2, 18, "Цикл: " + onOff(loop), () -> {
			loop = !loop;
			clearAndInit();
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "От места актёра: " + onOff(relative), () -> {
			relative = !relative;
			clearAndInit();
		});
		y += 22;
		add(px, y, pw / 2 - 2, 18, "▶ Играть «" + (selAnim.isEmpty() ? "—" : selAnim) + "»", () -> {
			if (!selActor.isEmpty()) playAnim(selActor);
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "Удалить анимацию", () -> {
			if (!selAnim.isEmpty()) {
				Cmd.send("actor anim delete " + selAnim);
				selAnim = "";
				clearAndInit();
			}
		});
	}

	private Scene curScene() {
		for (Scene s : st().scenes) if (s.name.equals(selScene)) return s;
		return null;
	}

	private void buildScenes() {
		int ly = listA.y + listA.h + 6;
		field(listA.x, ly, listA.w - 62, "Имя сцены", tSceneNew, s -> tSceneNew = s);
		add(listA.x + listA.w - 58, ly, 58, 18, "Создать", () -> {
			String n = san(tSceneNew);
			if (!n.isEmpty()) {
				Cmd.send("actor scene create " + n);
				selScene = n;
				tSceneNew = "";
				clearAndInit();
			}
		});
		add(listA.x, ly + 22, listA.w, 18, "Удалить сцену", () -> {
			if (!selScene.isEmpty()) {
				Cmd.send("actor scene delete " + selScene);
				selScene = "";
				clearAndInit();
			}
		});
		listB.set(px, top, pw, 62);
		if (selScene.isEmpty()) return;
		int y = top + 68;
		add(px, y, pw / 2 - 2, 18, "Актёр: " + (sceneActor.isEmpty() ? "выбрать..." : sceneActor), () ->
				pick("Актёр", actorNames(), s -> sceneActor = s));
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "Анимация: " + (sceneAnim.isEmpty() ? "выбрать..." : sceneAnim), () ->
				pick("Анимация", animNames(), s -> sceneAnim = s));
		y += 22;
		field(px, y, 54, "Задержка, с", tDelay, s -> tDelay = s);
		add(px + 58, y, (pw - 58) / 2 - 2, 18, "Цикл: " + onOff(sceneLoop), () -> {
			sceneLoop = !sceneLoop;
			clearAndInit();
		});
		add(px + 58 + (pw - 58) / 2, y, (pw - 58) / 2, 18, "От места: " + onOff(sceneRel), () -> {
			sceneRel = !sceneRel;
			clearAndInit();
		});
		y += 22;
		add(px, y, pw / 2 - 2, 18, "+ Добавить в сцену", () -> {
			if (sceneActor.isEmpty() || sceneAnim.isEmpty()) return;
			double d = 0;
			try {
				d = Math.max(0, Double.parseDouble(tDelay.replace(',', '.').trim()));
			} catch (Exception ignored) {
			}
			Cmd.send("actor scene add " + selScene + " " + sceneActor + " " + sceneAnim + " " + d + " " + sceneLoop + " " + sceneRel);
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "Убрать выбранную строку", () -> {
			if (selEntry >= 0) {
				Cmd.send("actor scene remove " + selScene + " " + selEntry);
				selEntry = -1;
			}
		});
		y += 26;
		add(px, y, pw, 18, "Камера со сценой: " + (sceneCam.isEmpty() ? "нет" : sceneCam), () -> {
			List<String> l = new ArrayList<>();
			l.add("— нет —");
			for (CamPath c : CamStore.all()) l.add(c.name);
			pick("Путь камеры", l, s -> sceneCam = s.startsWith("—") ? "" : s);
		});
		y += 22;
		add(px, y, pw / 2 - 2, 18, "▶ Играть сцену", () -> {
			Cmd.send("actor scene play " + selScene);
			if (!sceneCam.isEmpty()) {
				CameraPlayer.start(CamStore.get(sceneCam));
				onClose();
			}
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "■ Стоп", () -> {
			Cmd.send("actor scene stop " + selScene);
			CameraPlayer.stop();
		});
	}

	private CamPath curCam() {
		return selCam.isEmpty() ? null : CamStore.get(selCam);
	}

	private void buildCamera() {
		int ly = listA.y + listA.h + 6;
		field(listA.x, ly, listA.w - 62, "Имя пути", tCamNew, s -> tCamNew = s);
		add(listA.x + listA.w - 58, ly, 58, 18, "Создать", () -> {
			String n = san(tCamNew);
			if (!n.isEmpty()) {
				CamStore.create(n);
				selCam = n;
				selPoint = -1;
				tCamNew = "";
				clearAndInit();
			}
		});
		add(listA.x, ly + 22, listA.w, 18, "Удалить путь", () -> {
			if (!selCam.isEmpty()) {
				CamStore.delete(selCam);
				selCam = "";
				selPoint = -1;
				clearAndInit();
			}
		});
		listB.set(px, top, pw, 74);
		CamPath cp = curCam();
		if (cp == null) return;
		int y = top + 80;
		int bw = (pw - 6) / 4;
		add(px, y, bw, 18, "+ Точка", () -> {
			CamPath.CamPoint p = CamStore.pointFromPlayer();
			if (p != null) {
				cp.points.add(p);
				CamStore.save(cp);
				selPoint = cp.points.size() - 1;
			}
		});
		add(px + (bw + 2), y, bw, 18, "Заменить", () -> {
			CamPath.CamPoint p = CamStore.pointFromPlayer();
			if (p != null && selPoint >= 0 && selPoint < cp.points.size()) {
				p.dur = cp.points.get(selPoint).dur;
				cp.points.set(selPoint, p);
				CamStore.save(cp);
			}
		});
		add(px + 2 * (bw + 2), y, bw, 18, "Перейти", () -> {
			if (selPoint >= 0 && selPoint < cp.points.size()) {
				CamPath.CamPoint p = cp.points.get(selPoint);
				double eye = client.player == null ? 1.62 : client.player.getEyeY() - client.player.getY();
				Cmd.send("tp @s " + p.x + " " + (p.y - eye) + " " + p.z + " " + p.yaw + " " + p.pitch);
			}
		});
		add(px + 3 * (bw + 2), y, bw, 18, "Удалить", () -> {
			if (selPoint >= 0 && selPoint < cp.points.size()) {
				cp.points.remove(selPoint);
				CamStore.save(cp);
				selPoint = -1;
			}
		});
		y += 24;
		field(px, y, 54, "Время, с", tDur, s -> tDur = s);
		add(px + 58, y, pw - 58, 18, "Применить время к выбранной точке", () -> {
			if (selPoint >= 0 && selPoint < cp.points.size()) {
				try {
					cp.points.get(selPoint).dur = Math.max(0.05, Double.parseDouble(tDur.replace(',', '.').trim()));
					CamStore.save(cp);
				} catch (Exception ignored) {
				}
			}
		});
		y += 24;
		add(px, y, pw, 18, "Плавное движение: " + onOff(cp.smooth), () -> {
			cp.smooth = !cp.smooth;
			CamStore.save(cp);
			clearAndInit();
		});
		y += 24;
		add(px, y, pw / 2 - 2, 18, "▶ Играть путь", () -> {
			if (cp.points.size() >= 1) {
				CameraPlayer.start(cp);
				onClose();
			}
		});
		add(px + pw / 2 + 2, y, pw / 2 - 2, 18, "■ Стоп", CameraPlayer::stop);
	}

	// ---------------------------------------------------------------- отрисовка

	private List<String> rowsA() {
		List<String> r = new ArrayList<>();
		switch (tab) {
			case ACTORS -> {
				for (State.ActorInfo a : st().actors) {
					r.add(a.name + (a.morph.isEmpty() ? "" : " [" + a.morph + "]") + (a.playing.isEmpty() ? "" : " ▶"));
				}
			}
			case ANIMS -> {
				for (State.AnimInfo a : st().anims) r.add(a.name + "  (" + String.format("%.1f", a.ticks / 20.0) + " с)");
			}
			case SCENES -> {
				for (Scene s : st().scenes) r.add(s.name + "  (" + s.entries.size() + ")");
			}
			case CAMERA -> {
				for (CamPath c : CamStore.all()) r.add(c.name + "  (" + c.points.size() + ")");
			}
		}
		return r;
	}

	private List<String> rowsB() {
		List<String> r = new ArrayList<>();
		if (tab == Tab.SCENES) {
			Scene s = curScene();
			if (s != null) {
				for (int i = 0; i < s.entries.size(); i++) {
					Scene.Entry e = s.entries.get(i);
					r.add((i + 1) + ". " + e.actor + " — " + e.anim + "  +" + e.delay + " с" + (e.loop ? ", цикл" : "") + (e.relative ? ", от места" : ""));
				}
			}
		} else if (tab == Tab.CAMERA) {
			CamPath c = curCam();
			if (c != null) {
				for (int i = 0; i < c.points.size(); i++) {
					CamPath.CamPoint p = c.points.get(i);
					r.add("#" + (i + 1) + "  " + Math.round(p.x) + " " + Math.round(p.y) + " " + Math.round(p.z)
							+ (i == 0 ? "" : "  за " + p.dur + " с"));
				}
			}
		}
		return r;
	}

	private boolean hasListB() {
		return tab == Tab.SCENES && !selScene.isEmpty() || tab == Tab.CAMERA && curCam() != null;
	}

	private int indexOfSelection(List<String> a) {
		switch (tab) {
			case ACTORS -> {
				for (int i = 0; i < st().actors.size(); i++) if (st().actors.get(i).name.equals(selActor)) return i;
			}
			case ANIMS -> {
				for (int i = 0; i < st().anims.size(); i++) if (st().anims.get(i).name.equals(selAnim)) return i;
			}
			case SCENES -> {
				for (int i = 0; i < st().scenes.size(); i++) if (st().scenes.get(i).name.equals(selScene)) return i;
			}
			case CAMERA -> {
				List<CamPath> l = CamStore.all();
				for (int i = 0; i < l.size(); i++) if (l.get(i).name.equals(selCam)) return i;
			}
		}
		return -1;
	}

	@Override
	public void render(DrawContext c, int mx, int my, float d) {
		c.fill(0, 0, width, height, 0xE0101010);
		List<String> a = rowsA();
		listA.selected = indexOfSelection(a);
		listA.render(c, textRenderer, a, mx, my);
		if (hasListB()) {
			listB.selected = tab == Tab.SCENES ? selEntry : selPoint;
			listB.render(c, textRenderer, rowsB(), mx, my);
		}
		super.render(c, mx, my, d);

		// подсказки и статус
		int ty = height - 12;
		String status;
		if (!st().recording.isEmpty()) status = "§c● Запись: " + st().recording + " (" + String.format("%.1f", st().recTicks / 20.0) + " с)";
		else if (ClientState.state.actors.isEmpty() && tab == Tab.ACTORS) status = "§7Создайте актёра слева внизу. Клавиши: K меню, J точка камеры, O стоп";
		else status = "§7K — меню, J — точка камеры, O — стоп записи/камеры";
		c.drawText(textRenderer, Text.literal(status), px, ty, 0xFFFFFFFF, false);
		if (tab == Tab.ACTORS && selActor.isEmpty()) {
			c.drawText(textRenderer, "Выберите актёра в списке слева", px, top + 28, 0xFFAAAAAA, false);
		}
		if (tab == Tab.ANIMS) {
			c.drawText(textRenderer, "Нажмите «Начать запись»: меню закроется, играйте. O — стоп.", px, top + 70, 0xFFAAAAAA, false);
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		List<String> a = rowsA();
		int i = listA.hit(mx, my, a.size());
		if (i >= 0) {
			switch (tab) {
				case ACTORS -> selActor = st().actors.get(i).name;
				case ANIMS -> selAnim = st().anims.get(i).name;
				case SCENES -> {
					selScene = st().scenes.get(i).name;
					selEntry = -1;
				}
				case CAMERA -> {
					selCam = CamStore.all().get(i).name;
					selPoint = -1;
				}
			}
			clearAndInit();
			return true;
		}
		if (hasListB()) {
			List<String> b = rowsB();
			int j = listB.hit(mx, my, b.size());
			if (j >= 0) {
				if (tab == Tab.SCENES) {
					selEntry = j;
				} else {
					selPoint = j;
					CamPath cp = curCam();
					if (cp != null) tDur = String.valueOf(cp.points.get(j).dur);
					clearAndInit();
				}
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (listA.scrolled(mx, my, v)) return true;
		if (hasListB() && listB.scrolled(mx, my, v)) return true;
		return super.mouseScrolled(mx, my, h, v);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	/** Закрыть меню (например, перед записью или съёмкой). */
	public void onClose() {
		client.setScreen(null);
	}
}
