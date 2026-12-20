package dev.fakeactor.client;

import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** Путь камеры: точки позиции/поворота, между ними плавная (Catmull-Rom) или линейная интерполяция. */
public class CamPath {
	public String name = "";
	public boolean smooth = true;
	public List<CamPoint> points = new ArrayList<>();

	public static class CamPoint {
		public double x, y, z;
		public float yaw, pitch;
		/** секунд на путь от предыдущей точки до этой */
		public double dur = 2.0;

		public CamPoint() {
		}

		public CamPoint(double x, double y, double z, float yaw, float pitch) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.pitch = pitch;
		}
	}

	public double total() {
		double t = 0;
		for (int i = 1; i < points.size(); i++) t += Math.max(0.05, points.get(i).dur);
		return t;
	}

	private static double cr(double p0, double p1, double p2, double p3, double u) {
		return 0.5 * ((2 * p1) + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u + (-p0 + 3 * p1 - 3 * p2 + p3) * u * u * u);
	}

	/** x, y, z, yaw, pitch в момент t (секунды от начала). */
	public double[] sample(double t) {
		int n = points.size();
		CamPoint f = points.get(0);
		if (n == 1) return new double[]{f.x, f.y, f.z, f.yaw, f.pitch};
		double acc = 0;
		int seg = n - 2;
		double u = 1;
		for (int i = 0; i < n - 1; i++) {
			double d = Math.max(0.05, points.get(i + 1).dur);
			if (t <= acc + d || i == n - 2) {
				seg = i;
				u = MathHelper.clamp((t - acc) / d, 0, 1);
				break;
			}
			acc += d;
		}
		CamPoint p0 = points.get(Math.max(seg - 1, 0));
		CamPoint p1 = points.get(seg);
		CamPoint p2 = points.get(seg + 1);
		CamPoint p3 = points.get(Math.min(seg + 2, n - 1));
		double y1 = p1.yaw;
		double y2 = y1 + MathHelper.wrapDegrees(p2.yaw - y1);
		double y0 = y1 + MathHelper.wrapDegrees(p0.yaw - y1);
		double y3 = y2 + MathHelper.wrapDegrees(p3.yaw - y2);
		if (smooth) {
			return new double[]{
					cr(p0.x, p1.x, p2.x, p3.x, u), cr(p0.y, p1.y, p2.y, p3.y, u), cr(p0.z, p1.z, p2.z, p3.z, u),
					cr(y0, y1, y2, y3, u), cr(p0.pitch, p1.pitch, p2.pitch, p3.pitch, u)};
		}
		return new double[]{
				p1.x + (p2.x - p1.x) * u, p1.y + (p2.y - p1.y) * u, p1.z + (p2.z - p1.z) * u,
				y1 + (y2 - y1) * u, p1.pitch + (p2.pitch - p1.pitch) * u};
	}
}
