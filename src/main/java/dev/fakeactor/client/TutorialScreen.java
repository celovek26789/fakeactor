package dev.fakeactor.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Туториал на примере: на каждом шаге кнопки реально делают действие с демо-актёром «Demo»,
 * а мир виден над панелью. Открыть снова: меню (K) → «? Туториал».
 */
public class TutorialScreen extends Screen {
	public static int step = 0;
	private static final int LAST = 10;

	private static final String[] TITLES = {
			"Туториал на примере",
			"Шаг 1. Создаём актёра",
			"Шаг 2. Меняем скин",
			"Шаг 3. Превращаем в моба",
			"Шаг 4. Одеваем",
			"Шаг 5. Даём команды",
			"Шаг 6. Записываем движения",
			"Шаг 7. Актёр повторяет запись",
			"Шаг 8. Сцена из двух актёров",
			"Шаг 9. Камера по точкам",
			"Готово!"
	};
	private static final String[] TEXTS = {
			"Нажимайте кнопки: актёр Demo всё покажет прямо перед вами. Нужны читы в мире. Панель можно закрыть («Пропустить») и вернуться через меню на K.",
			"Нажмите кнопку. Актёр появится там, где вы стоите, и отойдёт в сторону. В меню на K это вкладка «Актёры», слева внизу.",
			"Скин берётся по нику игрока. В меню: страница «Вид», поле «Ник игрока для скина».",
			"Любого моба можно выбрать в меню: «Вид» → «Выбрать моба...». Здесь пробуем три кнопки.",
			"В меню: «Вид» → «Экипировка...» (там все предметы с поиском). Здесь быстрые примеры. Броню с моба лучше снимать.",
			"В меню: страница «Действия». Там кнопки и поле для обычного текста, например «подойди ко мне и скажи привет».",
			"Нажмите кнопку. Меню закроется на 5 секунд: ходите, прыгайте, приседайте, машите рукой. Потом туториал вернётся сам. В меню: вкладка «Анимации» → «Начать запись», остановка клавишей O.",
			"Запись, которую вы сделали, теперь играет актёр. Он повторяет вашу ходьбу от своего места. В меню: «Актёры» → «Анимация».",
			"Создадим второго актёра и сцену: оба повторяют вашу запись, второй стартует на 1,5 секунды позже. В меню: вкладка «Сцены».",
			"Нажмите первую кнопку: путь из двух точек от вашей позиции. Потом запустите. Точки в меню: вкладка «Камера», клавиша J добавляет точку. F1 прячет интерфейс.",
			"Это всё. Демо-актёров можно удалить кнопкой ниже. Туториал открывается снова из меню (K), кнопка «? Туториал». Удачных съёмок!"
	};

	private final Screen parent;

	public TutorialScreen(Screen parent) {
		super(Text.literal("Fake Actor — туториал"));
		this.parent = parent;
	}

	private int panelTop() {
		return height - 128;
	}

	private static boolean demoExists() {
		for (var a : ClientState.state.actors) if (a.name.equals("Demo")) return true;
		return false;
	}

	private static boolean animExists() {
		for (var a : ClientState.state.anims) if (a.name.equals("tut_demo")) return true;
		return false;
	}

