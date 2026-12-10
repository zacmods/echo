# Echo

A 1v1 arena minigame for Minecraft. Every round you play comes back as a ghost that replays your exact moves, so by round 5 each side has four ghosts plus one live player. Ghost sword swings and arrows are real attacks, and ghosts can capture the Core.

Echo is a server-side Fabric mod built on [Plasmid](https://github.com/NucleoidMC/plasmid). Players join with a vanilla client.

## Requirements (server)

- Minecraft 26.3, Fabric Loader 0.19+
- Fabric API
- Plasmid 0.7.x for 26.3

## Playing

1. Put Echo, Fabric API, Plasmid and Polymer in the server's `mods` folder (Plasmid already requires Polymer). Players join with a vanilla client.
2. Start a match in any of these ways:
   - **Echo Arcade block:** craft it (iron ingots on top; glass pane, compass, glass pane in the middle; planks, iron sword, planks on the bottom), place it anywhere and right-click it. It joins a match that is waiting for a second player, or opens a new one. No commands or permissions needed. Players see it as a lodestone with an "ECHO" label above it.
   - **Plasmid portal:** Echo ships the portal `echo:echo`. An admin runs `/game portal connect echo:echo <pos>` once, aimed at a sign (or at an entity with `<entity>`), and from then on right-clicking it works like the Arcade.
   - **Command:** `/game open echo:echo`, then a second player joins with `/game join`.
3. The match starts when two players are in.

## Rules

- Best of 7: first to 4 round wins.
- A round ends when a player dies, a side holds the Core alone for 5 seconds in a row (ghosts count), or 2 minutes pass. Stepping off the Core resets your side's capture; while both sides are on it, capture pauses. On a timeout, the side with more capture progress at that moment wins the round.
- Each finished round becomes a ghost for both players from the next round on. Ghosts have 10 health (5 hearts).
- Each round you start on a different spot of your spawn pad, so you never start inside one of your own ghosts.
- Kit each round: iron armor with Protection II (no glint, so you look like your ghosts), a sword, a bow and a stack of 64 arrows. No healing.
- Handicap: in the lobby, right-click the sword in your hotbar to pick wooden, stone, iron (default), diamond or netherite. A stronger player can take a weaker sword to even out a match. Your ghosts use the same sword.

All numbers can be changed in `data/echo/plasmid/game/echo.json`.

## Maps

Without a `map` field in the config, Echo builds a 41 × 41 test arena in code. To use your own map, build it with Nucleoid Creator Tools, mark the regions `spawn_a`, `spawn_b`, `core` and `bounds` (plus an optional `spectator` spot for viewers). A spawn region can be a single block, which uses the 3 × 3 square around it, or a larger area whose free columns become per-round start spots, export the template to `data/echo/map_template/<name>.nbt`, and add `"map": "echo:<name>"` to the config.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the jar is attached to each run as the `echo-jar` artifact.
