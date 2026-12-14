package dev.marigold.handinhand.mixin;

import dev.marigold.handinhand.HandInHand;
import dev.marigold.handinhand.HandServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class PartnerPushMixin {
    @Inject(method="push(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true,remap=false)
    private void handinhandPartnerPush(Entity other,CallbackInfo callback) {
        if(!((Object)this instanceof Player a)||!(other instanceof Player b)
            ||HandServer.nativeMovement(a)||HandServer.nativeMovement(b))return;
        if(a instanceof ServerPlayer serverPlayer) {
            if(HandServer.pairedMovement(serverPlayer,b))callback.cancel();
        } else if(a.level().isClientSide&&HandInHand.clientPairedMovement.test(a,b))callback.cancel();
    }
}
