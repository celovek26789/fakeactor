package dev.fakeactor.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Выбор из списка с поиском. */
public class PickerScreen extends Screen {
	private final Screen parent;
	private final List<String> options;
	private final Consumer<String> onPick;
	private final String heading;
	private final ListView lv = new ListView();
	private List<String> shown;
	private TextFieldWidget search;
	private String query = "";

	public PickerScreen(Screen parent, String title, List<String> options, Consumer<String> onPick) {
		super(Text.literal(title));
		this.parent = parent;
		this.heading = title;
		this.options = options;
		this.onPick = onPick;
		this.shown = options;
	}

	private void refilter() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		if (q.isEmpty()) {
			shown = options;
		} else {
			shown = new ArrayList<>();
			for (String o : options) if (o.toLowerCase(Locale.ROOT).contains(q)) shown.add(o);
		}
	}

	@Override
	protected void init() {
		int w = Math.min(260, width - 20);
		int x = (width - w) / 2;
		search = new TextFieldWidget(textRenderer, x, 28, w, 18, Text.literal("Поиск"));
		search.setPlaceholder(Text.literal("Поиск..."));
		search.setText(query);
		search.setChangedListener(s -> {
			query = s;
			refilter();
			lv.scroll = 0;
		});
		addDrawableChild(search);
		setInitialFocus(search);
		lv.set(x, 52, w, height - 52 - 30);
		addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close()).dimensions(x, height - 24, w, 18).build());
		refilter();
	}

	@Override
	public void render(DrawContext c, int mx, int my, float d) {
		c.fill(0, 0, width, height, 0xE0101010);
		c.drawCenteredTextWithShadow(textRenderer, Text.literal(heading), width / 2, 12, 0xFFFFFFFF);
		lv.render(c, textRenderer, shown, mx, my);
		super.render(c, mx, my, d);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		int i = lv.hit(mx, my, shown.size());
		if (i >= 0) {
			String v = shown.get(i);
			client.setScreen(parent);
			onPick.accept(v);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		return lv.scrolled(mx, my, v) || super.mouseScrolled(mx, my, h, v);
	}

	@Override
	public void close() {
		client.setScreen(parent);
	}
}
