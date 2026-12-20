package dev.fakeactor;

import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;

/** Записывает движения игрока (позиция, поворот, приседание, взмахи, предмет в руке) каждый тик. */
public final class Recorder {
	private Recorder() {
	}

	public static final class Rec {
		public final String anim;
		public final Animation a = new Animation();
		String lastItem = null;

		Rec(String anim) {
			this.anim = anim;
			a.name = anim;
		}
	}

	private static final Map<UUID, Rec> RECS = new HashMap<>();
	private static final int MAX_TICKS = 20 * 60 * 10;

	public static Rec of(UUID id) {
		return RECS.get(id);
	}

	/** Возвращает текст ошибки или null. */
	public static String start(ServerPlayerEntity p, String anim) {
		if (!AnimStore.validName(anim)) return "имя анимации: латиница, цифры, _ - . (до 40 символов)";
		if (RECS.containsKey(p.getUuid())) return "запись уже идёт (/actor record stop)";
		RECS.put(p.getUuid(), new Rec(anim));
		return null;
	}

	public static Animation stop(ServerPlayerEntity p) {
		Rec r = RECS.remove(p.getUuid());
		if (r == null) return null;
		if (r.a.frames.isEmpty()) return null;
		AnimStore.save(r.a);
		return r.a;
	}

	public static void tick(MinecraftServer server) {
		if (RECS.isEmpty()) return;
		for (var it = RECS.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
			Rec r = e.getValue();
			if (p == null || p.isRemoved()) {
				if (!r.a.frames.isEmpty()) AnimStore.save(r.a);
				it.remove();
				continue;
			}
			int flags = 0;
			if (p.isSneaking()) flags |= Animation.SNEAK;
			if (p.isSprinting()) flags |= Animation.SPRINT;
			if (p.handSwinging && p.handSwingTicks == 0) flags |= Animation.SWING;
			if (p.isOnGround()) flags |= Animation.GROUND;
			r.a.frames.add(new double[]{p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch(),
					p.getHeadYaw(), p.getBodyYaw(), flags});
			String item = Registries.ITEM.getId(p.getMainHandStack().getItem()).toString();
			if (!item.equals(r.lastItem)) {
				r.a.items.put(r.a.frames.size() - 1, item);
				r.lastItem = item;
			}
			if (r.a.frames.size() >= MAX_TICKS) {
				AnimStore.save(r.a);
				it.remove();
				p.sendMessage(net.minecraft.text.Text.literal("Запись остановлена: достигнут лимит 10 минут"), false);
			}
		}
	}
}
