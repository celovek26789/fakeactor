package dev.fakeactor;

import com.mojang.authlib.properties.Property;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Все действия, которые понимает скрипт. */
public final class Actions {
	private Actions() {
	}

	static Identifier id(String s) {
		return Identifier.tryParse(s.contains(":") ? s.toLowerCase(Locale.ROOT) : "minecraft:" + s.toLowerCase(Locale.ROOT));
	}

	/** Ходьба к точке с авто-прыжком и определением «застрял». */
	static class Walker {
		private Vec3d last;
		private int idle;

		/** false — застрял надолго. */
		boolean step(ActorPlayer p, Vec3d dest, boolean sprint) {
			p.aim(new Vec3d(dest.x, p.getEyeY(), dest.z), 25f);
			double yawT = Math.toDegrees(Math.atan2(dest.z - p.getZ(), dest.x - p.getX())) - 90.0;
			float err = Math.abs(MathHelper.wrapDegrees((float) yawT - p.getYaw()));
			if (err < 40) {
				p.forwardSpeed = p.isSneaking() ? 0.3f : 1.0f;
				if (sprint && !p.isSneaking()) p.setSprinting(true);
				if (p.horizontalCollision) p.setJumping(true);
			}
			if (p.isTouchingWater()) p.setJumping(true);

			Vec3d pos = p.getPos();
			if (last != null && pos.squaredDistanceTo(last) < 0.0004 && err < 40) idle++;
			else idle = 0;
			last = pos;
			if (idle > 20) p.setJumping(true);
			return idle < 100;
		}
	}

	// ------------------------------------------------------------------

	public static class Wait implements Action {
		private int ticks;

		public Wait(double seconds) {
			this.ticks = Math.max(1, (int) Math.round(seconds * 20));
		}

		public boolean tick(ActorPlayer p) {
			return --ticks <= 0;
		}
	}

	public static class Say implements Action {
		private final String text;

		public Say(String text) {
			this.text = text;
		}

		public boolean tick(ActorPlayer p) {
			p.manager.say(p, text);
			return true;
		}
	}

	public static class Goto implements Action {
		private final Target t;
		private final boolean sprint;
		private final double reach;
		private final Walker walker = new Walker();
		private int ticks;

		public Goto(Target t, boolean sprint) {
			this.t = t;
			this.sprint = sprint;
			this.reach = t.isEntity() ? 2.5 : 1.0;
		}

		public boolean tick(ActorPlayer p) {
			Vec3d d = t.feet(p);
			if (d == null) {
				p.warn("goto: цель не найдена");
				return true;
			}
			if (Math.hypot(d.x - p.getX(), d.z - p.getZ()) <= reach) return true;
			if (++ticks > 20 * 120) {
				p.warn("goto: иду слишком долго, пропускаю");
				return true;
			}
			if (!walker.step(p, d, sprint || p.sprintDefault)) {
				p.warn("goto: застрял, пропускаю (я умею только прыгать, обходить препятствия не умею)");
				return true;
			}
			return false;
		}
	}

	/** Идёт за целью, пока не получит stop. Никогда не завершается сам. */
	public static class Follow implements Action {
		private final Target t;
		private final Walker walker = new Walker();

		public Follow(Target t) {
			this.t = t;
		}

		public boolean tick(ActorPlayer p) {
			Vec3d d = t.feet(p);
			if (d == null) return false;
			double dist = Math.hypot(d.x - p.getX(), d.z - p.getZ());
			if (dist > 3.0) {
				walker.step(p, d, dist > 8 || p.sprintDefault);
			} else {
				Vec3d eyes = t.eyes(p);
				if (eyes != null) p.aim(eyes, 15f);
			}
			return false;
		}
	}

	public static class Look implements Action {
		private final Target t;
		private int ticks;

		public Look(Target t) {
			this.t = t;
		}

		public boolean tick(ActorPlayer p) {
			Vec3d pt = t.eyes(p);
			if (pt == null) {
				p.warn("look: цель не найдена");
				return true;
			}
			float err = p.aim(pt, 18f);
			return err < 2f || ++ticks > 60;
		}
	}

	public static class Jump implements Action {
		public boolean tick(ActorPlayer p) {
			p.setJumping(true);
			return true;
		}
	}

	public static class Swing implements Action {
		public boolean tick(ActorPlayer p) {
			p.swingHand(Hand.MAIN_HAND, true);
			return true;
		}
	}

