package dev.fakeactor;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Превращает обычный текст («подойди ко мне и помаши») в сценарий через Claude API. */
public final class Ai {
	private Ai() {
	}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
	private static final Gson GSON = new Gson();

	private static final String SYSTEM = """
			You control a Minecraft actor (a fake player) that is used for filming videos.
			Turn the user's request into a script for the actor.
			Output ONLY the script: one command per line, no explanations, no markdown, no numbering. At most 40 lines.

			Commands:
			goto <x y z | me | playername> [sprint]   walk to a point or to a player
			follow <me | playername>                  keep following (never finishes; put it last)
			look <x y z | me | playername>            turn the head toward the point
			wait <seconds>
			say <text>                                chat message from the actor (write it in the user's language)
			jump | swing | sneak on|off | sprint on|off
			attack [nearest | hostile | playername | mobtype]   fight until the target dies (max 30 s)
			mine <x y z>                              break one block
			hold <item_id>                            put an item into the main hand
			equip <head|chest|legs|feet|offhand|mainhand> <item_id|none>
			tp <x y z | me | playername>
			morph <mob_id | playername | off>         turn into a mob (zombie, creeper...) or show a player's skin
			skin <playername>
			nametag on|off

			Rules:
			- Coordinates are absolute or relative with ~ (for example ~5 ~ ~-3, relative to the actor's position when that command starts).
			- "me" is the person who gave the order.
			- The actor cannot see blocks and cannot path around obstacles, so prefer simple moves toward known positions.
			- Use wait between steps so the scene looks natural on video.
			- Item and mob ids are Minecraft ids without the minecraft: prefix.
			""";

	/** Собирает контекст на основном потоке и запрашивает сценарий в фоне. */
	public static CompletableFuture<String> plan(ActorPlayer a, String prompt, Config cfg) {
		String context = context(a);
		String key = cfg.apiKey();
		String model = cfg.model;
		return CompletableFuture.supplyAsync(() -> {
			try {
				JsonObject body = new JsonObject();
				body.addProperty("model", model);
				body.addProperty("max_tokens", 1024);
				body.addProperty("system", SYSTEM);
				JsonArray msgs = new JsonArray();
				JsonObject m = new JsonObject();
				m.addProperty("role", "user");
				m.addProperty("content", context + "\nRequest: " + prompt);
				msgs.add(m);
				body.add("messages", msgs);

				HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
						.timeout(Duration.ofSeconds(60))
						.header("content-type", "application/json")
						.header("x-api-key", key)
						.header("anthropic-version", "2023-06-01")
						.POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body)))
						.build();
				HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
				if (res.statusCode() != 200) {
					String b = res.body();
					throw new IllegalStateException("HTTP " + res.statusCode() + ": " + (b.length() > 300 ? b.substring(0, 300) : b));
				}
				JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
				return o.getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString();
			} catch (RuntimeException e) {
				throw e;
			} catch (Exception e) {
				throw new IllegalStateException(e.toString(), e);
			}
		});
	}

	private static String fmt(Vec3d v) {
		return String.format("%.1f %.1f %.1f", v.x, v.y, v.z).replace(',', '.');
	}

	private static String context(ActorPlayer a) {
		StringBuilder sb = new StringBuilder();
		sb.append("Actor \"").append(a.actorName).append("\" is at ").append(fmt(a.getPos()))
				.append(", yaw ").append(Math.round(a.getYaw()))
				.append(", holding ").append(Registries.ITEM.getId(a.getMainHandStack().getItem()).getPath()).append(".\n");
		ServerPlayerEntity owner = a.manager.ownerOf(a);
		if (owner != null) {
			sb.append("The person giving orders (\"me\") is \"").append(owner.getGameProfile().getName())
					.append("\" at ").append(fmt(owner.getPos())).append(".\n");
		}
		for (ServerPlayerEntity p : a.manager.server.getPlayerManager().getPlayerList()) {
			if (p == a || p == owner) continue;
			sb.append("Player ").append(p.getGameProfile().getName()).append(" at ").append(fmt(p.getPos())).append(".\n");
		}
		Box box = a.getBoundingBox().expand(24);
		List<LivingEntity> near = a.getWorld().getEntitiesByClass(LivingEntity.class, box,
				e -> e != a && e != owner && !(e instanceof PlayerEntity) && !e.getCommandTags().contains(ActorManager.PROXY_TAG));
		near.sort(Comparator.comparingDouble(a::squaredDistanceTo));
		int n = 0;
		for (LivingEntity e : near) {
			if (n++ >= 8) break;
			sb.append("Nearby ").append(Registries.ENTITY_TYPE.getId(e.getType()).getPath()).append(" at ").append(fmt(e.getPos())).append(".\n");
		}
		sb.append("World time of day: ").append(a.getWorld().getTimeOfDay() % 24000).append(".\n");
		return sb.toString();
	}
}