	@Override
	protected void init() {
		int w = Math.min(440, width - 16);
		int x = (width - w) / 2;
		int by = panelTop() + 66;

		switch (step) {
			case 1 -> row(x, by, w, new String[]{"Создать актёра Demo"}, new Runnable[]{() -> {
				Cmd.send("actor spawn Demo");
				FakeActorClient.later(50, () -> Cmd.send("actor do Demo goto ~3 ~ ~2"));
			}});
			case 2 -> row(x, by, w, new String[]{"Скин: Notch", "Скин: jeb_", "Скин: Dream"}, new Runnable[]{
					() -> Cmd.send("actor run Demo skin Notch"),
					() -> Cmd.send("actor run Demo skin jeb_"),
					() -> Cmd.send("actor run Demo skin Dream")});
			case 3 -> row(x, by, w, new String[]{"В крипера", "В зомби", "Обратно в игрока"}, new Runnable[]{
					() -> Cmd.send("actor run Demo morph creeper"),
					() -> Cmd.send("actor run Demo morph zombie"),
					() -> Cmd.send("actor run Demo morph off")});
			case 4 -> row(x, by, w, new String[]{"Алмазный меч", "Железный шлем", "Снять всё"}, new Runnable[]{
					() -> Cmd.send("actor run Demo equip mainhand diamond_sword"),
					() -> Cmd.send("actor run Demo equip head iron_helmet"),
					() -> {
						Cmd.send("actor run Demo equip mainhand none");
						Cmd.send("actor run Demo equip head none");
					}});
			case 5 -> row(x, by, w, new String[]{"Ко мне", "Сказать «Привет»", "Прыжок", "Стоп"}, new Runnable[]{
					() -> Cmd.send("actor do Demo goto me"),
					() -> Cmd.send("actor do Demo say Привет!"),
					() -> Cmd.send("actor do Demo jump"),
					() -> Cmd.send("actor stop Demo")});
			case 6 -> row(x, by, w, new String[]{"● Записать 5 секунд"}, new Runnable[]{() -> {
				Cmd.send("actor record start tut_demo");
				MinecraftClient mc = MinecraftClient.getInstance();
				mc.setScreen(null);
				if (mc.player != null) mc.player.sendMessage(Text.literal("§aДвигайтесь 5 секунд: ходите, прыгайте, машите рукой!"), true);
				FakeActorClient.later(100, () -> {
					Cmd.send("actor record stop");
					step = 7;
					MinecraftClient.getInstance().setScreen(new TutorialScreen(null));
				});
			}});
			case 7 -> row(x, by, w, new String[]{"▶ Играть запись", "▶ По кругу", "■ Стоп"}, new Runnable[]{
					() -> Cmd.send("actor do Demo play tut_demo relative"),
					() -> Cmd.send("actor do Demo play tut_demo loop relative"),
					() -> Cmd.send("actor stop Demo")});
			case 8 -> row(x, by, w, new String[]{"Создать сцену", "▶ Играть сцену", "■ Стоп"}, new Runnable[]{() -> {
				Cmd.send("actor spawn Demo2");
				FakeActorClient.later(50, () -> {
					Cmd.send("actor run Demo2 tp me");
					Cmd.send("actor scene create tut_scene");
					Cmd.send("actor scene add tut_scene Demo tut_demo 0 false true");
					Cmd.send("actor scene add tut_scene Demo2 tut_demo 1.5 false true");
				});
			}, () -> Cmd.send("actor scene play tut_scene"), () -> Cmd.send("actor scene stop tut_scene")});
			case 9 -> row(x, by, w, new String[]{"Создать путь", "▶ Играть камеру"}, new Runnable[]{() -> {
				CamPath.CamPoint p1 = CamStore.pointFromPlayer();
				if (p1 == null) return;
				CamPath cp = CamStore.create("tut_cam");
				cp.points.clear();
				double yaw = Math.toRadians(p1.yaw);
				CamPath.CamPoint p2 = new CamPath.CamPoint(p1.x - Math.sin(yaw) * 8, p1.y + 3, p1.z + Math.cos(yaw) * 8, p1.yaw + 90f, 20f);
				p2.dur = 4;
				cp.points.add(p1);
				cp.points.add(p2);
				CamStore.save(cp);
				MenuScreen.selCam = "tut_cam";
			}, () -> {
				CamPath cp = CamStore.get("tut_cam");
				if (cp != null) {
					CameraPlayer.start(cp);
					MinecraftClient.getInstance().setScreen(null);
				}
			}});
			case LAST -> row(x, by, w, new String[]{"Удалить демо-актёров и записи"}, new Runnable[]{() -> {
				Cmd.send("actor remove Demo");
				Cmd.send("actor remove Demo2");
				Cmd.send("actor scene delete tut_scene");
				Cmd.send("actor anim delete tut_demo");
				CamStore.delete("tut_cam");
			}});
			default -> {
			}
		}

		// навигация
		int ny = height - 24;
		int cx = width / 2;
		ButtonWidget back = ButtonWidget.builder(Text.literal("◀ Назад"), b -> {
			step = Math.max(0, step - 1);
			clearAndInit();
		}).dimensions(cx - 150, ny, 90, 18).build();
		back.active = step > 0;
		addDrawableChild(back);
		boolean last = step >= LAST;
		addDrawableChild(ButtonWidget.builder(Text.literal(last ? "Готово" : "Далее ▶"), b -> {
			if (last) {
				step = 0;
				close();
			} else {
				step++;
				clearAndInit();
			}
		}).dimensions(cx - 45, ny, 90, 18).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Пропустить"), b -> close()).dimensions(cx + 60, ny, 90, 18).build());
	}

	private void row(int x, int y, int w, String[] labels, Runnable[] actions) {
		int n = labels.length;
		int gap = 4;
		int bw = (w - gap * (n - 1)) / n;
		for (int i = 0; i < n; i++) {
			final Runnable r = actions[i];
			addDrawableChild(ButtonWidget.builder(Text.literal(labels[i]), b -> r.run())
					.dimensions(x + i * (bw + gap), y, bw, 20).build());
		}
	}

	@Override
	public void renderBackground(DrawContext c, int mx, int my, float d) {
		// мир остаётся видимым
	}

	@Override
	public void render(DrawContext c, int mx, int my, float d) {
		int w = Math.min(440, width - 16);
		int x = (width - w) / 2;
		int top = panelTop();
		c.fill(x - 6, top - 6, x + w + 6, height - 30, 0xD0101010);
		c.fill(x - 6, top - 6, x + w + 6, top - 5, 0xFF808080);
		c.drawText(textRenderer, Text.literal("§e" + TITLES[step]), x, top, 0xFFFFFFFF, false);
		String right = (step + 1) + " / " + (LAST + 1);
		c.drawText(textRenderer, Text.literal("§7" + right), x + w - textRenderer.getWidth(right), top, 0xFFFFFFFF, false);
		int y = top + 13;
		List<OrderedText> lines = textRenderer.wrapLines(Text.literal(TEXTS[step]), w);
		for (OrderedText l : lines) {
			if (y > top + 60) break;
			c.drawText(textRenderer, l, x, y, 0xFFE0E0E0, false);
			y += 10;
		}
		String status = null;
		if (step == 1 && demoExists()) status = "§a✔ Demo уже в мире";
		if (step == 7 && !animExists()) status = "§cЗапись tut_demo не найдена: вернитесь на шаг 6";
		if (step == 7 && animExists()) status = "§a✔ Запись tut_demo готова";
		if (status != null) c.drawText(textRenderer, Text.literal(status), x, top + 52, 0xFFFFFFFF, false);
		super.render(c, mx, my, d);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		ClientSettings.markTutorialSeen();
	}

	@Override
	public void close() {
		client.setScreen(parent);
	}
}
