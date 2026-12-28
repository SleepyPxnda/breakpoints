package de.cloudypanda.redstonedebugger.debug;

import org.jspecify.annotations.Nullable;

public interface OriginHolder {
	@Nullable Origin redstoneDebugger$origin();

	void redstoneDebugger$setOrigin(Origin origin);
}
