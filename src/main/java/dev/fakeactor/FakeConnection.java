package dev.fakeactor;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.PacketCallbacks;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.state.NetworkState;

/**
 * «Подключение», которое никуда не подключено: пакеты просто выбрасываются.
 * Так же сделан фейк-игрок в Carpet. @Override намеренно не стоит, чтобы мелкие
 * расхождения в сигнатурах не ломали компиляцию.
 */
public class FakeConnection extends ClientConnection {
	public FakeConnection() {
		super(NetworkSide.SERVERBOUND);
	}

	public void send(Packet<?> packet) {
	}

	public void send(Packet<?> packet, PacketCallbacks callbacks) {
	}

	public void send(Packet<?> packet, PacketCallbacks callbacks, boolean flush) {
	}

	public void flush() {
	}

	public void disableAutoRead() {
	}

	public void handleDisconnection() {
	}

	public <T extends PacketListener> void transitionInbound(NetworkState<T> state, T listener) {
	}

	public <T extends PacketListener> void transitionOutbound(NetworkState<T> state) {
	}
}
