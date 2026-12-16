package dev.marigold.handinhand;

import java.util.ArrayList;
import java.util.Deque;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds support surfaces for a passive partner. Movement still goes through Entity.move. */
public final class TerrainFollower {
    public record Step(Vec3 target, boolean hop) {}
    private record Node(Vec3 position, Node parent, double cost, double score) {}
    private record Cell(long x, long y, long z) {}
    private static final double[][] DIRECTIONS = {{.5, 0}, {-.5, 0}, {0, .5}, {0, -.5}};
    private List<Vec3> path = List.of();
    private Vec3 goal = Vec3.ZERO;
    private Vec3 airborneTarget;
    private int cooldown;

    public void reset() {
        path = List.of();
        airborneTarget = null;
        cooldown = 0;
    }

    public static boolean supported(Player player) {
        AABB bounds=player.getBoundingBox();
        var feet=new AABB(bounds.minX+.001,bounds.minY-.04,bounds.minZ+.001,
            bounds.maxX-.001,bounds.minY+.001,bounds.maxZ-.001);
        return player.level().getBlockCollisions(player,feet).iterator().hasNext();
    }

    public static double reachSlack(double aY,boolean aGrounded,double bY,boolean bGrounded) {
        double rise=Math.abs(aY-bY);
        if(rise<.25&&aGrounded==bGrounded)return 0;
        // Account for a jump's horizontal travel and room to land on separate ledges.
        return Math.min(1.65,.65+rise*.55);
    }

    private static boolean clear(Player player, Vec3 from, Vec3 to) {
        var box = player.getBoundingBox().move(from.subtract(player.position()));
        var movement=to.subtract(from);
        var allowed=Entity.collideBoundingBox(player,movement,box.deflate(.001),player.level(),List.of());
        return movement.distanceToSqr(allowed)<.001*.001;
    }

    private static Double surface(Player player, double x, double z, double y, boolean hopping, double drop) {
        double half = player.getBbWidth() / 2;
        var sample = new AABB(x-half+.002, y-drop-.05, z-half+.002, x+half-.002, y+1.06, z+half-.002);
        var heights = new TreeSet<Double>(Comparator.reverseOrder());
        for (var shape : player.level().getBlockCollisions(player, sample)) {
            for (var box : shape.toAabbs()) {
                if (box.maxX > sample.minX && box.minX < sample.maxX && box.maxZ > sample.minZ && box.minZ < sample.maxZ)
                    heights.add(box.maxY);
            }
        }
        for (double top : heights) {
            if (top > y + (hopping ? 1.05 : player.maxUpStep()) + .002 || top < y - drop)
                continue;
            var body = player.getBoundingBox().move(x-player.getX(), top-player.getY(), z-player.getZ());
            if (player.level().noCollision(player, body.deflate(.001))
                && player.level().getFluidState(BlockPos.containing(x, top+.05, z)).isEmpty()) return top;
        }
        return null;
    }

    private static Vec3 neighbor(Player player, Vec3 from, double dx, double dz, boolean hopping, double drop) {
        Double y = surface(player, from.x+dx, from.z+dz, from.y, hopping,drop);
        if (y == null) return null;
        var target = new Vec3(from.x+dx, y, from.z+dz);
        var raised = from.add(0, Math.max(0, y-from.y)+.003, 0);
        if (y > from.y && !clear(player, from, raised)) return null;
        return clear(player, raised, new Vec3(target.x, raised.y, target.z)) ? target : null;
    }

    private static Vec3 toward(Player player, Vec3 start, Vec3 target, double limit, boolean hopping,double drop) {
        var delta = target.subtract(start).multiply(1, 0, 1);
        double length = delta.horizontalDistance();
        if (length < .025) return null;
        var move = delta.scale(Math.min(1, limit / length));
        return neighbor(player, start, move.x, move.z, hopping,drop);
    }

