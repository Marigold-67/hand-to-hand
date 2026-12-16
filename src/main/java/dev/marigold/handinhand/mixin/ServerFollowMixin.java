package dev.marigold.handinhand.mixin;
import dev.marigold.handinhand.HandServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerFollowMixin {
 @Shadow public ServerPlayer player;
 @Inject(method="handleMoveVehicle",at=@At(value="INVOKE",target="Lnet/minecraft/server/network/ServerGamePacketListenerImpl;updateAwaitingTeleport()Z"),cancellable=true)
 private void handinhandTowBoat(ServerboundMoveVehiclePacket packet,CallbackInfo callback){
  if(HandServer.ownsVehicleMovement(player))callback.cancel();
 }
 @Redirect(method="handleMovePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;setOnGroundWithMovement(ZLnet/minecraft/world/phys/Vec3;)V"),remap=false)
 private void handinhandTetherGround(ServerPlayer rider,boolean grounded,Vec3 movement){
  if(!HandServer.isControlled(rider))rider.setOnGroundWithMovement(grounded,movement);
 }
 @Redirect(method="handleMovePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getX(D)D",ordinal=1),remap=false)
 private double handinhandX(ServerboundMovePlayerPacket p,double fallback){return HandServer.isControlled(player)?player.getX():HandServer.constrain(player,new net.minecraft.world.phys.Vec3(p.getX(player.getX()),p.getY(player.getY()),p.getZ(player.getZ()))).x;}
 @Redirect(method="handleMovePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getY(D)D",ordinal=1),remap=false)
 private double handinhandY(ServerboundMovePlayerPacket p,double fallback){return HandServer.isControlled(player)?player.getY():p.getY(fallback);}
 @Redirect(method="handleMovePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;getZ(D)D",ordinal=1),remap=false)
 private double handinhandZ(ServerboundMovePlayerPacket p,double fallback){return HandServer.isControlled(player)?player.getZ():HandServer.constrain(player,new net.minecraft.world.phys.Vec3(p.getX(player.getX()),p.getY(player.getY()),p.getZ(player.getZ()))).z;}
}
