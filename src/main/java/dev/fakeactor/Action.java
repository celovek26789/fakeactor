package dev.fakeactor;

/** Одно действие фейк-игрока. tick() вызывается каждый игровой тик, пока не вернёт true. */
public interface Action {
	boolean tick(ActorPlayer p);
}
