package dev.marigold.handinhand.client;

import dev.marigold.handinhand.HandInHand;
import dev.marigold.handinhand.HandServer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Regressions for the four issues found during server play. */
final class ServerReportNetwork {
    private static Entity mountA,mountB;
    private static boolean initialized,damageInTether,damageListener,boost;
    private static int takeoff,originalGrace;
    private static double distanceBeforeTakeoff;
    private static double peakA,peakB,previousZ,maxTerrainGap;
    private static int stalled,maxStall,descents;
    private static Vec3 settledPosition;
    private static double settledDrift;
    private static final String[] TRANSPORT = {
        "minecart towing a walking partner","walking partner towing a minecart",
        "one minecart towing a second minecart","boat towing a walking partner",
        "walking partner towing a boat","one boat towing a second boat","boat towing a minecart","minecart towing a boat"
    };

    static void input(MovementInputUpdateEvent event,int part,int tick,boolean alpha) {
        var input=event.getInput();
        input.up=input.down=input.left=input.right=false;
        if(part==47||part==49){
            if(alpha&&tick>=16&&Minecraft.getInstance().player.getZ()<5.3)input.forwardImpulse=1;
            return;
        }
        if(part==43||part==45){
            if(alpha&&tick>=14&&tick<215){
                var player=Minecraft.getInstance().player;
                input.forwardImpulse=1;
                double z=player.getZ();
                boolean fullStep=z>2&&z<3||z>22&&z<23;
                input.jumping=fullStep&&player.onGround()&&!player.level().noCollision(player,player.getBoundingBox().move(0,0,.32));
            }
            return;
        }
        if(!alpha||(part>=32&&part<=39?tick<84||tick>=145:tick<14||tick>=115))return;
        if(part==31||part==33||part==35||part==36||part==37||part==38||part==39||part==41) {
            input.up=true;
            input.forwardImpulse=1;
        }
        if(part==41)Minecraft.getInstance().player.setXRot(-7);
    }

