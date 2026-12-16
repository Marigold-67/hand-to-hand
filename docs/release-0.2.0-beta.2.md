# Hand in Hand 0.2.0-beta.2

For Minecraft Java 1.21.1 on NeoForge. Replace the mod on both the server and clients. Player Animation Library 1.1.6 is still required.

## Changes

- **Downhill ledges.** When the leader lands on a lower level, the follower can use that route even if their usual spot beside the leader is still uphill. The follower settles after reaching the landing.
- **Stairs, slabs, and uphill steps.** The tether allows extra room while the players are at different heights. Passive movement uses collision-checked routes, and first-person camera smoothing softens short height changes.
- **Damage.** Getting hurt while the tether is moving a player now releases the grip cleanly. The campfire case previously crashed the server tick.
- **Boats and minecarts.** A player can tow a passive partner on foot, in a boat, or in a minecart. Carts stay on their rails, and a boat towing a cart adjusts its pace. The grip can release when the routes diverge.
- **Elytra.** A wingless passenger gets a chance to catch up before the separation check, including when the pilot uses a rocket at takeoff.

## Verification

80 automated tests passed. Multiplayer tests used NeoForge 21.1.268 with two connected clients.

- Climbed narrow stairs, slabs, and full-block slopes in both normal and scaled movement. Reproduced a follower stranded above a staggered ledge and verified recovery after two- and three-block drops without re-linking or shuffling. The three-block case used 0.70× and 1.50× players with 230 ms of configured round-trip latency.
- Reproduced the campfire crash on beta.1. In beta.2, the same damage clears the grip and lets the server and clients continue.
- Verified towing in both directions with walking, boat, and minecart partners, including separate boats, parallel minecarts, and a boat paired with a minecart. Also checked shared-boat seating, a 0.65× boat rider towing a 1.50× swimmer, and release when a cart reaches a blocked track.
- Verified a wingless pickup from a simulated 5.7-block takeoff gap with an immediate rocket and zero configured reach grace. A separate two-minute flight stayed linked through 57 rocket boosts and 2,747 blocks of north-south travel, with a peak airborne gap of 1.33 blocks.
