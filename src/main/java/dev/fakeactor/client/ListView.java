package dev.fakeactor.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/** Простой прокручиваемый список строк. */
public class ListView {
	public int x, y, w, h, scroll, selected = -1;
	public static final int ROW = 14;

	public void set(int x, int y, int w, int h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}

	public void render(DrawContext c, TextRenderer tr, List<String> rows, int mx, int my) {
		c.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF505050);
		c.fill(x, y, x + w, y + h, 0xFF101010);
		int max = Math.max(0, rows.size() * ROW - h);
		scroll = MathHelper.clamp(scroll, 0, max);
		c.enableScissor(x, y, x + w, y + h);
		for (int i = 0; i < rows.size(); i++) {
			int ry = y + i * ROW - scroll;
			if (ry + ROW < y || ry > y + h) continue;
			boolean hov = mx >= x && mx < x + w && my >= Math.max(ry, y) && my < Math.min(ry + ROW, y + h);
			if (i == selected) c.fill(x, ry, x + w, ry + ROW, 0xFF2F6F2F);
			else if (hov) c.fill(x, ry, x + w, ry + ROW, 0x40FFFFFF);
			c.drawText(tr, tr.trimToWidth(rows.get(i), w - 6), x + 3, ry + 3, 0xFFFFFFFF, false);
		}
		c.disableScissor();
	}

	/** Индекс строки под курсором; -2 если курсор вне списка, -1 если пусто. */
	public int hit(double mx, double my, int count) {
		if (mx < x || mx >= x + w || my < y || my >= y + h) return -2;
		int i = (int) ((my - y + scroll) / ROW);
		return i >= 0 && i < count ? i : -1;
	}

	public boolean scrolled(double mx, double my, double amount) {
		if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
		scroll -= (int) (amount * ROW * 2);
		if (scroll < 0) scroll = 0;
		return true;
	}
}