    private static void damage(LivingDamageEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer player&&player.getGameProfile().getName().equals("Pair_Bravo")) {
            damageInTether|=StackWalker.getInstance().walk(stack->stack.anyMatch(frame->
                frame.getClassName().equals("dev.marigold.handinhand.HandTether")&&frame.getMethodName().equals("tick")));
        }
    }

    private static void floor(ServerLevel level,boolean waterA,boolean waterB) {
        for(int x=-4;x<=4;x++)for(int z=-3;z<=43;z++) {
            boolean wet=x<0?waterA:waterB;
            level.setBlockAndUpdate(new BlockPos(x,77,z),Blocks.STONE.defaultBlockState());
            for(int y=78;y<=79;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),(wet?Blocks.WATER:Blocks.STONE).defaultBlockState());
            for(int y=80;y<=83;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
    }

    private static Boat boat(ServerPlayer player,double x,double z) {
        var boat=new Boat(player.level(),x,79.7,z);
        player.level().addFreshEntity(boat);
        player.startRiding(boat,true);
        return boat;
    }

    private static Minecart cart(ServerPlayer player,int lane,double z) {
        var world=player.serverLevel();
        for(int rail=-2;rail<=38;rail++)world.setBlockAndUpdate(new BlockPos(lane,80,rail),Blocks.RAIL.defaultBlockState());
        var cart=new Minecart(world,lane+.5,80.0625,z);
        world.addFreshEntity(cart);
        player.startRiding(cart,true);
        return cart;
    }

    private static void clean(ServerPlayer a,ServerPlayer b) {
        HandServer.release(a,"");
        a.stopRiding();
        b.stopRiding();
        if(mountA!=null)mountA.discard();
        if(mountB!=null)mountB.discard();
        mountA=null;
        mountB=null;
    }

    private static void mixedHill(ServerLevel world) {
        floor(world,false,false);
        for(int x=-3;x<=3;x++)for(int z=3;z<=22;z++){
            int height=z<=5?81:z==6?81:z==7?82:z<=10?83:z<=13?84:z<=17?82:79;
            for(int y=79;y<height;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
            if(z==6||z==10)
                world.setBlockAndUpdate(new BlockPos(x,height,z),Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH));
            if(z==7)world.setBlockAndUpdate(new BlockPos(x,height,z),Blocks.STONE_SLAB.defaultBlockState());
            if(height==79)world.setBlockAndUpdate(new BlockPos(x,79,z),Blocks.AIR.defaultBlockState());
        }
    }

    private static void staggeredLedge(ServerLevel world,int lower) {
        floor(world,false,false);
        for(int x=-3;x<=3;x++)for(int z=-2;z<=16;z++) {
            int height=z<(x<0?3:12)?84:lower;
            for(int y=80;y<height;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState());
        }
    }

    static void server(ServerPlayer a,ServerPlayer b,int phase,int tick) {
        var world=a.serverLevel();
        if(!initialized){
            a.setGameMode(GameType.SURVIVAL);
            b.setGameMode(GameType.SURVIVAL);
            world.getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,a.server);
            HandInHand.ROLEPLAY_GRAB.set(true);
            HandInHand.GRAB_REQUIRES_OP.set(false);
            initialized=true;
        }
        if(phase==42||phase==44){
            if(tick==1){
                clean(a,b);
                a.stopFallFlying();
                a.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
                ClientSmoke.scale(a,phase==44?1.25f:1f);
                ClientSmoke.scale(b,phase==44?.7f:1f);
                mixedHill(world);
                SurfaceNetwork.start(a,b,-.45,.45,80,0);
                peakA=peakB=previousZ=maxTerrainGap=0;
                stalled=maxStall=descents=0;
            }
            if(tick==100){SurfaceNetwork.link(a,b,phase==44);SurfaceNetwork.next();}
            return;
        }
        if(phase==43||phase==45){
            SurfaceNetwork.live(a,b);
            peakA=Math.max(peakA,a.getY());
            peakB=Math.max(peakB,b.getY());
            if(a.getZ()>2&&b.getZ()<23&&a.getZ()-b.getZ()>.65) {
                stalled=b.getZ()-previousZ<.015?stalled+1:0;
                maxStall=Math.max(maxStall,stalled);
            }else stalled=0;
            previousZ=b.getZ();
            maxTerrainGap=Math.max(maxTerrainGap,a.distanceTo(b));
            if(b.getZ()>14&&b.getZ()<18&&b.getY()<=82.01)descents|=1;
            if(b.getZ()>18&&b.getZ()<23&&b.getY()<=79.01)descents|=2;
            if(tick<240)return;
            PairNetworkTest.check(peakA>=84&&peakB>=84&&descents==3&&a.getZ()>24&&b.getZ()>24&&maxStall<19,
                "Mixed hill failed, peaks "+peakA+"/"+peakB+" descents="+descents+" stalled "+maxStall+" ticks "+a.position()+"/"+b.position());
            SurfaceNetwork.pass("Mixed full blocks, stairs, slabs, and two- and three-block descents under "
                +(phase==43?"H at normal size":"G with 1.25x and 0.70x players")+"; maximum separation "+maxTerrainGap
                +" blocks and longest behind-leader stall "+maxStall+" ticks");
            SurfaceNetwork.next();
            return;
        }
        if(phase==46||phase==48){
            if(tick==1){
                clean(a,b);
                ClientSmoke.scale(a,phase==48?.7f:1f);
                ClientSmoke.scale(b,phase==48?1.5f:1f);
                staggeredLedge(world,phase==48?81:82);
                SurfaceNetwork.start(a,b,-.48,.46,84,0);
                settledDrift=0;
            }
            if(tick==100){SurfaceNetwork.link(a,b,phase==48);SurfaceNetwork.next();}
            return;
        }
        if(phase==47||phase==49){
            SurfaceNetwork.live(a,b);
            PairNetworkTest.check(world.noCollision(b,b.getBoundingBox().deflate(.001)),"Passive partner clipped through the ledge");
            if(tick==110)settledPosition=b.position();
            if(tick>110)settledDrift=Math.max(settledDrift,b.position().distanceTo(settledPosition));
            if(tick<145)return;
            int lower=phase==49?81:82;
            PairNetworkTest.check(a.getZ()>5&&a.getZ()<7&&a.getY()<lower+.02&&b.getY()<lower+.02&&a.distanceTo(b)<1.9,
                "Passive partner stayed on the high side slot after the pilot stopped on the landing: "+a.position()+"/"+b.position());
            PairNetworkTest.check(settledDrift<.07,"Follower kept shuffling after reaching the landing: "+settledDrift);
            SurfaceNetwork.pass("An offset "+(84-lower)+"-block drop with "+(phase==47?"equal-size H":"0.70x/1.50x G")
                +" reaches the lower lane after the leader stops and settles without shuffling");
            if(phase==49)PairNetworkTest.write("DONE.txt","COMPLETE");
            else SurfaceNetwork.next();
            return;
        }
        if(phase==30) {
            if(tick==1) {
                floor(world,false,false);
                SurfaceNetwork.start(a,b,-.45,.45,80,0);
                a.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,300));
                if(!damageListener){NeoForge.EVENT_BUS.addListener(ServerReportNetwork::damage);damageListener=true;}
            }
            if(tick==80){SurfaceNetwork.link(a,b,true);SurfaceNetwork.next();}
            return;
        }
        if(phase==31) {
            if(tick==2) {
                // Place the block in front of the passenger, where only tether movement can take them.
                world.setBlockAndUpdate(new BlockPos(0,80,3),Blocks.CAMPFIRE.defaultBlockState());
            }
            if(tick<80)return;
            PairNetworkTest.check(damageInTether&&!SurfaceNetwork.linked(a)
                &&HandServer.controller(b)==null&&!HandServer.isControlled(b),
                "Campfire must damage the follower during HandTether.tick and clear the session: "+a.position()+"/"+b.position());
            SurfaceNetwork.pass("Campfire damage inside HandTether.tick releases both players, clears control and leaves the server ticking");
            b.setHealth(b.getMaxHealth());
            SurfaceNetwork.next();
            return;
        }
        if(phase>=32&&phase<=39) {
            boolean boatA=phase==35||phase==37||phase==38,boatB=phase==36||phase==37||phase==39;
            boolean cartA=phase==32||phase==34||phase==39,cartB=phase==33||phase==34||phase==38;
            if(tick==1){
                clean(a,b);
                floor(world,boatA,boatB);
                double ax=boatA?phase==37?-.78:-.70:-.5;
                double bx=boatB?phase==37?.78:.7:.5;
                SurfaceNetwork.start(a,b,ax,bx,80,.5);
            }
            if(tick==28) {
                mountA=boatA?boat(a,phase==37?-.78:-.70,.5):cartA?cart(a,-1,.5):null;
                mountB=boatB?boat(b,phase==37?.78:.7,.5):cartB?cart(b,0,.5):null;
            }
            if(tick>28&&tick<80){
                if(cartA){mountA.setDeltaMovement(Vec3.ZERO);mountA.setPos(-.5,80.0625,.5);}
                if(cartB){mountB.setDeltaMovement(Vec3.ZERO);mountB.setPos(.5,80.0625,.5);}
            }
            if(tick==80)SurfaceNetwork.link(a,b,false);
            if(tick<=80)return;
            SurfaceNetwork.live(a,b);
            if(cartA&&tick<145)mountA.setDeltaMovement(0,0,.22);
            PairNetworkTest.check(a.getVehicle()==mountA&&b.getVehicle()==mountB,"Transport dismounted a rider");
            if(tick<152)return;
            PairNetworkTest.check(a.getZ()>7&&b.getZ()>6&&a.distanceTo(b)<2.6,
                TRANSPORT[phase-32]+" did not advance together: "+a.position()+"/"+b.position());
            if(cartB)PairNetworkTest.check(((Minecart)mountB).isOnRails(),"Towed minecart left its tracks");
            SurfaceNetwork.pass(TRANSPORT[phase-32]+" with a passive partner, still linked after "+Math.round(b.getZ())+" blocks");
            SurfaceNetwork.next();
            return;
        }
        if(phase==40) {
            if(tick==1) {
                clean(a,b);
                if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
                SurfaceNetwork.start(a,b,-.45,.45,151,0);
                for(int x=-3;x<=3;x++)for(int z=-2;z<3;z++)world.setBlockAndUpdate(new BlockPos(x,150,z),Blocks.STONE.defaultBlockState());
                a.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.ELYTRA));
                b.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
                originalGrace=HandInHand.REACH_GRACE.get();
                HandInHand.REACH_GRACE.set(0);
            }
            if(tick==80){SurfaceNetwork.link(a,b,false);SurfaceNetwork.next();}
            return;
        }
        SurfaceNetwork.live(a,b);
        if(takeoff==0&&a.getZ()>3.25&&!a.onGround()) {
            a.startFallFlying();
            // Exercise a packet-burst-sized first movement before the first tow update.
            a.move(MoverType.PLAYER,new Vec3(0,0,6));
            distanceBeforeTakeoff=a.distanceTo(b);
            takeoff=tick;
            a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FIREWORK_ROCKET));
            boost=Items.FIREWORK_ROCKET.use(a.level(),a,InteractionHand.MAIN_HAND).getResult().consumesAction();
        }
        if(takeoff==0||tick<takeoff+90)return;
        PairNetworkTest.check(distanceBeforeTakeoff>HandInHand.RELEASE_DISTANCE.get()+1.5&&boost
            &&HandServer.isLifted(b)&&b.getZ()>40&&!b.isFallFlying()&&!b.getAbilities().mayfly,
            "Wingless passenger must catch up from a takeoff gap of "+distanceBeforeTakeoff+" and remain lifted: "+b.position());
        SurfaceNetwork.pass("Elytra picked up a wingless passenger across a "+distanceBeforeTakeoff
            +" block takeoff burst, immediate rocket and zero configured reach grace");
        HandInHand.REACH_GRACE.set(originalGrace);
        SurfaceNetwork.next();
    }
}