    public Step step(Player player, Vec3 desired, Deque<Vec3> trail, double maximum, boolean followLeaderLanding) {
        var start = player.position();
        if (airborneTarget != null && !supported(player) && !player.isCrouching()) return new Step(airborneTarget, false);
        airborneTarget = null;
        boolean hopping = !player.isCrouching();
        double limit = Math.min(.50, Math.max(.25, maximum));
        double drop = hopping ? 1.01 : .60;
        Vec3 ground=trail.peekLast();
        // A lower landing is usable after the leader stands on it. Keep crouched ledge protection.
        boolean lowerLanding=followLeaderLanding&&hopping&&ground!=null&&Math.abs(ground.y-desired.y)<.2
            &&start.y-ground.y>.20&&start.y-ground.y<=4;
        if(lowerLanding)drop=Math.max(drop,start.y-ground.y+.01);
        var direct = toward(player, start, desired, limit, hopping,drop);
        boolean belowSide = desired.y > start.y + player.maxUpStep() + .10;
        // Offset cliff edges can leave the side slot directly beside the leader but one floor up.
        boolean needsLandingRoute=lowerLanding&&(direct==null||direct.y>start.y-.12);
        if (!belowSide && !needsLandingRoute && desired.subtract(start).horizontalDistance() < .025) {
            path = List.of();cooldown = 0;
            return new Step(start,false);
        }
        if (direct != null && !needsLandingRoute && (!belowSide || direct.y > start.y + .05)) {
            path = List.of();cooldown = 0;
            return result(player, start, direct);
        }
        // Once beside a blocked side slot on the same landing, stop at the trail.
        // Otherwise alternating between recent breadcrumbs produces a visible back-and-forth step.
        if(!belowSide&&!needsLandingRoute&&ground!=null&&Math.abs(start.y-ground.y)<.12
            &&start.subtract(ground).horizontalDistance()<=Math.max(.55,player.getBbWidth()*.9)){
            path=List.of();
            cooldown=0;
            return new Step(start,false);
        }

        // A narrow or stepped path can put the side-by-side slot in a wall or over a drop.
        // Look for progress along the leader's grounded route before settling for the side slot.
        var points = new ArrayList<>(trail);
        Collections.reverse(points);
        Vec3 routeGoal = needsLandingRoute ? ground : desired;
        for (var point : points) {
            double gap = point.subtract(start).horizontalDistance();
            if (gap < .12 || gap > 3.5 || point.y-start.y > 2.1 || start.y-point.y > drop) continue;
            if (belowSide && point.y < start.y + .05) continue;
            if (needsLandingRoute && point.y > start.y - .12) continue;
            if (routeGoal == desired) routeGoal = point;
            var via = toward(player, start, point, limit, hopping,drop);
            if (via != null && (via.y >= start.y - .05 || lowerLanding && via.y >= point.y - .05)) {
                path = List.of();cooldown = 0;
                return result(player, start, via);
            }
        }
        if (direct != null && routeGoal == desired && !belowSide) return result(player, start, direct);
        if (!needsLandingRoute && routeGoal.subtract(start).horizontalDistance() < .025) return new Step(start,false);

        if (cooldown-- <= 0 || goal.distanceToSqr(routeGoal) > .65*.65) {
            goal = routeGoal;
            cooldown = 5;
            path = search(player, start, goal, hopping,drop);
        }
        while (!path.isEmpty() && path.getFirst().distanceToSqr(start) < .14*.14) path = path.subList(1, path.size());
        if (!path.isEmpty()) {
            var next = toward(player, start, path.getFirst(), limit, hopping,drop);
            if (next != null) return result(player, start, next);
            cooldown = 0;
        }
        return new Step(start, false);
    }

    private Step result(Player player, Vec3 start, Vec3 target) {
        boolean hop = target.y > start.y + player.maxUpStep() + .01;
        if ((hop||target.y<start.y-.20) && supported(player) && !player.isCrouching()) airborneTarget = target;
        return new Step(target, hop);
    }

    private static List<Vec3> search(Player player, Vec3 start, Vec3 goal, boolean hopping,double drop) {
        var queue = new PriorityQueue<Node>(Comparator.comparingDouble(Node::score));
        var seen = new HashSet<Cell>();
        var first = new Node(start, null, 0, distance(start,goal));
        queue.add(first);
        Node best = first;
        double bestDistance = first.score;
        while (!queue.isEmpty() && seen.size() < 180) {
            var current = queue.poll();
            var position = current.position;
            if (!seen.add(new Cell(Math.round(position.x*2), Math.round(position.y*16), Math.round(position.z*2)))) continue;
            double remaining = distance(position,goal);
            if (remaining < bestDistance) { best = current; bestDistance = remaining; }
            if (remaining < .32) break;
            for (double[] d : DIRECTIONS) {
                var next = neighbor(player, position, d[0], d[1], hopping,drop);
                if (next == null || next.subtract(start).horizontalDistance() > 3.5 || next.y-start.y > 2.1 || start.y-next.y > Math.max(2.1,drop)) continue;
                double length = current.cost + .5 + Math.max(0,next.y-position.y)*.4;
                queue.add(new Node(next,current,length,length+distance(next,goal)*1.4));
            }
        }
        if (bestDistance > first.score - .05) return List.of();
        var route = new ArrayList<Vec3>();
        for (var node = best; node.parent != null; node = node.parent) route.add(node.position);
        Collections.reverse(route);
        return route;
    }

    private static double distance(Vec3 from, Vec3 to) {
        var delta = to.subtract(from);
        return delta.horizontalDistance() + Math.abs(delta.y)*.55;
    }
}
