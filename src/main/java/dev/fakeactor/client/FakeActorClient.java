package dev.fakeactor.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class FakeActorClient implements ClientModInitializer {
	private static KeyBinding menuKey, pointKey, stopKey;
	private static int tutorialDelay;
	private static final java.util.List<Object[]> LATER = new java.util.ArrayList<>();

	/** Выполнить действие через указанное число тиков. */
	public static void later(int ticks, Runnable r) {
		LATER.add(new Object[]{ticks, r});
	}

	@Override
	public void onInitializeClient() {
		ClientNet.register();
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fakeactor.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.fakeactor"));
		pointKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fakeactor.camera_point", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.fakeactor"));
		stopKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fakeactor.stop", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.fakeactor"));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			for (var it = LATER.iterator(); it.hasNext(); ) {
				Object[] t = it.next();
				int left = (Integer) t[0] - 1;
				if (left <= 0) {
					it.remove();
					((Runnable) t[1]).run();
				} else {
					t[0] = left;
				}
			}
			if (mc.player != null && mc.world != null && mc.currentScreen == null && !ClientSettings.tutorialSeen()) {
				if (++tutorialDelay > 80) mc.setScreen(new TutorialScreen(null));
			}
			while (menuKey.wasPressed()) {
				if (mc.currentScreen == null && mc.player != null) mc.setScreen(new MenuScreen());
			}
			while (pointKey.wasPressed()) addCameraPoint(mc);
			while (stopKey.wasPressed()) {
				if (!ClientState.state.recording.isEmpty()) Cmd.send("actor record stop");
				CameraPlayer.stop();
			}
		});

		WorldRenderEvents.START.register(ctx -> CameraPlayer.frame());

		HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			String rec = ClientState.state.recording;
			if (!rec.isEmpty()) {
				String t = "● REC " + rec + "  " + String.format("%.1f", ClientState.state.recTicks / 20.0) + " с  (O — стоп)";
				ctx.drawText(mc.textRenderer, t, 6, 6, 0xFFFF4040, true);
			}
			if (CameraPlayer.running) {
				ctx.drawText(mc.textRenderer, "● Камера (O — стоп)", 6, rec.isEmpty() ? 6 : 18, 0xFF80C0FF, true);
			}
		});
	}

	private static void addCameraPoint(MinecraftClient mc) {
		if (mc.player == null) return;
		CamPath p = MenuScreen.selCam.isEmpty() ? null : CamStore.get(MenuScreen.selCam);
		if (p == null) {
			mc.player.sendMessage(Text.literal("§cСначала выберите путь камеры в меню (K → Камера)"), true);
			return;
		}
		p.points.add(CamStore.pointFromPlayer());
		CamStore.save(p);
		mc.player.sendMessage(Text.literal("§aТочка #" + p.points.size() + " добавлена в «" + p.name + "»"), true);
	}
}
