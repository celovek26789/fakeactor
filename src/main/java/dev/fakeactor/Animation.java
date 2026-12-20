package dev.fakeactor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Записанное движение игрока: кадр на каждый тик. */
public class Animation {
	public static final int SNEAK = 1, SPRINT = 2, SWING = 4, GROUND = 8;

	public String name = "";
	/** x, y, z, yaw, pitch, headYaw, bodyYaw, flags */
	public List<double[]> frames = new ArrayList<>();
	/** тик -> предмет в основной руке (id) */
	public Map<Integer, String> items = new TreeMap<>();

	public int ticks() {
		return frames.size();
	}
}
