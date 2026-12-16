package dev.marigold.handinhand.mixin;

import dev.marigold.handinhand.client.PairClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Boat.class)
public abstract class BoatTowPaceMixin {
    @Inject(method="controlBoat",at=@At("TAIL"))
    private void handinhandCartPace(CallbackInfo callback) {
        Boat boat=(Boat)(Object)this;
        if(boat.getControllingPassenger() instanceof LocalPlayer driver)
            boat.setDeltaMovement(PairClient.paceForMinecart(driver,boat.getDeltaMovement(),1));
    }
}
