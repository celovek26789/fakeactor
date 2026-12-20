package dev.fakeactor;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class ActorManager {
	public static final String PROXY_TAG = "fakeactor_proxy";
	private static final String TEAM_NAME = "fakeactor_hidden";

	public MinecraftServer server;
	private final Map<String, ActorPlayer> actors = new LinkedHashMap<>();
	private final Set<ActorPlayer> pendingRemove = new LinkedHashSet<>();

	// ---------- доступ ----------

	public Collection<String> names() {
		List<String> out = new ArrayList<>();
		for (ActorPlayer a : actors.values()) out.add(a.actorName);
		return out;
	}

	public Collection<ActorPlayer> all() {
		return new ArrayList<>(actors.values());
	}

	@Nullable
	public ActorPlayer get(String name) {
		return actors.get(name.toLowerCase(Locale.ROOT));
	}

	@Nullable
	public ServerPlayerEntity ownerOf(ActorPlayer a) {
		if (a.ownerId != null) {
			ServerPlayerEntity o = server.getPlayerManager().getPlayer(a.ownerId);
			if (o != null) return o;
		}
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			if (!(p instanceof ActorPlayer)) return p;
		}
		return null;
	}

	// ---------- создание / удаление ----------

	/** Асинхронно достаёт подписанные свойства скина по нику (запрос к серверам Mojang). */
	public CompletableFuture<List<Property>> fetchSkin(String nick) {
		MinecraftServer srv = this.server;
		return CompletableFuture.supplyAsync(() -> {
			try {
				var cache = srv.getUserCache();
				Optional<GameProfile> base = cache == null ? Optional.empty() : cache.findByName(nick);
				if (base.isEmpty()) throw new IllegalStateException("игрок " + nick + " не найден");
				ProfileResult res = srv.getSessionService().fetchProfile(base.get().getId(), true);
				if (res == null) throw new IllegalStateException("профиль " + nick + " недоступен");
				List<Property> props = new ArrayList<>(res.profile().getProperties().get("textures"));
				if (props.isEmpty()) throw new IllegalStateException("у " + nick + " нет скина");
				return props;
			} catch (Exception e) {
				throw new CompletionException(e);
			}
		});
	}

	public ActorPlayer create(ServerWorld world, Vec3d pos, float yaw, float pitch, String name,
							  @Nullable List<Property> skin, @Nullable UUID owner) {
		GameProfile profile = new GameProfile(Uuids.getOfflinePlayerUuid(name), name);
		if (skin != null && !skin.isEmpty()) profile.getProperties().putAll("textures", skin);

		ActorPlayer p = new ActorPlayer(server, world, profile, this);
		p.ownerId = owner;
		server.getPlayerManager().onPlayerConnect(new FakeConnection(), p, ConnectedClientData.createDefault(profile, false));
		p.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, pitch);
		p.setHeadYaw(yaw);
		actors.put(name.toLowerCase(Locale.ROOT), p);
		if (Config.load().hideNametags) setNametag(p, false);
		return p;
	}

	public void remove(ActorPlayer p) {
		discardProxy(p);
		setNametag(p, true);
		p.stopActions();
		actors.remove(p.actorName.toLowerCase(Locale.ROOT));
		pendingRemove.remove(p);
		try {
			server.getPlayerManager().remove(p);
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось аккуратно удалить " + p.actorName, e);
		}
	}

	public void removeAll() {
		for (ActorPlayer p : all()) remove(p);
		actors.clear();
		pendingRemove.clear();
	}

	/** Удаление вне тика мира (например, после смерти), чтобы не ломать обход списка сущностей. */
	public void scheduleRemove(ActorPlayer p) {
		pendingRemove.add(p);
	}

	public void tickEnd() {
		if (pendingRemove.isEmpty()) return;
		for (ActorPlayer p : new ArrayList<>(pendingRemove)) remove(p);
	}

	// ---------- скин ----------

	public void applySkin(ActorPlayer p, List<Property> props) {
		GameProfile profile = p.getGameProfile();
		profile.getProperties().removeAll("textures");
		profile.getProperties().putAll("textures", props);
		refreshLook(p);
	}

	/** Заставляет всех клиентов заново получить профиль и сущность — скин меняется на лету. */
	private void refreshLook(ActorPlayer p) {
		try {
			server.getPlayerManager().sendToAll(new PlayerRemoveS2CPacket(List.of(p.getUuid())));
			server.getPlayerManager().sendToAll(new PlayerListS2CPacket(
					EnumSet.of(PlayerListS2CPacket.Action.ADD_PLAYER, PlayerListS2CPacket.Action.UPDATE_LISTED,
							PlayerListS2CPacket.Action.UPDATE_GAME_MODE, PlayerListS2CPacket.Action.UPDATE_LATENCY),
					List.of(p)));
			ServerChunkManager cm = ((ServerWorld) p.getWorld()).getChunkManager();
			cm.unloadEntity(p);
			cm.loadEntity(p);
		} catch (Exception e) {
			FakeActorMod.LOG.warn("Не удалось обновить скин", e);
		}
	}

	// ---------- превращение в моба ----------

	/** Возвращает текст ошибки или null, если всё хорошо. */
	@Nullable
	public String setMorph(ActorPlayer p, Identifier id) {
		discardProxy(p);
		if (!Registries.ENTITY_TYPE.containsId(id)) return "нет такого моба: " + id;
		EntityType<?> type = Registries.ENTITY_TYPE.get(id);
		ServerWorld w = (ServerWorld) p.getWorld();
		Entity e = type.create(w, SpawnReason.COMMAND);
		if (e == null || e instanceof PlayerEntity) {
			return "в «" + id.getPath() + "» превратиться нельзя (для игроков используйте skin <ник>)";
		}
		if (!(e instanceof LivingEntity le)) {
			e.discard();
			return "превращаться можно только в живых мобов: " + id.getPath();
		}
		if (le instanceof MobEntity m) {
			m.setAiDisabled(true);
			m.setPersistent();
		}
		le.setSilent(true);
		le.setNoGravity(true);
		le.setInvulnerable(true);
		le.addCommandTag(PROXY_TAG);
		le.refreshPositionAndAngles(p.getX(), p.getY(), p.getZ(), p.getYaw(), p.getPitch());
		w.spawnEntity(le);
		p.morph = le;
		p.morphId = id;
		p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, StatusEffectInstance.INFINITE, 0, false, false, false));
		return null;
	}

	public void discardProxy(ActorPlayer p) {
		if (p.morph != null) {
			p.morph.discard();
			p.morph = null;
		}
		if (p.morphId != null) {
			p.morphId = null;
			p.removeStatusEffect(StatusEffects.INVISIBILITY);
		}
	}

	// ---------- ник над головой ----------

	public void setNametag(ActorPlayer p, boolean visible) {
		p.nametagHidden = !visible;
		Scoreboard sb = server.getScoreboard();
		Team team = sb.getTeam(TEAM_NAME);
		if (visible) {
			if (team != null) sb.removeScoreHolderFromTeam(p.actorName, team);
			return;
		}
		if (team == null) {
			team = sb.addTeam(TEAM_NAME);
			team.setNameTagVisibilityRule(AbstractTeam.VisibilityRule.NEVER);
		}
		sb.addScoreHolderToTeam(p.actorName, team);
	}

	// ---------- сообщения ----------

	public void say(ActorPlayer p, String msg) {
		server.getPlayerManager().broadcast(Text.translatable("chat.type.text", p.getDisplayName(), msg), false);
	}

	public void tell(ActorPlayer p, String msg) {
		ServerPlayerEntity o = ownerOf(p);
		if (o != null) {
			o.sendMessage(Text.literal("[" + p.actorName + "] " + msg).formatted(Formatting.YELLOW), false);
		}
	}
}
