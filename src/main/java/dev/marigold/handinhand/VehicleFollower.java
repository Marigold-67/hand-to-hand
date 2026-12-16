package dev.marigold.handinhand;

import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

final class VehicleFollower {
    private VehicleFollower() {}

    static boolean canTow(ServerPlayer a,ServerPlayer b) {
        return a.getVehicle()!=b.getVehicle()&&!a.isFallFlying()&&!b.isFallFlying()
            &&!a.getAbilities().flying&&!b.getAbilities().flying;
    }

    static double spacing(ServerPlayer a,ServerPlayer b,double preferred) {
        var first=a.isPassenger()?a.getVehicle():a;
        var second=b.isPassenger()?b.getVehicle():b;
        return Math.max(preferred,(first.getBbWidth()+second.getBbWidth())*.5+.04);
    }

    static boolean pull(ServerPlayer lead,ServerPlayer follow,Vec3 side,Vec3 pace,double spacing) {
        var mount=follow.getVehicle();
        var error=lead.position().add(side).subtract(follow.position()).multiply(1,0,1);
        if(mount instanceof AbstractMinecart cart) {
            if(!cart.canUseRail()||!cart.isOnRails())return false;
            var ahead=cart.getPosOffs(cart.getX(),cart.getY(),cart.getZ(),.5);
            var behind=cart.getPosOffs(cart.getX(),cart.getY(),cart.getZ(),-.5);
            if(ahead==null&&behind==null)return false;
            var axis=(ahead==null?cart.position():ahead).subtract(behind==null?cart.position():behind)
                .multiply(1,0,1).normalize();
            if(axis.lengthSqr()<.5)return false;
            var velocity=cart.getDeltaMovement();
            double speed=pace.dot(axis)+error.dot(axis)*.38;
            double cap=cart.getMaxSpeedWithRail();
            // The cart's own tick resolves rail slopes, turns, brakes and collisions.
            // Vanilla multiplies an occupied cart's motion by .75 before applying the rail cap.
            cart.setDeltaMovement(axis.scale(Math.clamp(speed,-cap,cap)/.75).add(0,velocity.y,0));
            return true;
        }
        if(!(mount instanceof Boat boat)||boat.getControllingPassenger()!=follow)return false;
        if(Math.abs(lead.getY()-follow.getY())>1.5+spacing)return false;
        double gap=lead.position().subtract(follow.position()).horizontalDistance();
        if(pace.horizontalDistance()<.02&&gap<=spacing+.2)return false;
        var motion=pace.multiply(1,0,1).add(error.scale(.45));
        double cap=Math.min(.8,Math.max(.20,pace.horizontalDistance()+.22));
        if(motion.length()>cap)motion=motion.normalize().scale(cap);
        if(!boat.isInWater())motion=motion.scale(.45);
        boat.move(MoverType.SELF,motion);
        if(follow.getVehicle()==boat) {
            for(var rider:boat.getPassengers())boat.positionRider(rider);
            follow.connection.send(new ClientboundMoveVehiclePacket(boat));
        }
        return true;
    }
}
