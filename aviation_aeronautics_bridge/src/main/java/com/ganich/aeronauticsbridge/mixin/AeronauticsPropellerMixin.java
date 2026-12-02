package com.ganich.aeronauticsbridge.mixin;

import com.ganich.aeronauticsbridge.PropellerLeases;
import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The only hook into Aeronautics: a lifecycle tick. Targets are the two classes that declare {@code tick()};
 * {@code SmartPropellerBlockEntity}, {@code AndesitePropellerBlockEntity} and
 * {@code GyroscopicPropellerBearingBlockEntity} extend them and call {@code super.tick()}.
 * Targets are given as strings so the bridge has no hard class reference to Aeronautics.
 */
@Mixin(targets = {
		"dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity",
		"dev.eriksonn.aeronautics.content.blocks.propeller.bearing.propeller_bearing.PropellerBearingBlockEntity"
})
public abstract class AeronauticsPropellerMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void aviationBridge$publishLoad(CallbackInfo ci) {
		Object self = this;
		if (self instanceof BlockEntity blockEntity && self instanceof BlockEntityPropeller propeller) {
			PropellerLeases.tick(blockEntity, propeller);
		}
	}
}
