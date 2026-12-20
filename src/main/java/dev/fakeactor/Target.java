package dev.fakeactor;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Цель для goto / look / follow / tp: точка, хозяин («me») или игрок по нику. */
public abstract class Target {
	/** Позиция ног или null, если цели нет. */
	public abstract Vec3d feet(ActorPlayer a);

	/** Точка, куда смотреть (у игроков — глаза). */
	public Vec3d eyes(ActorPlayer a) {
		return feet(a);
	}

	public boolean isEntity() {
		return false;
	}

	public BlockPos block(ActorPlayer a) {
		Vec3d v = feet(a);
		return v == null ? null : BlockPos.ofFloored(v);
	}

	public static final String COORD = "(~(-?\\d+(\\.\\d+)?)?|-?\\d+(\\.\\d+)?)";

	public static boolean isCoord(String s) {
		return s.matches(COORD);
	}

	/** Абсолютные или относительные (~) координаты. Относительные фиксируются в момент первого обращения. */
	public static class Point extends Target {
		private final String xs, ys, zs;
		private Vec3d resolved;

		public Point(String x, String y, String z) {
			this.xs = x;
			this.ys = y;
			this.zs = z;
		}

		private static double c(String s, double base) {
			if (s.startsWith("~")) {
				return base + (s.length() == 1 ? 0 : Double.parseDouble(s.substring(1)));
			}
			return Double.parseDouble(s);
		}

		@Override
		public Vec3d feet(ActorPlayer a) {
			if (resolved == null) {
				resolved = new Vec3d(c(xs, a.getX()), c(ys, a.getY()), c(zs, a.getZ()));
			}
			return resolved;
		}
	}

	/** Игрок, который отдал команду. */
	public static class Owner extends Target {
		@Override
		public Vec3d feet(ActorPlayer a) {
			ServerPlayerEntity o = a.manager.ownerOf(a);
			return o == null ? null : o.getPos();
		}

		@Override
		public Vec3d eyes(ActorPlayer a) {
			ServerPlayerEntity o = a.manager.ownerOf(a);
			return o == null ? null : o.getEyePos();
		}

		@Override
		public boolean isEntity() {
			return true;
		}
	}

	/** Любой игрок онлайн по нику (в том числе другой фейк). */
	public static class Named extends Target {
		private final String name;

		public Named(String name) {
			this.name = name;
		}

		private Entity find(ActorPlayer a) {
			return a.manager.server.getPlayerManager().getPlayer(name);
		}

		@Override
		public Vec3d feet(ActorPlayer a) {
			Entity e = find(a);
			return e == null ? null : e.getPos();
		}

		@Override
		public Vec3d eyes(ActorPlayer a) {
			Entity e = find(a);
			return e == null ? null : e.getEyePos();
		}

		@Override
		public boolean isEntity() {
			return true;
		}
	}
}
