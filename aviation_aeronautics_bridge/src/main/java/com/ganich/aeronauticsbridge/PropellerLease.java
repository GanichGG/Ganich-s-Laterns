package com.ganich.aeronauticsbridge;

import com.verr1.synaxis.foundation.physics.BodyId;
import com.verr1.synaxis.foundation.physics.SynaxisPhysics;
import dev.rew1nd.aviation.foundation.loads.ExternalLoadDirectory;
import dev.rew1nd.aviation.foundation.loads.ExternalLoadLeases;
import dev.rew1nd.aviation.foundation.loads.ExternalLoadSource;
import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;

import java.lang.ref.WeakReference;
import java.util.Optional;

/**
 * One Aeronautics propeller published to Aviation as an estimated {@code PROPULSION} load.
 * <p>
 * Threading: {@link #update} runs on the server thread and stores the force in an immutable record behind a
 * single {@code volatile} reference. {@link #sample} runs on Aviation's physics thread and only reads that
 * reference, so the physics thread never touches the block entity (and the sampler, which Aviation keeps
 * alive, holds no reference to it). The block entity is referenced only weakly, for {@link PropellerLeases#sweep}.
 */
final class PropellerLease implements AutoCloseable {
	private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath(AviationAeronauticsBridge.MOD_ID, "propeller");

	/** Body-local force. Immutable so the physics thread always sees a consistent vector. */
	private record Force(double x, double y, double z) {
		static final Force ZERO = new Force(0, 0, 0);
	}

	private final ExternalLoadLeases.Publisher publisher = new ExternalLoadLeases.Publisher();
	private final WeakReference<BlockEntity> blockEntity;
	private final BlockPos pos;
	private final String name;
	private final ExternalLoadDirectory.Key key;

	private volatile Force force = Force.ZERO;
	private BodyId body;
	private ExternalLoadSource source;
	private boolean closed;

	PropellerLease(BlockEntity be, String name) {
		this.blockEntity = new WeakReference<>(be);
		this.pos = be.getBlockPos().immutable();
		this.name = name;
		this.key = new ExternalLoadDirectory.Key(KIND, this.pos);
	}

	BlockEntity blockEntityOrNull() {
		return blockEntity.get();
	}

	boolean isClosed() {
		return closed;
	}

	/** Server thread. Mirrors what Sable does in {@code BlockEntitySubLevelPropellerActor#sable$physicsTick}. */
	void update(BlockEntity be, BlockEntityPropeller propeller) {
		Level level = be.getLevel();
		if (level == null || level.isClientSide || be.isRemoved() || level.getBlockEntity(pos) != be) {
			close();
			return;
		}

		BodyId id = SynaxisPhysics.bodyAt(level, pos).orElse(null);
		if (id == null || id.isGround()) {
			close();
			return;
		}

		// Same inputs Sable uses to apply the force: only when active, along the block direction,
		// with getScaledThrust() as magnitude (the sign is kept: reverse thrust is negative).
		Force next = Force.ZERO;
		if (propeller.isActive()) {
			Direction direction = propeller.getBlockDirection();
			double thrust = propeller.getScaledThrust();
			if (direction != null && Double.isFinite(thrust)) {
				next = new Force(direction.getStepX() * thrust, direction.getStepY() * thrust, direction.getStepZ() * thrust);
			}
		}
		force = next;
		closed = false;

		if (source == null || !id.equals(body)) {
			body = id;
			// Sable applies the thrust at the block centre, in sub-level (model) coordinates.
			Vector3d point = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			source = ExternalLoadSource.estimated(point, Optional.of(name), this::sample);
		}
		publisher.update(body, key, source, level.getGameTime());
	}

	/** Physics thread: fills the buffer from the last server-thread snapshot. */
	private void sample(ExternalLoadSource.Buffer buffer) {
		Force f = force;
		buffer.force.set(f.x(), f.y(), f.z());
		// The Sable propeller API exposes no reaction torque, so no pure moment is published.
		buffer.moment.zero();
	}

	@Override
	public void close() {
		publisher.close();
		body = null;
		source = null;
		force = Force.ZERO;
		closed = true;
	}
}
