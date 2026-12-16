# Hand in Hand

Hand in Hand lets two Minecraft players hold hands and move together. Send a request in chat, accept it with a click, and other players can see the shared hand pose. It is built for multiplayer roleplay and ordinary co-op play.

## Install

| Component | Requirement |
| --- | --- |
| Minecraft Java Edition | 1.21.1 |
| Mod loader | NeoForge 21.1.250 through compatible 21.1.x builds |
| Java | 21 |
| Required dependency | Player Animation Library 1.1.6 for Minecraft 1.21.1, NeoForge |

Install the same Hand in Hand release and PAL on the server and each client. Remove the older Hand in Hand JAR and restart. Version 0.2.0-beta.2 uses protocol 12. Public beta 0.1.0-beta.1 used protocol 10, so update the server and clients together.

[Player Animation Library for NeoForge 1.21.1](https://www.curseforge.com/minecraft/mc-mods/player-animation-library/files/8674792)

## Controls

| Action | Default |
| --- | --- |
| Ask someone to hold hands | Look at them and press **H** |
| Accept or decline | Use the buttons in the chat request |
| Let go | Press **H**, or run `/handholding release` |
| Start an authorized roleplay grab | Look at the target and press **G** |
| Change keybinds | Minecraft Options → Controls → Hand in Hand |

Either player can release. Ordinary requests require the recipient's acceptance. Use `/handholding ask <player>` to request by name, `/handholding cancel` to cancel an outgoing request, `/handholding status` to see your link, and `/handholding toggle` to opt out of ordinary requests.

## Movement and flight

- **On foot.** Either player can lead. You can steer, look around, sprint, sneak, and jump. A passive partner follows beside you and can use your route through narrow terrain. Stairs, slabs, uphill steps, and two- or three-block drops were exercised in the test course.
- **Swimming and vehicles.** A player can tow a passive partner on foot, in a boat, or in a minecart. Boats keep their collision and minecarts follow their tracks. Both seats in a shared boat keep their usual controls. Sustained separation releases the grip when the routes diverge. Look at a nearby player or use the request command to start a hold.
- **Elytra.** Two equipped pilots steer independently. A pilot can also tow a wingless partner after ordinary consent or with an authorized G grab. Link before takeoff. The pilot can steer, use fireworks, and land with the passenger. The passenger retains camera control. Midair release restores regular falling. Towing uses the server's movement and flight settings.

## Optional roleplay grabbing

Grabbing is disabled by default. When enabled, an authorized user can guide a player without the ordinary chat acceptance step. The target can press H at any point to release. Ordinary consent-based requests remain available as a separate interaction.

An operator can inspect or change the server policy with these commands.

```mcfunction
/handholding config
/handholding config enabled true
/handholding config movementTether true
/handholding config grab true
/handholding config grabOpOnly true
```

Enabling grabs also enables movement following. The default OP rule requires permission level 2 for the initiator. To allow every player to initiate a grab, use `/handholding config grabOpOnly false`. Use `/handholding config grab false` to disable grabbing. NeoForge stores the settings in `handinhand-server.toml`.

## Compatibility and limitations

PAL is the required external dependency. Pehkui and animation or model mods are optional. The shared hand pose is visible in third person to the pair and nearby players. Fast movement, extreme scale differences, and network delay can briefly leave a visible gap. Some resource packs and animation layers can alter how the pose looks. The first-person hand model uses the normal game rendering. Unsupported seats, incompatible poses, and sustained movement apart can end the grip.

See [the beta.2 release and verification notes](docs/release-0.2.0-beta.2.md) and [the beta.1 testing report](docs/testing-0.2.0-beta.1.md) for the scope of runtime verification.

## Build and license

Use JDK 21. Run `gradlew.bat build` on Windows or `sh ./gradlew build` on Linux and macOS. Run the same wrapper with `test` for the unit suite. The production JAR is written to `build/libs`. Use `-PlocalPal=/path/to/PAL.jar` to use a local NeoForge PAL dependency. An offline build against installed libraries is available in [tools](tools/build_with_installed_libraries.py). The arm animation is procedural and [the editable reference model](animation_source/) is included.

Copyright © 2026 Marigold (marigold-67). Hand in Hand is licensed under [GNU GPLv3 only](LICENSE). See [third-party notices](THIRD-PARTY-NOTICES.md) for PAL, the Gradle wrapper, and reference credits.

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/hand-in-hand) · [Issues and source](https://github.com/Marigold-67/hand-to-hand)
