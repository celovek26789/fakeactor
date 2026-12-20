package dev.fakeactor.client;

import dev.fakeactor.State;

public final class ClientState {
	private ClientState() {
	}

	public static volatile State state = new State();
}
