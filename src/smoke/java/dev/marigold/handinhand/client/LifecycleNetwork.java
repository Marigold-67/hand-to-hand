package dev.marigold.handinhand.client;

import dev.marigold.handinhand.ConsentLedger;
import dev.marigold.handinhand.HandServer;
import dev.marigold.handinhand.HandInHand;
import java.nio.file.Files;
import java.util.UUID;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/** Exercises lifecycle cleanup against actual remote connections and a disposable integrated server. */
final class LifecycleNetwork {
    static final boolean ENABLED=Boolean.getBoolean("handinhand.lifecycleCheck");
    private static final boolean POSES=Boolean.getBoolean("handinhand.poseCompat");
    private static int phase,tick;
    private static boolean emoteStarted,emoteStopped;
    private static Entity seat;
    private static boolean reconnectStarted;
    private static ServerPlayer departed;
    private static UUID bravoId;
    private static final StringBuilder RESULTS=new StringBuilder();

    static void client(Minecraft mc) throws ReflectiveOperationException {
        if(POSES&&PairNetworkTest.ROLE.equals("alpha")&&PairNetworkTest.stage==7&&mc.player!=null){
            if(!emoteStarted&&PairNetworkTest.step>=12){
                var api=Class.forName("io.github.kosmx.emotes.api.events.client.ClientEmoteAPI");
                var assets=(Collection<?>)api.getMethod("clientEmoteList").invoke(null);
                PairNetworkTest.check(!assets.isEmpty(),"Emotecraft client did not load any emotes");
                var emote=assets.iterator().next();
                var animation=Class.forName("dev.kosmx.playerAnim.core.data.KeyframeAnimation");
                PairNetworkTest.check(Boolean.TRUE.equals(api.getMethod("playEmote",animation).invoke(null,emote)),
                    "Emotecraft declined to play the test emote");
                emoteStarted=true;
                PairNetworkTest.write("EMOTE-STARTED.txt","playing");
            }
            if(emoteStarted&&!emoteStopped&&PairNetworkTest.step>=105){
                var api=Class.forName("io.github.kosmx.emotes.api.events.client.ClientEmoteAPI");
                api.getMethod("stopEmote").invoke(null);
                emoteStopped=true;
                PairNetworkTest.write("EMOTE-STOPPED.txt","stopped");
            }
        }
        if(reconnectStarted||!PairNetworkTest.ROLE.equals("bravo")||mc.level!=null
            ||!Files.exists(PairNetworkTest.SHARED.resolve("RECONNECT.txt")))return;
        reconnectStarted=true;
        var address="127.0.0.1:"+System.getProperty("handinhand.pairPort");
        ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(address),
            new ServerData("Hand pair lifecycle test",address,ServerData.Type.LAN),false,null);
    }

    private static void pass(String message) {
        RESULTS.append("PASS: ").append(message).append('\n');
        PairNetworkTest.write("LIFECYCLE-RESULTS.txt",RESULTS.toString());
    }

    private static void next(){phase++;tick=0;}

    private static void link(ServerPlayer a,ServerPlayer b) {
        var request=HandServer.ask(a,b);
        HandServer.accept(b,request.token());
    }

    private static boolean clear(ServerPlayer player) {
        return HandServer.state(player.server).pair(player.getUUID())==null
            &&!HandServer.isControlled(player)&&!HandServer.isLifted(player)
            &&player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(HandServer.SPEED)==null;
    }

    static void server(MinecraftServer server) throws ReflectiveOperationException {
        var a=PairNetworkTest.named(server,"Pair_Alpha");
        var b=PairNetworkTest.named(server,"Pair_Bravo");
        if(a==null||b==null&&phase<5)return;
        tick++;
        PairNetworkTest.write("state.txt",phase+" "+tick+" 0");
        var ledger=HandServer.state(server);
        switch(phase){
            case 0 -> {
                if(tick==1){
                    a.setGameMode(GameType.CREATIVE);
                    b.setGameMode(GameType.SURVIVAL);
                    server.overworld().getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true,server);
                    PairNetworkTest.resetPosition(a,-.45,80,0);
                    PairNetworkTest.resetPosition(b,.45,80,0);
                    bravoId=b.getUUID();
                }
                if(tick<30)return;
                if(POSES){link(a,b);phase=7;tick=0;return;}
                ConsentLedger.Request request=HandServer.ask(a,b);
                try {
                    HandServer.accept(a,request.token());
                    throw new AssertionError("A sender accepted their own request");
                } catch(IllegalStateException expected) {}
                ledger.decline(b.getUUID(),request.token(),server.overworld().getGameTime());
                PairNetworkTest.check(clear(a)&&clear(b),"Declining left pair or motion state");
                pass("An unauthorized acceptance is rejected and declining leaves both players free");
                next();
            }
            case 1 -> {
                if(tick<105)return;
                link(a,b);
                PairNetworkTest.check(ledger.pair(bravoId)!=null,"Teleport test requires an active pair");
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp Pair_Bravo 12 82 0");
                next();
            }
            case 2 -> {
                if(tick==20){
                    PairNetworkTest.check(clear(a)&&clear(b),"Teleport left a pair, modifier or flight state");
                    pass("A command teleport releases both participants and clears movement control");
                    PairNetworkTest.resetPosition(b,.45,80,0);
                }
                if(tick<105)return;
                link(a,b);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"execute in minecraft:the_nether run tp Pair_Bravo 0 90 0");
                next();
            }
            case 3 -> {
                if(tick==20){
                    PairNetworkTest.check(b.level().dimension()==Level.NETHER&&clear(a)&&clear(b),"Dimension transition left a pair");
                    pass("A real dimension transition clears the link and motion state");
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"execute in minecraft:overworld run tp Pair_Bravo 0.45 80 0");
                }
                if(tick<105)return;
                link(a,b);
                departed=b;
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"kill Pair_Bravo");
                next();
            }
            case 4 -> {
                if(tick<105)return;
                PairNetworkTest.check(b!=departed&&b.isAlive()&&clear(a)&&clear(b),"Respawn reused or restored the dead player's pair");
                pass("Death and normal respawn remove the pairing and do not restore it");
                PairNetworkTest.resetPosition(a,-.45,80,0);
                PairNetworkTest.resetPosition(b,.45,80,0);
                next();
            }
            case 5 -> {
                if(tick==20){
                    link(a,b);
                    departed=b;
                    b.connection.disconnect(Component.literal("Reconnecting in lifecycle test"));
                }
                if(tick<35)return;
                PairNetworkTest.check(b==null&&clear(a)&&ledger.pair(bravoId)==null,"Disconnect left a pair for an offline player");
                pass("A real TCP disconnect removes both ends of a pairing");
                PairNetworkTest.write("RECONNECT.txt","ready");
                next();
            }
            case 6 -> {
                if(b==null||tick<HandInHand.COOLDOWN.get()*20+10)return;
                PairNetworkTest.check(b!=departed&&b.getUUID().equals(bravoId)&&clear(a)&&clear(b),"Reconnect restored an expired pairing");
                pass("The same remote player reconnects with normal movement and no stale pairing");
                var request=HandServer.ask(a,b);
                HandServer.accept(b,request.token());
                PairNetworkTest.check(ledger.pair(bravoId)!=null,"Reconnected players could not form a new consented pair");
                pass("The reconnected players can form a fresh consented pair");
                if(POSES){next();return;}
                HandServer.release(a,"");
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
            case 7 -> {
                if(tick==32){
                    PairNetworkTest.check(Files.exists(PairNetworkTest.SHARED.resolve("EMOTE-STARTED.txt")),
                        "The client did not start an emote");
                    var api=Class.forName("io.github.kosmx.emotes.api.events.server.ServerEmoteAPI");
                    PairNetworkTest.check(api.getMethod("getPlayedEmote",UUID.class).invoke(null,a.getUUID())!=null
                        &&ledger.pair(bravoId)!=null,"Live emote synchronization lost the hand-holding session");
                    pass("A real Emotecraft client plays an emote while linked, and the server synchronizes it");
                }
                if(tick<130)return;
                PairNetworkTest.check(Files.exists(PairNetworkTest.SHARED.resolve("EMOTE-STOPPED.txt")),
                    "The client did not stop its emote");
                var api=Class.forName("io.github.kosmx.emotes.api.events.server.ServerEmoteAPI");
                PairNetworkTest.check(api.getMethod("getPlayedEmote",UUID.class).invoke(null,a.getUUID())==null
                    &&ledger.pair(bravoId)!=null,"Stopping the emote left stale motion or emote state");
                pass("Stopping the emote keeps the existing handhold and clears synced emote playback");
                var pos=new BlockPos(0,79,0);
                b.level().setBlockAndUpdate(pos,Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                var seatType=Class.forName("bl4ckscor3.mod.sit.SitEntity");
                seat=(Entity)seatType.getConstructor(Level.class,BlockPos.class).newInstance(b.level(),pos);
                b.level().addFreshEntity(seat);
                PairNetworkTest.check(b.startRiding(seat,true),"The Sit fixture could not mount its actual seat entity");
                next();
            }
            case 8 -> {
                if(tick<20)return;
                PairNetworkTest.check(b.getVehicle()==seat&&clear(a)&&clear(b),"A Sit seat did not safely interrupt the pair");
                pass("Mounting the Sit mod's seat releases hands and clears movement control");
                b.stopRiding();
                PairNetworkTest.resetPosition(b,.45,80,0);
                next();
            }
            case 9 -> {
                if(tick<110)return;
                link(a,b);
                PairNetworkTest.check(ledger.pair(bravoId)!=null&&b.getVehicle()==null,"Dismount left stale seating or hand state");
                HandServer.release(a,"");
                pass("Dismounting from Sit permits a fresh request and normal release");
                PairNetworkTest.write("DONE.txt","COMPLETE");
            }
        }
    }
}

