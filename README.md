# Echo

A 1v1 arena minigame for Minecraft. Every round you play comes back as a ghost that replays your exact moves, so by round 5 each side has four ghosts plus one live player. Ghost sword swings and arrows are real attacks, and ghosts can capture the Core.

Echo is a server-side Fabric mod built on [Plasmid](https://github.com/NucleoidMC/plasmid). Players join with a vanilla client.

## Requirements (server)

- Minecraft 26.3, Fabric Loader 0.19+
- Fabric API
- Plasmid 0.7.x for 26.3

## Playing

1. Put Echo, Fabric API and Plasmid in the server's `mods` folder.
2. Run `/game open echo:echo`, then a second player joins with `/game join`.
3. The match starts when two players are in.

## Rules

- Best of 7: first to 4 round wins.
- A round ends when a player dies, a side holds the Core alone for 5 seconds (ghosts count), or 40 seconds pass. On a timeout, the side with more Core time wins the round.
- Each finished round becomes a ghost for both players from the next round on.
- Kit each round: iron armor, iron sword, bow, 12 arrows. No healing.

All numbers can be changed in `data/echo/plasmid/game/echo.json`.

## Maps

Without a `map` field in the config, Echo builds a 41 × 41 test arena in code. To use your own map, build it with Nucleoid Creator Tools, mark the regions `spawn_a`, `spawn_b`, `core` and `bounds` (plus an optional `spectator` spot for viewers), export the template to `data/echo/map_template/<name>.nbt`, and add `"map": "echo:<name>"` to the config.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the jar is attached to each run as the `echo-jar` artifact.
