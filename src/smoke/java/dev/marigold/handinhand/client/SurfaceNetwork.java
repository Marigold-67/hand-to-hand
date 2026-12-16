package dev.marigold.handinhand.client;

import dev.marigold.handinhand.HandInHand;
import dev.marigold.handinhand.HandServer;
import dev.marigold.handinhand.HandTether;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** Repeats narrow mixed terrain with both controls, then exercises vanilla rider and swim control. */
final class SurfaceNetwork {
    static final boolean ENABLED=Boolean.getBoolean("handinhand.surfacesCheck");
    private static final StringBuilder RESULTS=new StringBuilder();
    private static final StringBuilder TRACE=new StringBuilder("phase,tick,ax,ay,az,bx,by,bz,linked,controlled\n");
    private static final StringBuilder RENDER=new StringBuilder("phase,tick,gap,midY,forward\n");
    private static int phase=Integer.getInteger("handinhand.surfacesStart",0),tick;
    private static double maxA,maxB,maxGap;
    private static boolean firstRight,secondRight,bothSwimming,wasControlled;
    private static int takeoff,release;
    private static boolean boosted;
    private static int rockets;
    private static long longFlightStart;
    private static final java.util.Set<Long> visitedChunks=new java.util.HashSet<>();
    private static Boat boat;
    private static Minecart cartA,cartB;

