# Echo: Ghost Duels

**A 1v1 arena duel where every round you play comes back to fight again.**

Every round you play comes back the next round as a ghost, repeating your exact moves: every step, every sword swing, every arrow. By round 5 each side has four ghosts plus one live player. Ghost attacks are real, ghosts can capture the Core, and a swing you aimed at a doorway in round 2 is still waiting there in round 6.

Echo is a server-side minigame built on Plasmid. **Players join with a completely vanilla client.** Nothing to install, no resource pack.

> **Echo 1.0.0 wouldn't start for you?** Sorry about that! Version 1.0.0 needed a library called Plasmid, which isn't on CurseForge, so the CurseForge app couldn't install it for you. **Version 1.0.1 fixes this:** Plasmid now comes built into Echo. Update to 1.0.1 and make sure Fabric API and Polymer are installed, and it's ready to play.

---

## How a round works

- Both players spawn with the same kit and fight for the **Core**, a glowing pad in the middle of the arena.
- A round ends when a player dies, when one side holds the Core alone for 5 seconds in a row, or after 3 minutes.
- Best of 7: the first player to win 4 rounds takes the match.
- Every round you play becomes a ghost from the next round on, for both players.

## Ghosts

- A ghost repeats one past round exactly. It never reacts, so you can plan around it, and so can your opponent.
- Ghost sword swings and arrows hurt the other side's player and ghosts, never your own.
- Ghosts **count for the Core**, but on their own they capture at half speed (10 seconds instead of 5). A capture you made in round 2 happens again in round 3 at the same moment, unless the enemy kills that ghost first.
- Ghosts open and close the same doors and gates you did, at the same moments.
- Each ghost shows your name and the round it's from, in your team's color.

## Pickups

Pickups sit at mirrored spots away from the Core. **Ghosts collect them too**: a ghost whose route passes a pickup grabs it again every round, unless someone gets there first or kills the ghost on the way.

| Pickup | What it does |
| --- | --- |
| Echo shard | This round's ghost gets 4 extra hearts for the rest of the match. Two per round, and they don't come back once taken. |
| TNT | Right-click to throw. Your ghost throws it again, if it picked up TNT that round too. Explosions never break the map. |
| Spectral arrows (6) | Anyone hit glows through walls. |
| Harming arrows (3) | Instant Damage I. |
| Health | Heals 3 hearts on the spot. |

Everything except echo shards comes back 15 seconds after it's taken. For the shards, that's the choice: beat your old ghost to one so this round's ghost gets the bonus too, or let the old ghost claim it again.

## Nine arenas

| Arena | Style |
| --- | --- |
| **Courtyard** | Open floor, cover walls with doorways, raised side ledges |
| **Skybridge** | Islands over the void, joined by bridges. Fall off and you're out. |
| **Ziggurat** | The Core sits on top of a stepped pyramid |
| **Sinkhole** | The Core sits at the bottom of a pit |
| **Hedgerow** | A hedge maze with no high ground |
| **Garrison** | Rooms and walls that break up every long view |
| **Foundry** | Balconies and a bridge straight over the Core: a fight above and below |
| **Outpost** | A desert camp with houses, towers, and doors that set off fireworks |
| **Cinnabar** | Walkways between void pits, around a raised Core |

## Starting a match: the Echo Arcade

Craft an **Echo Arcade**, place it anywhere and right-click it. Pick your sword, pick an arena, and you're in. If someone is already waiting on an arena, its button glows and names them.

| | | |
| --- | --- | --- |
| Iron Ingot | Iron Ingot | Iron Ingot |
| Echo Shard | Compass | Echo Shard |
| Smooth Stone | Iron Sword | Smooth Stone |

No commands or permissions needed. Server owners can also link a sign or an NPC with Plasmid's portals (`/game portal connect echo:menu <pos>`), or start a match with `/game open echo:echo`.

## Even out a match

Pick your sword in the Arcade menu: wooden, stone, iron, diamond or netherite. A stronger player can take a weaker sword to give a newer player a fair fight. Your ghosts use the same sword.

## Each round you get

- Armor dyed in your team's color, with iron's protection plus Protection II
- Your chosen sword, a bow and 64 arrows
- 12 hearts, plus 4 absorption hearts, Regeneration II for 5 seconds, then Regeneration I for 2 minutes

Each match picks two random team colors, used on your spawn pad, armor, nametag and ghosts.

---

## Installation

Echo goes on the **server**. Players don't need to install anything.

1. Install Fabric Loader 0.19.0 or newer for **Minecraft 26.3** (Java 25).
2. Put these in the server's `mods` folder:
   - **Echo: Ghost Duels**
   - [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api)
   - [Polymer](https://www.curseforge.com/minecraft/mc-mods/polymer)
3. Start the server and craft an Echo Arcade.

Echo comes with [Plasmid](https://modrinth.com/mod/plasmid), the minigame library it's built on, so you don't need to download it separately. If you already have a newer Plasmid installed, that one is used instead.

It also works in single player opened to LAN: install the same mods in your own game. You need two players for a match.

## Bug reports and ideas

Found a bug, have an idea, or a map you'd like to see in Echo? Send ZacMods a message here on CurseForge.

The source code is on [GitHub](https://github.com/zacmods/echo).

All Rights Reserved. You're welcome to use Echo on your servers and in modpacks. The bundled Plasmid is by the Nucleoid team under the LGPL-3.0 license.
