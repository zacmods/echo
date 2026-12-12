# Echo: Ghost Duels

A 1v1 arena minigame for Minecraft. Every round you play comes back as a ghost that replays your exact moves, so by round 5 each side has four ghosts plus one live player. Ghost sword swings and arrows are real attacks, and ghosts can capture the Core.

Echo is a server-side Fabric mod built on [Plasmid](https://github.com/NucleoidMC/plasmid). Players join with a vanilla client.

## Requirements (server)

- Minecraft 26.3, Fabric Loader 0.19.0 or newer, Java 25
- Fabric API
- Polymer

Plasmid 0.7.3 comes inside the Echo jar, so it doesn't need a separate download. A newer Plasmid in the `mods` folder takes its place.

## Playing

1. Put Echo, Fabric API and Polymer in the server's `mods` folder. Players join with a vanilla client.
2. Start a match in any of these ways:
   - **Echo Arcade block:** craft it (iron ingots on top; echo shard, compass, echo shard in the middle; smooth stone, iron sword, smooth stone on the bottom), place it anywhere and right-click it to open the Echo menu. Pick your sword on the bottom row (no time limit, and it's remembered for later matches), then click an arena on the top row. An arena where someone is waiting glows and names them; clicking it puts you in their match. Otherwise a new match opens. No commands or permissions needed. Players see it as a lodestone with an "ECHO" label above it.
   - **Plasmid portal:** Echo ships a portal for each arena, plus `echo:menu` to choose one. An admin runs `/game portal connect echo:menu <pos>` once, aimed at a sign (or at an entity with `<entity>`), and from then on right-clicking it works like the Arcade.
   - **Command:** `/game open echo:echo` (or `echo:skybridge`), then a second player joins with `/game join`.
3. The match starts when two players are in.

## Rules

- Best of 7: first to 4 round wins.
- A round ends when a player dies, a side holds the Core alone for 5 seconds in a row (ghosts count, but on their own they take twice as long: 10 seconds), or 3 minutes pass. Stepping off the Core resets your side's capture; while both sides are on it, capture pauses. On a timeout, the side with more capture progress at that moment wins the round.
- Each match gives the two sides random, clearly different colors. Your spawn pad, armor, nametag, name in titles and on the sidebar, and your ghosts' armor and nametags all use your color for the whole match.
- Pickups: two of each, at mirrored spots away from the Core, so both sides get the same. All of them appear at the start of every round. Everything except echo shards comes back 15 seconds after it's taken; the two echo shards are gone for the rest of the round once taken. Live players and ghosts both collect pickups by walking over them, so a ghost whose route passes a pickup takes it again at the same moment every round, unless it's already gone or the ghost is killed first. For an echo shard, that's the choice: beat your old ghost to it so this round's ghost gets the bonus too, or let the old ghost claim it again.
  - **Echo shard:** this round's ghost gets 4 extra hearts in every later round (and a ✦ on its nametag). Only a live player's pickup counts.
  - **TNT:** right-click to throw. Your ghost throws it again at the same moment, but only if it picked up TNT that round. Explosions hurt but never break blocks, and your own TNT never hurts your side.
  - **Spectral arrows (6):** go in your off hand so your bow fires them first; anyone hit glows through walls. Your ghost fires spectral arrows too, as long as it picked them up that round.
  - **Harming arrows (3):** tipped with Instant Damage I, and work the same way as spectral arrows.
  - **Health:** heals 3 hearts on the spot, for players and ghosts.
- Wooden doors, trapdoors and fence gates can be opened during a round. Your ghosts open and close them at the same moments you did, and every round starts with them back the way the map was built. Nothing else can be used.
- Each finished round becomes a ghost for both players from the next round on. Ghosts have 16 health (8 hearts).
- Each round you start on a different spot of your spawn pad, so you never start inside one of your own ghosts.
- Kit each round: armor in your team's color (leather dyed to match, with the same protection as iron, plus Protection II without the glint), a sword, a bow and a stack of 64 arrows. Each round starts with extra life: Health Boost I (12 full hearts), Absorption II (4 more hearts that don't refill), Regeneration II for 5 seconds and then Regeneration I for 2 minutes. There is no natural healing.
- Handicap: in the Echo Arcade menu, or by right-clicking the sword in your lobby hotbar, pick wooden, stone, iron (default), diamond or netherite. A stronger player can take a weaker sword to even out a match. Your ghosts use the same sword.

Round length, capture time, wins needed, ghost health, arrows and Protection level can be changed per arena in its game config, under `data/echo/plasmid/game/`.

## Maps

Echo comes with nine arenas. Seven are built in code, and Outpost and Cinnabar are map templates. Each has its own game config:

| Arena | Game config | Layout |
| --- | --- | --- |
| Courtyard | `echo:echo` | Open floor with cover walls and doorways, pillars around the Core, raised side ledges |
| Skybridge | `echo:skybridge` | Islands over the void joined by bridges. A risky 1-wide bridge runs straight from each spawn to the Core; the long way round passes corner platforms and two shared side islands, each with a wall across the middle to hide behind. Falling off counts as a death. |
| Garrison | `echo:garrison` | Rooms and walls break up every long view. Each spawn is inside a room with doorways on both sides; the Core is in a walled courtyard you can only see into through its openings. Roofed corner buildings with doors, short walls and hay bales in between. |
| Foundry | `echo:foundry` | Two levels. Raised balconies run along the left and right walls with stairs at both ends, and a bridge joins them straight over the Core, so you can shoot down at the Core or drop onto it. The ground underneath stays open. The echo shards are up on the balconies. |
| Outpost | `echo:outpost` | A walled desert camp. The Core sits in a central courtyard with an opening on each side. Each half has a two-story house with doors, a ladder up to a tower, and high railings. Opening one door at each spawn fires a firework. |
| Cinnabar | `echo:cinnabar` | A compact arena of 3-wide walkways between void pits, around a raised Core. A window wall in front of each spawn (glass you can see through but not shoot through, with an arrow slit at each end), low walls at the pit edges, and a small booth with a fence gate on each side. Falling into a pit counts as a death. |
| Ziggurat | `echo:ziggurat` | The Core sits on top of a stepped pyramid: the highest, most exposed spot in the arena. Pillars and low walls around the base. |
| Sinkhole | `echo:sinkhole` | The Core sits at the bottom of a pit 3 blocks deep with four stairways down. Low walls on the rim give archers cover. |
| Hedgerow | `echo:hedgerow` | A hedge maze with no high ground. Hedges block sight and arrows, so fights happen at corners and gaps. |

The Echo Arcade menu lists every arena. Portals: `echo:echo`, `echo:skybridge`, `echo:ziggurat`, `echo:sinkhole`, `echo:hedgerow`, `echo:garrison`, `echo:foundry`, `echo:outpost` and `echo:cinnabar` open one arena each, and `echo:menu` shows a menu to choose between them. A config picks its built-in arena with `"arena"`: `courtyard`, `skybridge`, `ziggurat`, `sinkhole`, `hedgerow`, `garrison` or `foundry`.

To use your own map, build it with Nucleoid Creator Tools and mark the regions `spawn_a`, `spawn_b`, `core` and `bounds`, plus an optional `spectator` spot for viewers. A spawn region can be a single block, which uses the 3 × 3 square around it, or a larger area whose free columns become per-round start spots. Build it above y = 0, because match worlds start there (in a superflat world, raise it first). Pickup spots are regions too: `pickup_echo_shard`, `pickup_tnt`, `pickup_spectral_arrows`, `pickup_harming_arrows` and `pickup_health`, each a single block where a player can stand (Echo finds the floor within a few blocks if it's slightly off). Export the template to `data/echo/map_template/<name>.nbt`, and add `"map": "echo:<name>"` to the config.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the jar is attached to each run as the `echo-jar` artifact.

## Bug reports and ideas

Echo lives on CurseForge: send ZacMods a message there.

## License

All Rights Reserved. See [LICENSE](LICENSE): you may use Echo, including on servers and in modpacks, but not redistribute or publish modified versions without permission.

The bundled Plasmid is not covered by that license: it is made by the Nucleoid team and distributed under the [LGPL-3.0](https://github.com/NucleoidMC/plasmid/blob/main/LICENSE), and its license file travels inside its own jar.
