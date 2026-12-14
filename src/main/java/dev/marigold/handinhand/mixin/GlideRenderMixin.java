package dev.marigold.handinhand.mixin;

import dev.marigold.handinhand.client.PairClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class GlideRenderMixin {
    @Inject(method="getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
        at=@At("RETURN"),cancellable=true,remap=false)
    private void handinhandGlideOffset(AbstractClientPlayer player,float partial,CallbackInfoReturnable<Vec3> callback) {
        var offset=PairClient.glideRenderOffset(player,partial);
        if(offset.lengthSqr()>0)callback.setReturnValue(callback.getReturnValue().add(offset));
    }
}
