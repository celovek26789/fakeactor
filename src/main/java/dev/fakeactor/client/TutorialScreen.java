package dev.fakeactor.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/** Обучение при первом запуске. Открыть снова: меню (K) → кнопка «Туториал». */
public class TutorialScreen extends Screen {
	private static final String[][] PAGES = {
			{"Добро пожаловать в Fake Actor!",
					"Этот мод создаёт «актёров»: настоящих фейк-игроков, которыми удобно снимать видео.\n\n"
							+ "Актёры умеют ходить, говорить, драться, менять скин, превращаться в любого моба, повторять записанные вами движения и играть сцены. А ещё есть камера, летающая по точкам.\n\n"
							+ "Всё делается из меню, команды знать не нужно. Дальше коротко о главном."},
			{"Три клавиши",
					"K — открыть меню.\n"
							+ "J — добавить точку в выбранный путь камеры (меню открывать не нужно).\n"
							+ "O — остановить запись движений или камеру.\n\n"
							+ "Клавиши можно поменять в настройках управления, в разделе Fake Actor.\n\n"
							+ "Важно: в одиночном мире должны быть включены читы, иначе команды меню не сработают."},
			{"1. Создайте актёра",
					"Откройте меню (K), вкладка «Актёры». Слева внизу впишите имя и нажмите «Создать». Актёр появится там, где вы стоите.\n\n"
							+ "Если имя совпадает с ником реального игрока, актёр получит его скин. Другой скин можно поставить на странице «Вид»: впишите ник и нажмите «Скин».\n\n"
							+ "Создавать можно сколько угодно актёров."},
			{"2. Облик и экипировка",
					"Страница «Вид»:\n"
							+ "• «Выбрать моба...»: превратить актёра в зомби, крипера, свинью или любого другого моба.\n"
							+ "• «Вернуть вид игрока»: обратно в человека.\n"
							+ "• «Экипировка...»: выбор предметов в руки и броню из списка с поиском.\n\n"
							+ "Совет: перед превращением в моба снимите с актёра броню, иначе она будет видна поверх моба."},
			{"3. Команды актёру",
					"Страница «Действия»:\n"
							+ "• «Ко мне», «Идти ко мне», «За мной», «Стоп».\n"
							+ "• Поле с обычным текстом: например «подойди ко мне, скажи привет, превратись в крипера». Это работает и без ИИ-ключа.\n"
							+ "• Поле сценария: goto 10 64 10; wait 2; say Привет; attack hostile\n\n"
							+ "Актёр ходит по прямой и препятствия не обходит."},
			{"4. Запись движений",
					"Вкладка «Анимации»: впишите имя и нажмите «Начать запись». Меню закроется, а вы играйте сами: ходите, прыгайте, приседайте, машите рукой, меняйте предмет в руке. Идёт запись, вверху экрана горит REC.\n\n"
							+ "Клавиша O останавливает запись. Потом выберите актёра и анимацию, нажмите «Играть». Актёр повторит ваши движения, по кругу или один раз."},
			{"5. Сцены",
					"Вкладка «Сцены»: создайте сцену и добавляйте в неё актёров. Для каждого выберите анимацию и задержку старта.\n\n"
							+ "«Играть сцену» запускает всех сразу. Так снимаются драки, толпы и разговоры.\n\n"
							+ "Совет: включите в «Анимациях» запись вместе со сценой. Тогда вы записываете второго актёра, глядя на первого."},
			{"6. Камера",
					"Вкладка «Камера»: создайте путь и расставьте точки. Встаньте в нужное место и нажмите «+ Точка» или клавишу J. У каждой точки есть время: за сколько секунд камера до неё долетит.\n\n"
							+ "«Играть путь» плавно проведёт камеру по точкам. На это время вы автоматически становитесь наблюдателем. Для чистого кадра нажмите F1.\n\n"
							+ "Камеру можно запустить вместе со сценой."},
			{"Готово!",
					"Теперь вы знаете всё главное. Этот туториал можно открыть снова: меню (K) → кнопка «Туториал» справа вверху.\n\n"
							+ "Если что-то сломалось, пришлите файл logs/latest.log автору мода.\n\n"
							+ "Удачных съёмок!"}
	};

	private final Screen parent;
	private int page;

	public TutorialScreen(Screen parent) {
		super(Text.literal("Fake Actor — туториал"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int bw = 90;
		int y = height - 28;
		int cx = width / 2;
		ButtonWidget back = ButtonWidget.builder(Text.literal("◀ Назад"), b -> {
			page = Math.max(0, page - 1);
			clearAndInit();
		}).dimensions(cx - bw - 50, y, bw, 20).build();
		back.active = page > 0;
		addDrawableChild(back);
		boolean last = page == PAGES.length - 1;
		addDrawableChild(ButtonWidget.builder(Text.literal(last ? "Готово" : "Далее ▶"), b -> {
			if (last) close();
			else {
				page++;
				clearAndInit();
			}
		}).dimensions(cx + 50, y, bw, 20).build());
		if (!last) {
			addDrawableChild(ButtonWidget.builder(Text.literal("Пропустить"), b -> close()).dimensions(width - 98, 8, 90, 18).build());
		}
	}

	@Override
	public void render(DrawContext c, int mx, int my, float d) {
		c.fill(0, 0, width, height, 0xE8101010);
		int w = Math.min(380, width - 40);
		int x = (width - w) / 2;
		String[] p = PAGES[page];
		c.drawCenteredTextWithShadow(textRenderer, Text.literal("§e" + p[0]), width / 2, 20, 0xFFFFFFFF);
		int y = 44;
		for (String para : p[1].split("\n", -1)) {
			if (para.isEmpty()) {
				y += 6;
				continue;
			}
			List<OrderedText> lines = textRenderer.wrapLines(Text.literal(para), w);
			for (OrderedText l : lines) {
				c.drawText(textRenderer, l, x, y, 0xFFFFFFFF, false);
				y += 11;
			}
		}
		c.drawCenteredTextWithShadow(textRenderer, Text.literal("§7" + (page + 1) + " / " + PAGES.length), width / 2, height - 42, 0xFFFFFFFF);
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