	public static class Sneak implements Action {
		private final boolean on;

		public Sneak(boolean on) {
			this.on = on;
		}

		public boolean tick(ActorPlayer p) {
			p.setSneaking(on);
			return true;
		}
	}

	public static class Sprint implements Action {
		private final boolean on;

		public Sprint(boolean on) {
			this.on = on;
		}

		public boolean tick(ActorPlayer p) {
			p.sprintDefault = on;
			return true;
		}
	}

	public static class Tp implements Action {
		private final Target t;

		public Tp(Target t) {
			this.t = t;
		}

		public boolean tick(ActorPlayer p) {
			Vec3d d = t.feet(p);
			if (d == null) {
				p.warn("tp: цель не найдена");
				return true;
			}
			p.refreshPositionAndAngles(d.x, d.y, d.z, p.getYaw(), p.getPitch());
			return true;
		}
	}

	public static class Nametag implements Action {
		private final boolean visible;

		public Nametag(boolean visible) {
			this.visible = visible;
		}

		public boolean tick(ActorPlayer p) {
			p.manager.setNametag(p, visible);
			return true;
		}
	}

	public static class Equip implements Action {
		private final EquipmentSlot slot;
		private final String item;

		public Equip(EquipmentSlot slot, String item) {
			this.slot = slot;
			this.item = item;
		}

		public boolean tick(ActorPlayer p) {
			if (item.equalsIgnoreCase("none") || item.equalsIgnoreCase("air")) {
				p.equipStack(slot, ItemStack.EMPTY);
				return true;
			}
			Identifier id = id(item);
			if (id == null || !Registries.ITEM.containsId(id)) {
				p.warn("нет такого предмета: " + item);
				return true;
			}
			Item it = Registries.ITEM.get(id);
			p.equipStack(slot, new ItemStack(it));
			return true;
		}
	}

	public static class Mine implements Action {
		private final Target t;
		private final Walker walker = new Walker();
		private BlockPos pos;
		private float progress;
		private int ticks, total;

		public Mine(Target t) {
			this.t = t;
		}

		public boolean tick(ActorPlayer p) {
			if (pos == null) pos = t.block(p);
			ServerWorld w = (ServerWorld) p.getWorld();
			BlockState s = w.getBlockState(pos);
			if (s.isAir()) return true;
			if (++total > 20 * 60) {
				p.warn("mine: слишком долго");
				return true;
			}
			Vec3d center = Vec3d.ofCenter(pos);
			if (p.getEyePos().distanceTo(center) > 4.5) {
				if (!walker.step(p, center, p.sprintDefault)) {
					p.warn("mine: не могу подойти к блоку");
					return true;
				}
				return false;
			}
			p.aim(center, 40f);
			float d = s.calcBlockBreakingDelta(p, w, pos);
			if (d <= 0) {
				p.warn("mine: этот блок не сломать");
				return true;
			}
			progress += d;
			if (ticks++ % 4 == 0) p.swingHand(Hand.MAIN_HAND, true);
			w.setBlockBreakingInfo(p.getId(), pos, Math.min(9, (int) (progress * 10)));
			if (progress >= 1f) {
				w.setBlockBreakingInfo(p.getId(), pos, -1);
				p.interactionManager.tryBreakBlock(pos);
				return true;
			}
			return false;
		}
	}

	public static class Attack implements Action {
		private final String spec;
		private final Walker walker = new Walker();
		private Entity target;
		private boolean started;
		private int ticks, cooldown;

		public Attack(String spec) {
			this.spec = spec == null ? "" : spec.trim();
		}

		private boolean isNearest() {
			return spec.isEmpty() || spec.equalsIgnoreCase("nearest");
		}

		private Entity find(ActorPlayer p) {
			Box box = p.getBoundingBox().expand(24);
			ServerPlayerEntity owner = p.manager.ownerOf(p);
			List<LivingEntity> list = p.getWorld().getEntitiesByClass(LivingEntity.class, box, e -> {
				if (e == p || !e.isAlive() || e.getCommandTags().contains(ActorManager.PROXY_TAG)) return false;
				if (isNearest()) return e != owner && !(e instanceof ActorPlayer);
				if (spec.equalsIgnoreCase("hostile")) return e instanceof Monster;
				if (e instanceof PlayerEntity pl) return pl.getGameProfile().getName().equalsIgnoreCase(spec);
				Identifier tid = Registries.ENTITY_TYPE.getId(e.getType());
				return tid.getPath().equalsIgnoreCase(spec) || tid.toString().equalsIgnoreCase(spec);
			});
			return list.stream().min(Comparator.comparingDouble(p::squaredDistanceTo)).orElse(null);
		}

