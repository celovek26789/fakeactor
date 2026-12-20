package dev.fakeactor;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Настоящий ServerPlayerEntity без клиента, которым управляют скрипты. */
public class ActorPlayer extends ServerPlayerEntity {
	public final String actorName;
	public final ActorManager manager;
	public UUID ownerId;

	/** Моб-«костюм», если фейк превращён в моба. */
	public LivingEntity morph;
	public Identifier morphId;

	public boolean sprintDefault;
	public String playingAnim = "";
	public boolean nametagHidden;

	private final ArrayDeque<Action> queue = new ArrayDeque<>();
	private final List<Action> side = new ArrayList<>();
	private Action current;
	private int deadTicks;

	public ActorPlayer(MinecraftServer server, ServerWorld world, GameProfile profile, ActorManager manager) {
		super(server, world, profile, SyncedClientOptions.createDefault());
		this.actorName = profile.getName();
		this.manager = manager;
	}

	// ---------- управление очередью ----------

	/** Заменяет текущий сценарий новым. */
	public void setActions(List<Action> actions) {
		stopActions();
		queue.addAll(actions);
	}

	/** Выполняется параллельно основному сценарию (смена скина и т.п.). */
	public void runSide(Action a) {
		side.add(a);
	}

	public void stopActions() {
		queue.clear();
		current = null;
		forwardSpeed = 0;
		sidewaysSpeed = 0;
		setJumping(false);
		setSprinting(false);
		if (!playingAnim.isEmpty()) {
			playingAnim = "";
			setNoGravity(false);
		}
	}

	public boolean isBusy() {
		return current != null || !queue.isEmpty();
	}

	public void warn(String msg) {
		manager.tell(this, msg);
	}

	// ---------- тик ----------

	@Override
	public void tick() {
		MinecraftServer server = getServer();
		if (server != null && server.getTicks() % 5 == 0) {
			((ServerWorld) getWorld()).getChunkManager().updatePosition(this);
		}

		if (!isAlive()) {
			if (++deadTicks > 30) manager.scheduleRemove(this);
		} else {
			forwardSpeed = 0;
			sidewaysSpeed = 0;
			setJumping(false);
			setSprinting(false);
			runActions();
			side.removeIf(a -> {
				try {
					return a.tick(this);
				} catch (Exception e) {
					FakeActorMod.LOG.warn("Side action failed", e);
					return true;
				}
			});
		}

		try {
			super.tick();
			playerTick();
		} catch (NullPointerException ignored) {
			// у фейка нет настоящего клиента; как и в Carpet, такие NPE безвредны
		}
		syncMorph();
	}

	private void runActions() {
		for (int guard = 0; guard < 32; guard++) {
			if (current == null) {
				current = queue.poll();
				if (current == null) return;
			}
			boolean done;
			try {
				done = current.tick(this);
			} catch (Exception e) {
				FakeActorMod.LOG.warn("Action failed", e);
				warn("ошибка действия: " + e);
				done = true;
			}
			if (!done) return;
			current = null;
		}
	}

	private void syncMorph() {
		if (morph == null) return;
		if (morph.isRemoved() || morph.getWorld() != getWorld()) {
			Identifier id = morphId;
			manager.discardProxy(this);
			if (id != null) manager.setMorph(this, id);
			if (morph == null) return;
		}
		morph.refreshPositionAndAngles(getX(), getY(), getZ(), getYaw(), getPitch());
		morph.setHeadYaw(getHeadYaw());
		morph.setBodyYaw(getBodyYaw());
		morph.setSneaking(isSneaking());
		morph.setSprinting(isSprinting());
		if (morph.isOnFire()) morph.extinguish();
	}

	// ---------- помощники для действий ----------

	private static float approach(float cur, float target, float step) {
		float d = MathHelper.wrapDegrees(target - cur);
		return cur + MathHelper.clamp(d, -step, step);
	}

	/**
	 * Плавно поворачивает голову к точке (не больше step градусов за тик).
	 * Возвращает оставшуюся ошибку в градусах.
	 */
	public float aim(Vec3d pt, float step) {
		Vec3d eye = getEyePos();
		double dx = pt.x - eye.x, dy = pt.y - eye.y, dz = pt.z - eye.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		float yawT = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
		float pitchT = (float) -Math.toDegrees(Math.atan2(dy, h));
		float y = approach(getYaw(), yawT, step);
		float pi = MathHelper.clamp(approach(getPitch(), pitchT, step), -90f, 90f);
		setYaw(y);
		setPitch(pi);
		setHeadYaw(y);
		return Math.max(Math.abs(MathHelper.wrapDegrees(yawT - y)), Math.abs(pitchT - pi));
	}
}
