package dev.fakeactor;

import com.google.gson.Gson;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

public final class StateBuilder {
	private StateBuilder() {
	}

	private static final Gson GSON = new Gson();

	private static String id(ItemStack s) {
		return s.isEmpty() ? "" : Registries.ITEM.getId(s.getItem()).getPath();
	}

	public static String build(ServerPlayerEntity viewer) {
		State s = new State();
		for (ActorPlayer a : FakeActorMod.MANAGER.all()) {
			State.ActorInfo i = new State.ActorInfo();
			i.name = a.actorName;
			i.x = a.getX();
			i.y = a.getY();
			i.z = a.getZ();
			i.morph = a.morphId == null ? "" : a.morphId.getPath();
			i.playing = a.playingAnim;
			i.busy = a.isBusy();
			i.nametag = !a.nametagHidden;
			i.mainhand = id(a.getEquippedStack(EquipmentSlot.MAINHAND));
			i.offhand = id(a.getEquippedStack(EquipmentSlot.OFFHAND));
			i.head = id(a.getEquippedStack(EquipmentSlot.HEAD));
			i.chest = id(a.getEquippedStack(EquipmentSlot.CHEST));
			i.legs = id(a.getEquippedStack(EquipmentSlot.LEGS));
			i.feet = id(a.getEquippedStack(EquipmentSlot.FEET));
			s.actors.add(i);
		}
		for (Animation an : AnimStore.all()) {
			State.AnimInfo i = new State.AnimInfo();
			i.name = an.name;
			i.ticks = an.ticks();
			s.anims.add(i);
		}
		s.scenes.addAll(SceneStore.all());
		Recorder.Rec r = Recorder.of(viewer.getUuid());
		if (r != null) {
			s.recording = r.anim;
			s.recTicks = r.a.frames.size();
		}
		return GSON.toJson(s);
	}
}