		public boolean tick(ActorPlayer p) {
			if (!started) {
				started = true;
				target = find(p);
				if (target == null) {
					p.warn("attack: цель не найдена в радиусе 24 блоков");
					return true;
				}
			}
			if (target == null || !target.isAlive() || target.isRemoved()) return true;
			if (++ticks > 20 * 30) return true;

			double dist = p.distanceTo(target);
			p.aim(target.getEyePos(), 30f);
			if (dist > 2.8) {
				if (!walker.step(p, target.getPos(), true)) return true;
			} else if (cooldown-- <= 0) {
				p.attack(target);
				p.swingHand(Hand.MAIN_HAND, true);
				cooldown = 12;
			}
			return false;
		}
	}

	public static class Skin implements Action {
		private final String nick;
		private CompletableFuture<List<Property>> f;

		public Skin(String nick) {
			this.nick = nick;
		}

		public boolean tick(ActorPlayer p) {
			if (f == null) f = p.manager.fetchSkin(nick);
			if (!f.isDone()) return false;
			try {
				p.manager.applySkin(p, f.get());
			} catch (Exception e) {
				p.warn("скин «" + nick + "» не найден (нужен интернет и существующий ник)");
			}
			return true;
		}
	}

	/** morph <моб | ник | off>. */
	public static class Morph implements Action {
		private final String target;
		private Skin skin;

		public Morph(String target) {
			this.target = target;
		}

		public boolean tick(ActorPlayer p) {
			if (skin != null) return skin.tick(p);
			if (target.equalsIgnoreCase("off") || target.equalsIgnoreCase("none")) {
				p.manager.discardProxy(p);
				return true;
			}
			Identifier id = id(target);
			if (id != null && Registries.ENTITY_TYPE.containsId(id)) {
				String err = p.manager.setMorph(p, id);
				if (err != null) p.warn("morph: " + err);
				return true;
			}
			// не моб — значит ник игрока: убираем костюм и меняем скин
			p.manager.discardProxy(p);
			skin = new Skin(target);
			return skin.tick(p);
		}
	}

	/** play <анимация> [loop] [relative] — воспроизвести записанное движение. */
	public static class Play implements Action {
		private final String name;
		private final boolean loop, relative;
		private Animation a;
		private int i;
		private Vec3d off = Vec3d.ZERO;
		private boolean init;

		public Play(String name, boolean loop, boolean relative) {
			this.name = name;
			this.loop = loop;
			this.relative = relative;
		}

		private void finish(ActorPlayer p) {
			p.setNoGravity(false);
			p.playingAnim = "";
		}

		public boolean tick(ActorPlayer p) {
			if (!init) {
				a = AnimStore.get(name);
				if (a == null || a.frames.isEmpty()) {
					p.warn("play: нет анимации «" + name + "»");
					return true;
				}
				init = true;
				double[] f0 = a.frames.get(0);
				if (relative) off = new Vec3d(p.getX() - f0[0], p.getY() - f0[1], p.getZ() - f0[2]);
				p.setNoGravity(true);
				p.playingAnim = name;
			}
			double[] f = a.frames.get(i);
			p.refreshPositionAndAngles(f[0] + off.x, f[1] + off.y, f[2] + off.z, (float) f[3], (float) f[4]);
			p.setHeadYaw((float) f[5]);
			p.setBodyYaw((float) f[6]);
			int fl = (int) f[7];
			p.setSneaking((fl & Animation.SNEAK) != 0);
			if ((fl & Animation.SPRINT) != 0) p.setSprinting(true);
			p.setOnGround((fl & Animation.GROUND) != 0);
			if ((fl & Animation.SWING) != 0) p.swingHand(Hand.MAIN_HAND, true);
			String it = a.items.get(i);
			if (it != null) {
				Identifier id = id(it);
				if (id != null && Registries.ITEM.containsId(id) && !it.endsWith(":air")) {
					p.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Registries.ITEM.get(id)));
				} else {
					p.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				}
			}
			p.setVelocity(Vec3d.ZERO);
			if (++i >= a.frames.size()) {
				if (loop) {
					i = 0;
					return false;
				}
				finish(p);
				return true;
			}
			return false;
		}
	}
}
