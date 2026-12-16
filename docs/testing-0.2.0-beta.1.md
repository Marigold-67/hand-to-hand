# Hand in Hand 0.2.0-beta.1 testing report

## Release under test

The beta carries forward the gameplay developed through alpha.12, including wingless Elytra towing. Compared with public beta 0.1.0-beta.1, it adds swimming and supported vehicle handholds, Elytra travel, terrain-aware fallback movement, safe stepped descents, and pose-aware hand alignment. The beta has updated build metadata, public docs, and GPLv3 distribution notices. Protocol 12 replaces public protocol 10.

The production JAR was built from the release source using Temurin JDK 21.0.12.1+1 and the installed NeoForge 21.1.268 mapped libraries. The clean offline Gradle run reached dependency resolution and stopped because the Gradle cache lacked NeoForge 21.1.268. The included offline builder completed and produced the release JAR. All 80 JUnit tests passed. The report below uses separate smoke JARs whose production class bytes match the public JAR.

## Environments

| Environment | Coverage |
| --- | --- |
| Windows, Minecraft 1.21.1, NeoForge 21.1.268, Java 21, PAL 1.1.6 | Isolated integrated host and two independent graphical clients over local TCP. Test windows included a participant view from each client and a third observer. |
| Windows, Minecraft 1.21.1, NeoForge 21.1.250, Java 21, PAL 1.1.6 | The exact same gameplay classes were exercised in the legacy-loader movement and release regression. |
| Optional animation/scaling profile | Pehkui 3.8.3, NotEnoughAnimations 1.12.8, EMF 3.3.16, ETF 7.2.9, Skin Layers 3D 1.12.0, Fresh Moves, and FA+Player. The expanded profile also loaded Emotecraft 2.4.12, Emotecraft Compat 0.2.2, its embedded Player Animator 2.0.1 and Bendy Lib 5.1, NeoOrigins 2.2.46, and Sit 1.4. No duplicate embedded dependencies were installed. |
| Production reference | The server inventory records NeoForge 21.1.268, Temurin 21.0.13.1, Linux x86-64, and the previous public beta. The validation for this release took place on the isolated Windows test hosts. |

## Observed multiplayer results

### Ground multiplayer and permissions

- OP-only configuration commands enforce permission and save settings
- Real TCP clients joined; disabled and OP-only grab policies checked; normal consent accepted
- Walking and sprinting retain fixed hands and side-by-side server geometry (max fore-aft 0.0)
- Actual sideways input remains free; passive partner follows alongside
- Backpedaling retains formation and fixed hands
- Full turn keeps the same held hands and continuous formation
- The other real client takes over with the same grip and pair side ordering
- Server-authoritative following retains normal wall collision
- Both real players cross a size-appropriate step using normal collision
- Both real players steer together at unequal natural speeds; native ownership and shared pace retained (max fore-aft 0.18021909519168133)
- Opposed controls remain native inside the reach boundary without releasing or becoming force grabbing
- One participant can sneak and freely turn their camera while remaining linked
- Both clients can sneak without releasing or changing hands
- Both clients can sneak-walk together at different natural speeds
- Separate G key establishes a server-authorized grab; target input cannot reverse leadership
- Real flying client lifts a real survival target without granting flight
- Target H releases grab, gravity resumes, and authoritative movement state ends
- Disabling the server grab setting releases an existing grab and clears control
- Disable command revokes live grab and persists to disk

### Narrow ground and hills with the animation stack

- Narrow stairs/slabs under G peaks 85.0/85.0, horizontal gap 1.774295214856229
- Narrow full-block hill under G peaks 85.12698297637351/85.61179970955938, horizontal gap 1.863045969893309
- Narrow full-block hill under H with 230-ms configured delay peaks 85.12698297637351/85.61179970955938, horizontal gap 2.0171638822549625

### Vehicles, water, descents and two-pilot Elytra flight with the animation stack

- Two riders form a new grip in one boat and row with native seats
- Two adjacent minecart riders establish a grip and travel parallel rails
- Riders release automatically after remaining out of range
- Both players establish a link underwater, sprint-swim and retain native motion
- An existing link survives wading into water and returning to land
- Both land after separate two- and three-block descents and keep moving under H
- Both land after separate two- and three-block descents and keep moving under G
- Both players establish a link during Elytra flight, glide with native controls, and land holding hands

### Consent and player lifecycle

- An unauthorized acceptance is rejected and declining leaves both players free
- A command teleport releases both participants and clears movement control
- A real dimension transition clears the link and motion state
- Death and normal respawn remove the pairing and do not restore it
- A real TCP disconnect removes both ends of a pairing
- The same remote player reconnects with normal movement and no stale pairing
- The reconnected players can form and release a fresh consented pair

### Roleplay configuration and save

