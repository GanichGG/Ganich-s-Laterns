package com.ganich.aeronauticsbridge;

import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Registry of live {@link PropellerLease}s. Server thread only (never touched from the physics thread).
 */
public final class PropellerLeases {
	private record Key(ResourceKey<Level> dimension, BlockPos pos) {}

	private static final Map<Key, PropellerLease> LEASES = new HashMap<>();

	private PropellerLeases() {}

	/** Called at the end of every Aeronautics propeller {@code tick()} (see the mixin). */
	public static void tick(BlockEntity blockEntity, BlockEntityPropeller propeller) {
		Level level = blockEntity.getLevel();
		if (!(level instanceof ServerLevel) || blockEntity.isRemoved()) {
			return;
		}
		BlockPos pos = blockEntity.getBlockPos();
		Key key = new Key(level.dimension(), pos.immutable());
		PropellerLease lease = LEASES.computeIfAbsent(key, k -> new PropellerLease(blockEntity, deviceName(blockEntity)));
		lease.update(blockEntity, propeller);
		if (lease.isClosed()) {
			LEASES.remove(key);
		}
	}

	/** Closes leases whose block entity was removed or garbage collected (no tick will ever reach them again). */
	public static void sweep() {
		if (LEASES.isEmpty()) {
			return;
		}
		Iterator<PropellerLease> it = LEASES.values().iterator();
		while (it.hasNext()) {
			PropellerLease lease = it.next();
			BlockEntity be = lease.blockEntityOrNull();
			if (be == null || be.isRemoved() || lease.isClosed()) {
				lease.close();
				it.remove();
			}
		}
	}

	public static void closeChunk(ServerLevel level, ChunkPos chunk) {
		LEASES.entrySet().removeIf(entry -> {
			Key key = entry.getKey();
			if (key.dimension().equals(level.dimension()) && chunk.x == (key.pos().getX() >> 4) && chunk.z == (key.pos().getZ() >> 4)) {
				entry.getValue().close();
				return true;
			}
			return false;
		});
	}

	public static void closeLevel(ServerLevel level) {
		LEASES.entrySet().removeIf(entry -> {
			if (entry.getKey().dimension().equals(level.dimension())) {
				entry.getValue().close();
				return true;
			}
			return false;
		});
	}

	public static void closeAll() {
		LEASES.values().forEach(PropellerLease::close);
		LEASES.clear();
	}

	private static String deviceName(BlockEntity be) {
		String path = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
		BlockPos p = be.getBlockPos();
		return (path + "_" + p.getX() + "_" + p.getY() + "_" + p.getZ()).replace('-', 'm');
	}
}
