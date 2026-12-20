package dev.fakeactor;

import java.util.ArrayList;
import java.util.List;

/** Сцена: несколько актёров, у каждого своя анимация и задержка старта. */
public class Scene {
	public String name = "";
	public List<Entry> entries = new ArrayList<>();

	public static class Entry {
		public String actor = "";
		public String anim = "";
		public double delay;
		public boolean loop;
		public boolean relative;
	}
}
