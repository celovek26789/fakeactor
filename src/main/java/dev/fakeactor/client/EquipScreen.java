package dev.fakeactor.client;

import dev.fakeactor.State;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Редактор экипировки актёра: слот слева, сетка всех предметов справа. */
public class EquipScreen extends Screen {
	private static final String[] SLOTS = {"mainhand", "offhand", "head", "chest", "legs", "feet"};
	private static final String[] LABELS = {"Правая рука", "Левая рука", "Голова", "Грудь", "Ноги", "Ботинки"};
	private static List<ItemStack> ALL;

	private final Screen parent;
	private final String actor;
	private int slot = 0;
	private TextFieldWidget search;
	private String query = "";
	private List<ItemStack> shown = new ArrayList<>();
	private int scrollRow;
	private int gx, gy, cols, rows;
	private static final int CELL = 20;

	public EquipScreen(Screen parent, String actor) {
		super(Text.literal("Экипировка: " + actor));
		this.parent = parent;
		this.actor = actor;
		if (ALL == null) {
			ALL = new ArrayList<>();
			for (Item it : Registries.ITEM) {
				if (it != Items.AIR) ALL.add(new ItemStack(it));
			}
		}
	}

	private void refilter() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		shown = new ArrayList<>();
		for (ItemStack s : ALL) {
			if (q.isEmpty()
					|| Registries.ITEM.getId(s.getItem()).getPath().contains(q)
					|| s.getName().getString().toLowerCase(Locale.ROOT).contains(q)) {
				shown.add(s);
			}
		}
		scrollRow = 0;
	}

	private String equipped(State.ActorInfo a, int i) {
		if (a == null) return "";
		return switch (i) {
			case 0 -> a.mainhand;
			case 1 -> a.offhand;
			case 2 -> a.head;
			case 3 -> a.chest;
			case 4 -> a.legs;
			default -> a.feet;
		};
	}

	private State.ActorInfo info() {
		for (State.ActorInfo a : ClientState.state.actors) if (a.name.equalsIgnoreCase(actor)) return a;
		return null;
	}

	@Override
	protected void init() {
		for (int i = 0; i < SLOTS.length; i++) {
			final int idx = i;
			String label = (i == slot ? "§e▶ " : "") + LABELS[i];
			addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
				slot = idx;
				clearAndInit();
			}).dimensions(8, 30 + i * 24, 96, 20).build());
		}
		addDrawableChild(ButtonWidget.builder(Text.literal("Очистить слот"), b ->
				Cmd.send("actor run " + actor + " equip " + SLOTS[slot] + " none")).dimensions(8, 30 + 6 * 24 + 6, 120, 18).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close()).dimensions(8, height - 26, 120, 18).build());

		gx = 140;
		gy = 54;
		search = new TextFieldWidget(textRenderer, gx, 28, Math.max(60, width - gx - 8), 18, Text.literal("Поиск"));
		search.setPlaceholder(Text.literal("Поиск предмета..."));
		search.setText(query);
		search.setChangedListener(s -> {
			query = s;
			refilter();
		});
		addDrawableChild(search);
		cols = Math.max(1, (width - gx - 8) / CELL);
		rows = Math.max(1, (height - gy - 8) / CELL);
		refilter();
	}

	@Override
	public void render(DrawContext c, int mx, int my, float d) {
		c.fill(0, 0, width, height, 0xE0101010);
		c.drawText(textRenderer, "Актёр: " + actor, 8, 12, 0xFFFFFFFF, false);
		State.ActorInfo a = info();
		// что сейчас надето
		for (int i = 0; i < SLOTS.length; i++) {
			String path = equipped(a, i);
			if (!path.isEmpty()) {
				Item it = Registries.ITEM.get(Identifier.of("minecraft", path));
				c.drawItem(new ItemStack(it), 108, 32 + i * 24);
			}
		}
		super.render(c, mx, my, d);

		int maxRow = Math.max(0, (shown.size() + cols - 1) / cols - rows);
		scrollRow = Math.max(0, Math.min(scrollRow, maxRow));
		ItemStack hover = null;
		for (int r = 0; r < rows; r++) {
			for (int col = 0; col < cols; col++) {
				int idx = (scrollRow + r) * cols + col;
				if (idx >= shown.size()) break;
				int x = gx + col * CELL, y = gy + r * CELL;
				boolean hov = mx >= x && mx < x + CELL && my >= y && my < y + CELL;
				if (hov) {
					c.fill(x, y, x + CELL, y + CELL, 0x60FFFFFF);
					hover = shown.get(idx);
				}
				c.drawItem(shown.get(idx), x + 2, y + 2);
			}
		}
		if (hover != null) c.drawItemTooltip(textRenderer, hover, mx, my);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		if (mx >= gx && my >= gy) {
			int col = (int) ((mx - gx) / CELL), r = (int) ((my - gy) / CELL);
			if (col < cols && r < rows) {
				int idx = (scrollRow + r) * cols + col;
				if (idx >= 0 && idx < shown.size()) {
					Cmd.send("actor run " + actor + " equip " + SLOTS[slot] + " " + Registries.ITEM.getId(shown.get(idx).getItem()));
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scrollRow -= (int) Math.signum(v);
		return true;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		client.setScreen(parent);
	}
}
