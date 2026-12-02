# Aviation x Aeronautics Bridge (NeoForge 1.21.1)

Publishes the thrust of Create Aeronautics propellers (small propellers, propeller bearing, gyroscopic bearing)
into Aviation's `ExternalLoadLeases`, so Aviation's flight computer and aerodynamics see it like a Synaxis propeller.
The bridge never applies a force itself: Sable keeps doing that, Aviation only gets a read-only estimated load.

Tested against: Aviation 1.8.3, Create Aeronautics 1.3.0, Sable 2.0.6, Synaxis 1.6.3, NeoForge 21.1.268.

## How it works

- Aeronautics does not call Sable's force API directly. Its propellers implement Sable's
  `BlockEntityPropeller` + `BlockEntitySubLevelPropellerActor`; Sable applies
  `getScaledThrust() * getBlockDirection()` at the block centre (`ForceGroups.PROPULSION`) only while `isActive()`.
- The bridge computes the same vector and publishes it through Aviation's public API
  (`ExternalLoadSource.estimated` + `ExternalLoadLeases.Publisher`), same as Aviation's own `SynaxisPropulsionLease`.
- Body id comes from the public `SynaxisPhysics.bodyAt(level, pos)`.
- One mixin on Aeronautics (`AeronauticsPropellerMixin`, tail of `tick()`) is the only hook. No mixins on Aviation.
- Thread safety: the server thread writes an immutable force record into one `volatile` field; Aviation's physics
  thread only reads it. The sampler holds no reference to the block entity.
- Leases are closed when the block entity is removed (sweep each server tick), on chunk unload, on level unload,
  on server stop, and when the block leaves a sub-level.

## Building

Put these jars into `libs/` (they are gitignored; Aviation is All Rights Reserved and must not be redistributed):
`aviation-1.8.3.jar`, `synaxis-1.6.3.jar`, `sable-neoforge-1.21.1-2.0.6.jar`, and the nested
`aeronautics-neoforge-1.21.1-1.3.0.jar` (inside `META-INF/jarjar/` of the "bundled" Aeronautics jar).

    JAVA_HOME=<jdk 21> gradle build      # jar in build/libs

## Checking in game

1. Install Aviation, Create Aeronautics (bundled), Sable, Synaxis, Create, and this jar.
2. Build a Sable sub-level with an Aeronautics propeller (andesite/smart propeller or a propeller bearing) and an Aviation flight computer.
3. Run a propeller. Aviation's flight computer should now list a load named like `smart_propeller_x_y_z`, with force along the thrust direction.
4. Stop the propeller: the force must drop to zero. Remove the block or unload the chunk: the load must disappear within about a second.
5. Compare with a Synaxis propeller of similar thrust: forces should be in the same order of magnitude.

## Known limits

- No pure moment is published (Sable's propeller API has no reaction torque), only force at the block centre.
- Units were matched by reading the code (Sable force = `getScaledThrust()`), not measured. Item 5 above is the real test.
- Hot air burners, balloons and levitite are lift sources, not engines, and are not bridged.