    static void pass(String value) {
        RESULTS.append("PASS: ").append(value).append('\n');
        PairNetworkTest.write("SURFACE-RESULTS.txt",RESULTS.toString());
    }
    static void next() {
        PairNetworkTest.write("SURFACE-TRACE.csv",TRACE.toString());
        phase++;tick=0;maxA=0;maxB=0;maxGap=0;wasControlled=false;
    }
    static void link(ServerPlayer a,ServerPlayer b,boolean forced) {
        if(forced) HandServer.grab(a,b);
        else HandServer.accept(b,HandServer.ask(a,b).token());
        firstRight=HandServer.heldSide(a);secondRight=HandServer.heldSide(b);
    }
    static boolean linked(ServerPlayer a) {return HandServer.state(a.server).pair(a.getUUID())!=null;}
    static void live(ServerPlayer a,ServerPlayer b) {
        PairNetworkTest.check(linked(a),"Link dropped in surface phase "+phase+" at "+tick+" "+a.position()+" / "+b.position());
        PairNetworkTest.check(HandServer.heldSide(a)==firstRight&&HandServer.heldSide(b)==secondRight,"Grip switched mid-link");
    }
    static void start(ServerPlayer a,ServerPlayer b,double ax,double bx,double y,double z) {
        if(linked(a))HandServer.release(a,"");
        PairNetworkTest.resetPosition(a,ax,y,z);
        PairNetworkTest.resetPosition(b,bx,y,z);
        a.yBodyRot=b.yBodyRot=0;
    }
    private static void lane(MinecraftServer server,int pattern) {
        var world=server.overworld();
        for(int x=-3;x<=3;x++)for(int z=-1;z<=20;z++)for(int y=80;y<=86;y++)
            world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        for(int z=3;z<=12;z++) {
            int height=(z-3)/2;
            if(pattern==0) {
                for(int y=80;y<80+height;y++)world.setBlockAndUpdate(new BlockPos(-1,y,z),Blocks.STONE.defaultBlockState());
                world.setBlockAndUpdate(new BlockPos(-1,80+height,z),z%2==1
                    ?Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH)
                    :Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.DOUBLE));
            } else {
                for(int y=80;y<=80+height;y++)world.setBlockAndUpdate(new BlockPos(-1,y,z),Blocks.STONE.defaultBlockState());
            }
        }
        for(int z=13;z<=20;z++) {
            int height=z<=15?5:Math.max(0,20-z);
            for(int y=80;y<80+height;y++)world.setBlockAndUpdate(new BlockPos(-1,y,z),Blocks.STONE.defaultBlockState());
        }
    }
    private static void basin(MinecraftServer server) {
        var world=server.overworld();
        for(int x=-4;x<=4;x++)for(int z=-2;z<=15;z++) {
            for(int y=78;y<=85;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            world.setBlockAndUpdate(new BlockPos(x,77,z),Blocks.STONE.defaultBlockState());
            if(z>=2&&z<=10) {
                for(int y=78;y<=79;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.WATER.defaultBlockState());
            } else {
                world.setBlockAndUpdate(new BlockPos(x,78,z),Blocks.STONE.defaultBlockState());
                world.setBlockAndUpdate(new BlockPos(x,79,z),Blocks.STONE.defaultBlockState());
            }
        }
    }
    static void input(MovementInputUpdateEvent event) {
        var mc=Minecraft.getInstance();
        var input=event.getInput();
        boolean alpha=PairNetworkTest.ROLE.equals("alpha");
        int part=PairNetworkTest.stage, time=PairNetworkTest.step;
        input.forwardImpulse=0;input.leftImpulse=0;input.jumping=false;input.shiftKeyDown=false;
        mc.player.setYRot(0);mc.player.setXRot(0);mc.player.setSprinting(false);
        if(part>=30){ServerReportNetwork.input(event,part,time,alpha);return;}
        if(part>=1&&part<=6&&part%2==1&&alpha&&time>15&&time<270) {
            input.forwardImpulse=1;
            if(mc.player.onGround()&&!mc.level.noCollision(mc.player,mc.player.getBoundingBox().move(0,0,.32))) {
                if(part!=1||time>120)input.jumping=true;
            }
        }
        if(part==7&&time>38&&alpha) {
            input.up=time<90;
            input.forwardImpulse=input.up?1:0;
        }
        if(part==10&&time>22&&time<76) {
            mc.player.setSprinting(true);input.forwardImpulse=1;
        }
        if((part==13||part==15)&&alpha&&time>15&&time<180)input.forwardImpulse=1;
        if(part==17||part==21)mc.player.setXRot(35);
        if(part==29&&alpha&&time>10){
            input.forwardImpulse=1;
            if(mc.player.isFallFlying()){
                mc.player.setXRot(-2);
                mc.player.setYRot((float)(18*Math.sin(time/145.0)+Math.max(0,Math.min(55,(time-1050)/9.0))));
            }
        }
        if(part==29&&!alpha&&time>100){
            mc.player.setYRot((float)(40*Math.sin(time/65.0)));
            input.leftImpulse=time%170<17?.6f:0;
        }
        if((part==25||part==27)&&alpha&&time>10&&time<130){
            input.forwardImpulse=1;
            if(mc.player.isFallFlying())mc.player.setXRot(24);
        }
        if(part==27&&!alpha&&time>=53&&!PairNetworkTest.keySent&&PairClient.controlled(mc.player.getUUID())) {
            net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_H));
            PairNetworkTest.keySent=true;
        }
        if(part==19&&time>38&&alpha){input.up=time<75;input.forwardImpulse=input.up?1:0;}
        if(part==23&&alpha&&time>15&&time<190)input.forwardImpulse=1;
        if(part==11&&time>105&&time<235) {
            input.forwardImpulse=1;input.jumping=mc.player.isInWater();
        }
    }
    static void rendered(net.minecraft.client.player.AbstractClientPlayer a,net.minecraft.client.player.AbstractClientPlayer b,
                         dev.marigold.handinhand.HandGeometry.V endA,dev.marigold.handinhand.HandGeometry.V endB) {
        double y=(endA.y()+endB.y())*.5-(a.getY()+b.getY())*.5;
        double z=(endA.z()+endB.z()-a.getZ()-b.getZ())*.5;
        RENDER.append(PairNetworkTest.stage).append(',').append(PairNetworkTest.step).append(',')
            .append(endA.sub(endB).length()).append(',').append(y).append(',').append(z).append('\n');
        if(PairNetworkTest.renderFrame%30==0)flushRender();
    }
    static void flushRender(){PairNetworkTest.write(PairNetworkTest.ROLE+"-surface-render.csv",RENDER.toString());}

    static void server(MinecraftServer server,ServerPlayer a,ServerPlayer b) throws Exception {
        tick++;
        PairNetworkTest.write("state.txt",phase+" "+tick+" 0");
        boolean delayed=phase==5||phase==27||phase==45||phase==49||phase==29&&(tick>=450&&tick<790||tick>=1450&&tick<1760);
        PairNetworkTest.write("NETWORK.json",delayed
            ?"{\"name\":\"surface delayed\",\"one_way_ms\":115,\"jitter_ms\":[0,15,-12]}"
            :"{\"name\":\"surface baseline\",\"one_way_ms\":20,\"jitter_ms\":[0]}");
        boolean controlled=HandServer.isControlled(b);
        TRACE.append(phase).append(',').append(tick).append(',')
             .append(a.getX()).append(',').append(a.getY()).append(',').append(a.getZ()).append(',')
             .append(b.getX()).append(',').append(b.getY()).append(',').append(b.getZ()).append(',')
             .append(linked(a)).append(',').append(controlled).append('\n');
        if(tick%20==0)PairNetworkTest.write("SURFACE-TRACE.csv",TRACE.toString());
        if(phase>=30){ServerReportNetwork.server(a,b,phase,tick);return;}
        if(phase<=5&&phase%2==0) {
            if(tick==1) {
                a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                server.overworld().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,server);
                HandInHand.ROLEPLAY_GRAB.set(true);HandInHand.GRAB_REQUIRES_OP.set(false);
                start(a,b,-.50,.40,80,0);lane(server,phase==0?0:1);
                if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
            }
            if(tick>=110){link(a,b,phase!=4);next();}
            return;
        }
        if(phase<6) {
            live(a,b);
            maxA=Math.max(maxA,a.getY());maxB=Math.max(maxB,b.getY());
            maxGap=Math.max(maxGap,a.position().subtract(b.position()).horizontalDistance());
            wasControlled|=controlled;
            if(tick<305)return;
            PairNetworkTest.check(maxA>84.9&&maxB>84.9&&a.getZ()>20&&b.getZ()>19&&wasControlled,
                "Narrow terrain phase "+phase+" peaks "+maxA+"/"+maxB+" end "+a.position()+"/"+b.position());
            pass("Narrow "+(phase==1?"stairs/slabs under G":phase==3?"full-block hill under G":"full-block hill under H with 230-ms configured delay")
                +" peaks "+maxA+"/"+maxB+", horizontal gap "+maxGap);
            next();return;
        }
        switch(phase) {
            case 6 -> {
                if(tick==1){start(a,b,-.45,.45,80,0);basin(server);}
                if(tick>=110)next();
            }
            case 7 -> {
                if(tick==1){
                    boat=new Boat(server.overworld(),0,79.8,5);server.overworld().addFreshEntity(boat);
                    a.startRiding(boat,true);b.startRiding(boat,true);
                }
                if(tick==30){link(a,b,false);maxA=boat.getZ();}
                if(tick<=30)return;
                live(a,b);
                PairNetworkTest.check(!controlled&&a.getVehicle()==boat&&b.getVehicle()==boat,"Native shared boat seating lost");
                if(tick>=88) {
                    PairNetworkTest.check(Math.abs(boat.getZ()-maxA)>.35,"Shared boat never rowed");
                    pass("Two riders form a new grip in one boat and row with native seats");
                    a.stopRiding();b.stopRiding();boat.discard();HandServer.release(a,"");next();
                }
            }
            case 8 -> {
                if(tick==1){
                    var world=server.overworld();
                    for(int x=-1;x<=0;x++)for(int z=19;z<33;z++)
                        world.setBlockAndUpdate(new BlockPos(x,80,z),Blocks.RAIL.defaultBlockState());
                    start(a,b,-.5,.5,80,20);
                    cartA=new Minecart(world,-.5,80.1,20.5);cartB=new Minecart(world,.5,80.1,20.5);
                    world.addFreshEntity(cartA);world.addFreshEntity(cartB);a.startRiding(cartA,true);b.startRiding(cartB,true);
                }
                if(tick<105){
                    cartA.setDeltaMovement(Vec3.ZERO);cartB.setDeltaMovement(Vec3.ZERO);
                    cartA.setPos(-.5,80.0625,20.5);cartB.setPos(.5,80.0625,20.5);
                }
                if(tick==105)link(a,b,false);
                if(tick<=105)return;
                live(a,b);
                PairNetworkTest.check(!controlled&&a.getVehicle()==cartA&&b.getVehicle()==cartB,"Native minecart seating lost");
                if(tick<157){cartA.setDeltaMovement(0,0,.14);cartB.setDeltaMovement(0,0,.14);}
                if(tick>=163) {
                    PairNetworkTest.check(cartA.getZ()>25&&cartB.getZ()>25,"Both minecarts should travel along rails");
                    pass("Two adjacent minecart riders establish a grip and travel parallel rails");
                    cartA.setDeltaMovement(Vec3.ZERO);cartB.setDeltaMovement(Vec3.ZERO);next();
                }
            }
            case 9 -> {
                if(tick==1){
                    // Give the towed cart an actual dead end independent of the leading cart's route.
                    int end=(int)Math.floor(cartB.getZ())+2;
                    server.overworld().setBlockAndUpdate(new BlockPos(0,80,end),Blocks.STONE.defaultBlockState());
                }
                if(tick<40)cartA.setDeltaMovement(0,0,.30);
                maxGap=Math.max(maxGap,a.distanceTo(b));
                if(tick<70)return;
                PairNetworkTest.check(!linked(a)&&maxGap>HandInHand.RELEASE_DISTANCE.get(),"A cart blocked at a dead end must separate safely");
                pass("Riders release automatically when one track ends and its partner's cart continues");
                a.stopRiding();b.stopRiding();cartA.discard();cartB.discard();
                start(a,b,-.45,.45,78.05,3);
                a.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,600));b.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,600));
                next();
            }
            case 10 -> {
                if(tick==24){
                    PairNetworkTest.check(a.isInWater()&&b.isInWater(),"Underwater initiation fixture is dry");
                    link(a,b,false);
                }
                if(tick>24){live(a,b);PairNetworkTest.check(!controlled,"Native swim movement took follower authority");}
                bothSwimming|=a.isSwimming()&&b.isSwimming();
                if(tick<105)return;
                PairNetworkTest.check(bothSwimming&&a.getZ()>4&&b.getZ()>4,"Real swim stroke or progress missing");
                pass("Both players establish a link underwater, sprint-swim and retain native motion");
                start(a,b,-.45,.45,80,.5);next();
            }
            case 11 -> {
                if(tick==105)link(a,b,false);
                if(tick>105) {
                    live(a,b);
                    if(a.isInWater()&&b.isInWater())maxA=1;
                    if(maxA==1&&!a.isInWater()&&!b.isInWater()&&a.getZ()>11&&b.getZ()>11)maxB=1;
                }
                if(tick<245)return;
                PairNetworkTest.check(maxA==1&&maxB==1,"Pair failed whole land-water-land traversal "+a.position()+" / "+b.position());
                pass("An existing link survives wading into water and returning to land");
                HandServer.release(a,"");next();
            }
            case 12, 14 -> {
                if(tick==1) {
                    a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                    server.overworld().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,server);
                    HandInHand.ROLEPLAY_GRAB.set(true);HandInHand.GRAB_REQUIRES_OP.set(false);
                    if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
                    var world=server.overworld();
                    for(int x=-4;x<=4;x++)for(int z=-1;z<=20;z++)for(int y=79;y<=84;y++)
                        world.setBlockAndUpdate(new BlockPos(x,y,z),y<80+(z<4?5:z<9?3:0)?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
                    start(a,b,-.45,.45,85,0);
                }
                if(tick>=110){link(a,b,phase==14);next();}
            }
            case 13, 15 -> {
                live(a,b);
                PairNetworkTest.check(a.getY()>=79.9&&b.getY()>=79.9,"Descent fell through terrain");
                if(b.onGround()&&b.getY()>82.99&&b.getY()<83.01&&b.getZ()>4&&b.getZ()<9)maxA=1;
                if(b.onGround()&&b.getY()>79.99&&b.getY()<80.01&&b.getZ()>9)maxB=1;
                if(tick<185)return;
                PairNetworkTest.check(maxA==1&&maxB==1&&a.getZ()>14&&b.getZ()>14,
                    "Missed a two- or three-block landing: "+maxA+"/"+maxB+" "+a.position()+"/"+b.position());
                pass("Both land after separate two- and three-block descents and keep moving under "+(phase==13?"H":"G"));
                HandServer.release(a,"");next();
            }
            case 16 -> {
                if(tick==1) {
                    a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                    server.overworld().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,server);
                    if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
                    var world=server.overworld();
                    for(int x=-2;x<=2;x++)for(int z=51;z<=56;z++)
                        world.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.SMOOTH_STONE.defaultBlockState());
                    a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    start(a,b,-.45,.45,101,55.8);
                }
                if(tick>=110){PairNetworkTest.resetPosition(a,-.45,100.8,56.9);PairNetworkTest.resetPosition(b,.45,100.8,56.9);next();}
            }
            case 18 -> {
                if(tick==1){
                    a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                    server.overworld().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,server);
                    HandInHand.ROLEPLAY_GRAB.set(true);HandInHand.GRAB_REQUIRES_OP.set(false);
                    ClientSmoke.scale(a,.65f);ClientSmoke.scale(b,1.5f);
                    basin(server);
                    start(a,b,-.45,.45,80,.5);
                    a.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,900));
                    b.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,900));
                }
                if(tick>=110){link(a,b,false);next();}
            }
            case 19 -> {
                if(tick==1){
                    PairNetworkTest.resetPosition(b,.65,78.05,4);
                    boat=new Boat(server.overworld(),-.55,79.8,4);
                    server.overworld().addFreshEntity(boat);a.startRiding(boat,true);
                }
                if(tick==35)maxA=boat.getZ();
                bothSwimming|=b.isInWater();
                wasControlled|=controlled;
                PairNetworkTest.check(a.getVehicle()==boat,"Mixed boat/swimmer lost its native seat");
                live(a,b);
                if(tick>=74){
                    PairNetworkTest.check(bothSwimming&&wasControlled&&boat.getZ()>maxA+.6&&b.getZ()>4.5,"Boat must tow the passive swimmer");
                    pass("A .65x boat rider tows a passive 1.50x swimmer while staying linked");
                    a.stopRiding();boat.discard();next();
                }
            }
            case 20 -> {
                if(tick==1){
                    ClientSmoke.scale(a,.90f);ClientSmoke.scale(b,1.15f);
                    for(int x=-2;x<=2;x++)for(int z=51;z<=56;z++)
                        server.overworld().setBlockAndUpdate(new BlockPos(x,110,z),Blocks.SMOOTH_STONE.defaultBlockState());
                    a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    start(a,b,-.45,.45,111,55.8);
                }
                if(tick>=110){PairNetworkTest.resetPosition(a,-.45,110.8,56.9);PairNetworkTest.resetPosition(b,.45,110.8,56.9);next();}
            }
            case 21 -> {
                if(tick==6){a.startFallFlying();b.startFallFlying();}
                if(tick==14)link(a,b,false);
                if(tick==22){
                    live(a,b);
                    a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET));
                    var use=net.minecraft.world.item.Items.FIREWORK_ROCKET.use(a.level(),a,net.minecraft.world.InteractionHand.MAIN_HAND);
                    PairNetworkTest.check(use.getResult().consumesAction(),"Vanilla rocket boost did not fire");
                }
                if(tick>14){
                    maxGap=Math.max(maxGap,a.distanceTo(b));
                    PairNetworkTest.check(!controlled,"Unboosted glider should remain in charge of their own flight");
                }
                if(tick<85)return;
                PairNetworkTest.check(maxGap>4.5&&!linked(a),"Sustained one-sided rocket boost should release: "+maxGap);
                pass("A unilateral rocket accelerates one pilot and releases the grip after sustained separation");
                next();
            }
            case 22 -> {
                if(tick==1){
                    ClientSmoke.scale(a,.65f);ClientSmoke.scale(b,1.5f);
                    var world=server.overworld();
                    for(int x=-3;x<=3;x++)for(int z=-1;z<=20;z++)for(int y=79;y<=89;y++){
                        int surface=z<4?85:z<9?83:80;
                        boolean roof=x>=-2&&x<=1&&z<=12&&y==surface+3;
                        world.setBlockAndUpdate(new BlockPos(x,y,z),y<surface||roof?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
                    }
                    start(a,b,-.38,.38,85,0);
                }
                if(tick>=110){link(a,b,true);next();}
            }
            case 23 -> {
                live(a,b);
                PairNetworkTest.check(server.overworld().noCollision(b,b.getBoundingBox().deflate(.001)),"Dragged player entered a block");
                if(b.onGround()&&Math.abs(b.getY()-83)<.02&&b.getZ()>=4)maxA=1;
                if(b.onGround()&&Math.abs(b.getY()-80)<.02&&b.getZ()>=9)maxB=1;
                if(tick==65) {
                    PairNetworkTest.check(b.getZ()<5,"Blocked ledge should stop the oversized follower");
                    pass("A low ceiling stops the oversized follower without clipping or losing the grip");
                    for(int x=-2;x<=1;x++){
                        for(int z=4;z<=5;z++)server.overworld().setBlockAndUpdate(new BlockPos(x,86,z),Blocks.AIR.defaultBlockState());
                        for(int z=9;z<=10;z++)server.overworld().setBlockAndUpdate(new BlockPos(x,83,z),Blocks.AIR.defaultBlockState());
                    }
                }
                if(tick<215)return;
                PairNetworkTest.check(maxA==1&&maxB==1&&b.getZ()>13,"Cramped drop lost a landing: "+maxA+"/"+maxB+" "+b.position());
                pass("The oversized dragged follower recovers after the lip is cleared and lands the two- and three-block drops");
                HandServer.release(a,"");next();
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
            case 24,26 -> {
                if(tick==1){
                    a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                    server.overworld().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE).set(false,server);
                    HandInHand.ROLEPLAY_GRAB.set(true);HandInHand.GRAB_REQUIRES_OP.set(false);
                    if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
                    a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.item.ItemStack.EMPTY);
                    var world=server.overworld();
                    for(int x=-3;x<=3;x++)for(int z=-1;z<=3;z++)
                        world.setBlockAndUpdate(new BlockPos(x,100,z),z<3?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
                    start(a,b,-.45,.45,101,0);
                    takeoff=0;release=0;boosted=false;
                }
                if(tick>=110){
                    if(phase==24&&!Boolean.getBoolean("handinhand.tetherScaled")){
                        link(b,a,false);
                        firstRight=HandServer.heldSide(a);secondRight=HandServer.heldSide(b);
                    } else link(a,b,phase==26);
                    next();
                }
            }
            case 25,27 -> {
                if(takeoff==0&&a.getZ()>3.25&&!a.onGround()){
                    PairNetworkTest.check(linked(a),"Pre-flight link must still be active");
                    a.startFallFlying();
                    takeoff=tick;
                }
                if(phase==25&&takeoff>0&&tick==takeoff+8){
                    PairNetworkTest.check(HandServer.isLifted(b),"Wingless participant not lifted by Elytra before boost");
                    a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET));
                    boosted=net.minecraft.world.item.Items.FIREWORK_ROCKET.use(a.level(),a,net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction();
                }
                if(a.isFallFlying()&&takeoff>0){
                    maxA=Math.max(maxA,Math.min(a.getZ(),b.getZ()));
                    if(HandServer.isLifted(b)&&b.getY()>83&&!b.onGround())wasControlled=true;
                    if(linked(a))maxGap=Math.max(maxGap,a.distanceTo(b));
                }
                PairNetworkTest.check(!b.isFallFlying()&&!b.getAbilities().mayfly&&!b.getAbilities().flying
                    &&b.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(),
                    "Wingless partner received Elytra or flight permission");
                if(phase==25) {
                    live(a,b);
                    if(a.onGround()&&b.onGround()&&a.getZ()>15&&b.getZ()>15)maxB=1;
                    if(tick<182)return;
                    PairNetworkTest.check(takeoff>0&&boosted&&wasControlled&&maxB==1&&maxA>15,
                        "Expected wingless transport, boost and linked landing: "+maxA+"/"+maxB+" positions "+a.position()+"/"+b.position());
                    pass("H carries a wingless passenger, survives a real rocket boost and keeps the grip through landing. Maximum flight gap "+maxGap);
                    HandServer.release(a,"");next();return;
                }
                if(!linked(a)&&release==0){
                    release=tick;maxB=b.getY();
                    PairNetworkTest.check(tick>=53&&b.getY()>83&&a.isFallFlying(),"Test grip released before the midair H key");
                }
                if(tick<160)return;
                PairNetworkTest.check(takeoff>0&&wasControlled&&release>=53&&!linked(a)&&!HandServer.isLifted(b)
                    &&b.onGround()&&b.getY()<maxB-2,
                    "Expected a real G tow and native fall on H release: "+maxA+"/"+maxB+" release "+release+" current "+b.position());
                pass("G carries a wingless passenger with 230-ms configured delay. The passenger's H key releases in midair and gravity takes over");
                next();
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
            case 28 -> {
                if(tick==1){
                    a.setGameMode(GameType.SURVIVAL);b.setGameMode(GameType.SURVIVAL);
                    if(Boolean.getBoolean("handinhand.tetherScaled")){ClientSmoke.scale(a,.9f);ClientSmoke.scale(b,1.15f);}
                    a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
                    b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.item.ItemStack.EMPTY);
                    var world=server.overworld();
                    for(int x=-3;x<=3;x++)for(int z=-1;z<=3;z++)
                        world.setBlockAndUpdate(new BlockPos(x,155,z),z<3?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
                    start(a,b,-.45,.45,156,0);
                    takeoff=0;rockets=0;visitedChunks.clear();
                }
                if(tick>=110){link(a,b,false);next();}
            }
            case 29 -> {
                live(a,b);
                if(takeoff==0&&a.getZ()>3.25&&!a.onGround()){
                    a.startFallFlying();
                    takeoff=tick;
                    longFlightStart=System.nanoTime();
                }
                if(takeoff==0)return;
                int flown=tick-takeoff;
                if(flown>=10&&(flown-10)%42==0){
                    a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET));
                    PairNetworkTest.check(net.minecraft.world.item.Items.FIREWORK_ROCKET.use(a.level(),a,net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction(),
                        "Long-duration boost failed at "+flown);
                    rockets++;
                }
                if(flown>8){
                    PairNetworkTest.check(a.isFallFlying()&&HandServer.isLifted(b)&&b.getY()>100&&!b.onGround()
                        &&!b.isFallFlying()&&!b.getAbilities().mayfly,"Long-duration passenger stopped being towed at "+flown+" "+b.position());
                    maxGap=Math.max(maxGap,a.distanceTo(b));
                    visitedChunks.add(a.chunkPosition().toLong());
                }
                if(flown<2400)return;
                PairNetworkTest.check(rockets>=50&&visitedChunks.size()>60&&b.getZ()>1200,
                    "Long-duration flight did not cover enough terrain: "+rockets+" rockets, "+visitedChunks.size()+" chunks, "+b.position());
                pass("Wingless towing stays active for 2400 flight ticks ("+Math.round((System.nanoTime()-longFlightStart)/1e9)
                    +" seconds wall time), "+rockets+" rocket boosts, "+visitedChunks.size()+" chunks, over "
                    +Math.round(b.getZ())+" blocks north-south displacement, and a maximum pair gap of "+maxGap+" blocks");
                next();
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
            case 17 -> {
                if(tick==6) {a.startFallFlying();b.startFallFlying();}
                if(tick==9) {
                    PairNetworkTest.check(a.isFallFlying()&&b.isFallFlying(),"Both players must be actually gliding before handhold");
                    link(a,b,false);
                }
                if(tick<=9)return;
                live(a,b);
                if(a.isFallFlying()&&b.isFallFlying()) {
                    PairNetworkTest.check(!controlled,"Gliding was overridden by tether movement");
                    maxA=Math.max(maxA,Math.min(a.getZ(),b.getZ()));
                }
                if(a.onGround()&&b.onGround()&&!a.isFallFlying()&&!b.isFallFlying())maxB=1;
                if(tick<155)return;
                PairNetworkTest.check(maxA>60&&maxB==1,"Expected both Elytra players to glide and land while linked: "+maxA+"/"+maxB+" "+a.position()+"/"+b.position());
                pass("Both players establish a link during Elytra flight, glide with native controls, and land holding hands");
                HandServer.release(a,"");next();
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
        }
    }
}