- Actual server OP may configure grabbing
- Other actual TCP participant remains non-OP
- Fresh server defaults to disabled grabbing
- Reproduce hidden prerequisite: movement following explicitly off
- Enable command activates its prerequisite and immediately makes actual OP eligible
- Enabled OP-only setting gives a distinct non-OP permission reason
- Actual OP grab succeeds immediately after enable command
- Enabled state remains effective after file-watch/reload interval
- Non-OP grab succeeds after explicit all-player policy command
- Both policy values are persisted in loaded server TOML

### Roleplay configuration after host restart

- Actual server OP may configure grabbing
- Other actual TCP participant remains non-OP
- Enabled/all-player/following policy survived an actual server-process restart
- Non-OP can actually grab after restart
- Disable command revokes the live grab and movement control
- Disabled feature now has its own accurate reason

### One-Elytra transport and release

- H carries a wingless passenger, survives a real rocket boost and keeps the grip through landing. Maximum flight gap 1.3316630125045776
- G carries a wingless passenger with 230-ms configured delay. The passenger's H key releases in midair and gravity takes over

### Two-minute wingless Elytra transport

- Wingless towing stays active for 2400 flight ticks (120 seconds wall time), 57 rocket boosts, 273 chunks, over 2746 blocks north-south displacement, and a maximum pair gap of 1.457146167755127 blocks

### Active emote and third-party seating

- A real Emotecraft client plays an emote while linked, and the server synchronizes it
- Stopping the emote keeps the existing handhold and clears synced emote playback
- Mounting the Sit mod's seat releases hands and clears movement control
- Dismounting from Sit permits a fresh request and normal release

### NeoForge 21.1.250 movement regression

- Unlinked one-tick jump reference: height=1.252203340253729, landed=true
- Normal holding remains linked during passive free-look
- Passive camera turns yaw/pitch while the other player walks
- Passive participant is actually being led during free-look
- Normal holding survives a one-tick jump tap
- Normal holding preserves a full tapped jump: height=1.252203340253729, reference=1.252203340253729
- Jumping without W keeps moving with the leader: 3.635377993677988 vs 3.6353779936774693
- Normal holding preserves a held jump: height=1.252203340253729, reference=1.252203340253729
- Jumping did not cancel the normal link
- Participant can steer sideways while being led: peak excursion=0.39714006940600216, later return delta=0.07311699486924556
- Steering keeps the normal link and selected hands
- Grab participant is actually being dragged during free-look
- Grab target retains yaw/pitch camera control
- Grab does not switch leader when target tries to move
- Target H release clears movement control
- After releasing grab, a tapped jump is fully native again: height=1.252203340253729

## Visual samples

Wrist gap is the distance between the two rendered arm endpoints in blocks. These are selected windows, so the numbers describe the stated test conditions. Fast flight, different arm lengths, and the delay between perspectives can make the gap visible.

| Window | Frames | Median | Largest |
| --- | ---: | ---: | ---: |
| Standing before stairs, observer | 12 | 0.0008 | 0.0008 |
| Shared boat underway, observer | 57 | 0.0017 | 0.0825 |
| Adjacent minecarts, observer | 58 | 0.0019 | 0.0019 |
| Underwater swim, observer | 52 | 0.0188 | 0.0192 |
| Two-Elytra glide, host | 29 | 0.0023 | 0.1108 |
| Two-Elytra glide, alpha | 31 | 0.0025 | 0.2587 |
| Two-Elytra glide, bravo | 30 | 0.0037 | 0.3013 |

## Coverage boundaries

- Lifecycle actions were verified on the base profile. The optional profile was used for specific movement and pose checks. NeoOrigins 2.2.47 and Origins: Fantasy were outside the isolated profile.
- Pehkui gameplay checks used 0.75×/1.15× and 0.90×/1.15× pairs. Earlier alpha stress tests also covered a 0.65× boat rider paired with a 1.50× swimmer and a blocked ceiling that reopened. The beta tests exercised the default test skins, not every custom or slim player skin.
- The shared boat fixture initially lost its synthetic rowing input. Its rerun supplied the vanilla forward input directly and verified that both linked players retained their seats while the boat moved. The reconnect fixture waited out the ordinary request cooldown in its successful rerun.
- The scope includes moving together in a shared boat, nearby minecarts, entering and leaving water, and holding while gliding. Separate boats and arbitrary modded mounts were not part of this release test matrix.
- LARP Rest was unavailable locally. Quick Skin, GeckoLib animation interactions, exact production pack parity, a Linux dedicated server run, and production deployment remain unverified. Separate simultaneous pairs were verified at the ledger level, with two graphical participants and a third observer used for the multiplayer samples.
- For wingless flight, takeoff, rockets, normal landing, and intentional midair release passed. The short drop-on-release fixture turned off fall damage so it could observe the complete fall.

## Release SHA-256

`3b3dc528fddbc4d850f1fe66f32e86f3d3e358d8ea52564b854b9169026538f6`
