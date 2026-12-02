package com.ganich.aeronauticsbridge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Bridge between Aviation and Create Aeronautics.
 * <p>
 * Aeronautics propellers push the sub-level through Sable's {@code BlockEntityPropeller} /
 * {@code BlockEntitySubLevelPropellerActor} API. Aviation only learns about thrust through its
 * {@code ExternalLoadLeases} API, so this mod publishes an estimated load for every active
 * Aeronautics propeller. It never applies a force itself: Sable keeps doing that.
 */
@Mod(AviationAeronauticsBridge.MOD_ID)
public final class AviationAeronauticsBridge {
	public static final String MOD_ID = "aviation_aeronautics_bridge";

	public AviationAeronauticsBridge(IEventBus modBus) {
		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> PropellerLeases.sweep());
		NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, event -> {
			if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
				PropellerLeases.closeChunk(level, event.getChunk().getPos());
			}
		});
		NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, event -> {
			if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
				PropellerLeases.closeLevel(level);
			}
		});
		NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> PropellerLeases.closeAll());
	}
}
