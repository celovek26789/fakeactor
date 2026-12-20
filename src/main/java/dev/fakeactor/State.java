package dev.fakeactor;

import java.util.ArrayList;
import java.util.List;

/** Состояние, которое сервер отправляет меню на клиенте (в виде JSON). */
public class State {
	public List<ActorInfo> actors = new ArrayList<>();
	public List<AnimInfo> anims = new ArrayList<>();
	public List<Scene> scenes = new ArrayList<>();
	public String recording = "";
	public int recTicks;

	public static class ActorInfo {
		public String name = "";
		public double x, y, z;
		public String morph = "";
		public String playing = "";
		public boolean busy;
		public boolean nametag;
		public String mainhand = "", offhand = "", head = "", chest = "", legs = "", feet = "";
	}

	public static class AnimInfo {
		public String name = "";
		public int ticks;
	}
}
