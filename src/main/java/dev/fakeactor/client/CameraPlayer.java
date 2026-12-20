package dev.fakeactor.client;

import dev.fakeactor.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;

/** Двигает камеру игрока по пути каждый кадр (игрок временно становится наблюдателем). */
public final class CameraPlayer {
	private CameraPlayer() {
	}

	private static CamPath path;
	private static long startNs;
	private static double eyeOff = 1.62;
	public static boolean running;

	public static void start(CamPath p) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (p == null || p.points.size() < 1 || mc.player == null) return;
		path = p;
		eyeOff = mc.player.getEyeY() - mc.player.getY();
		ClientPlayNetworking.send(new Payloads.CamPayload(true));
		startNs = System.nanoTime() + 700_000_000L; // небольшая пауза, пока сервер включает режим наблюдателя
		running = true;
		mc.inGameHud.getChatHud().addMessage(Text.literal("§7Камера: " + p.name + " (" + String.format("%.1f", p.total()) + " с). Остановить: O"));
	}

	public static void stop() {
		if (!running) return;
		running = false;
		ClientPlayNetworking.send(new Payloads.CamPayload(false));
	}

	/** Вызывается каждый кадр. */
	public static void frame() {
		if (!running) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity pl = mc.player;
		if (pl == null || path == null || path.points.isEmpty()) {
			running = false;
			return;
		}
		double t = Math.max(0, (System.nanoTime() - startNs) / 1e9);
		if (t > path.total() + 0.05) {
			stop();
			return;
		}
		double[] s = path.sample(t);
		double x = s[0], y = s[1] - eyeOff, z = s[2];
		float yaw = (float) s[3], pitch = (float) s[4];
		pl.setPosition(x, y, z);
		pl.setYaw(yaw);
		pl.setPitch(pitch);
		pl.setHeadYaw(yaw);
		pl.prevX = x;
		pl.prevY = y;
		pl.prevZ = z;
		pl.lastRenderX = x;
		pl.lastRenderY = y;
		pl.lastRenderZ = z;
		pl.prevYaw = yaw;
		pl.prevPitch = pitch;
		pl.setVelocity(0, 0, 0);
	}
}
