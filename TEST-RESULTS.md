# Hand in Hand alpha.12 test results

79 Java 21 tests passed. The multiplayer tests used Minecraft 1.21.1 and NeoForge 21.1.250 with two independent TCP clients and an observing integrated server. Scaled scenarios used Pehkui and the animation-pack fixtures used EMF/ETF, Fresh Moves and FA+Player.

## Multiplayer checks

### 0.90 / 1.15 ground, boats, minecarts and water with animation packs

- Narrow stairs/slabs under G peaks 85.0/85.0, horizontal gap 1.8309134872893493
- Narrow full-block hill under G peaks 85.12698297637351/85.61179970955938, horizontal gap 1.8926169188260136
- Narrow full-block hill under H with 230-ms configured delay peaks 85.12698297637351/85.61179970955938, horizontal gap 2.048775459694226
- Two riders form a new grip in one boat and row with native seats
- Two adjacent minecart riders establish a grip and travel parallel rails
- Riders release automatically after remaining out of range
- Both players establish a link underwater, sprint-swim and retain native motion
- An existing link survives wading into water and returning to land
- Both land after separate two- and three-block descents and keep moving under H
- Both land after separate two- and three-block descents and keep moving under G

### 0.90 / 1.15 independent flight with two equipped pilots

- Both players establish a link during Elytra flight, glide with native controls, and land holding hands

### 0.90 / 1.15 wingless Elytra passenger with animation packs

- H carries a wingless passenger, survives a real rocket boost and keeps the grip through landing. Maximum flight gap 1.3316630125045776
- G carries a wingless passenger with 230-ms configured delay. The passenger's H key releases in midair and gravity takes over

### 1.00 / 1.00 wingless Elytra passenger, with the pilot accepting the H request

- H carries a wingless passenger, survives a real rocket boost and keeps the grip through landing. Maximum flight gap 1.1455681324005127
- G carries a wingless passenger with 230-ms configured delay. The passenger's H key releases in midair and gravity takes over

### Mixed movement, a unilateral rocket and extreme-size obstacles

- A .65x boat rider and a 1.50x swimmer keep a mixed-mode grip while moving within reach
- A boat outrunning its swimmer releases the grip after sustained separation
- A unilateral rocket accelerates one pilot and releases the grip after sustained separation
- A low ceiling stops the oversized follower without clipping or losing the grip
- The oversized dragged follower recovers after the lip is cleared and lands the two- and three-block drops

### Two-minute wingless Elytra transport with turns, repeated rockets and TCP delay bursts

- Wingless towing stays active for 2400 flight ticks (120 seconds wall time), 57 rocket boosts, 274 chunks, over 2746 blocks north-south displacement, and a maximum pair gap of 1.669530987739563 blocks

## Build and scope

The production JAR uses Java 21 and the installed NeoForge libraries. Its gameplay classes match every client and host used in the test runs above. It excludes dependencies and test fixtures. Offline Gradle could not resolve the required NeoForge version from its cache. The test worlds ran on an isolated integrated host.

An Elytra pilot can carry a wingless partner after normal consent or an authorized G grab. The passenger retains camera control and uses H to release. The test harness disables fall damage during release tests so it can observe the entire fall. In ordinary survival the fall after releasing can cause damage. A visual hand gap can still appear during fast flight or when the two modeled arm lengths cannot meet.

The course verifies a straight boosted flight, landing and midair release. The first dual-Elytra setup reached the request after drifting beyond the initiation range. A separate retest starts the request earlier, while both pilots are still gliding close together. Sustained outside separation releases the link. Ground tests include closing and reopening a low route while carrying an oversized follower, narrow steps, 230-ms configured delay, and separate two- and three-block descents under both controls.

## Reviewed reference

The Fabric HandHolding mod syncs which hands are linked and applies independent arm angles at render time. Hand in Hand uses its own shared wrist target and server-owned passenger movement. [Player model mixin](https://github.com/themg95/HandHolding/blob/main/src/main/java/dev/mg95/handholding/mixin/PlayerEntityModelMixin.java) and [server logic](https://github.com/themg95/HandHolding/blob/main/src/main/java/dev/mg95/handholding/HandHolding.java).

SHA-256 `f016f75918ff6cbf6819da5f28ffbb0638d6d46764ec4f993101679396c0faa9`
