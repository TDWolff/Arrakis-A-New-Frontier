![Arrakis: A New Frontier](docs/logo/banner.jpg)

# Arrakis: A New Frontier

**The whole world is desert. Water is life, spice is power, and something under the sand can hear you walking.**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62b47a) ![NeoForge 21.1](https://img.shields.io/badge/NeoForge-21.1-d7742f) ![Status: beta](https://img.shields.io/badge/status-beta-d9a566) ![Code: MIT](https://img.shields.io/badge/code-MIT-blue)

Arrakis: A New Frontier turns Minecraft into a survival game on the desert planet of Frank Herbert's *Dune*. There is no Overworld to go home to, no Nether and no End. There is rock, there is sand, and there is the distance between them.

> **This is a beta.** The first chapter, "Survive the Sand", can be played from start to finish. Expect rough edges, and back up any world you care about. The [changelog](CHANGELOG.md) lists everything in each version.

**New here? The [Arrakis Wiki](https://aanf.torinwolff.com/wiki/)** gets you through the first night, and has every recipe.

![Mesas rising out of open dunes](docs/screenshots/mesas.jpg)
*In-game, from an early development build.*

## What's in it

### Rock is safe. Sand never is.
Mesas, outcrops and plateaus rise out of open dunes. Worms cannot enter rock, so that is where you live. Anything you build on the sand can be lost.

### Shai-Hulud
You can't kill a sandworm. They come in three sizes and hunt by sound, and a line on your screen shows how much noise you make. Watch for wormsign, then run for rock, or plant a thumper and give it something louder to chase.

### Thirst, heat and storms
Daytime sand is dangerous and water always matters. Shade, night travel, dew collectors and a stillsuit are how you cope. When a wall of dust shows on the horizon, find shelter. The aim is tense but fair, and the difficulty is configurable.

### Crashed ships
Three kinds of wreck lie half buried in the sand. Their salvage makes better tools, a full stillsuit and a thumper, and worms never come near them.

### Living off the desert
Hunt desert mice, gather scrub, and pour water on the sand to grow tubers of your own.

### Decide who you are
Build a character when you first enter the world. Homeworld and background shape what you carry and how you survive, and they are permanent. Your allegiance is not, and it starts to matter once the factions arrive.

## Roadmap

| Version | Name | Focus |
| --- | --- | --- |
| **0.1** | Survive the Sand | Terrain, thirst and heat, first stillsuit, first sandworm, character builder |
| **0.2** | The Spice Must Flow | Spice blows, harvesting, refining, machines, carryalls |
| **0.3** | Desert Power | Fremen, sietches, reputation, thumpers, maker hooks, worm riding |
| **0.4** | War of Assassins | Great Houses, shields, lasguns, ornithopters, raids |
| **Later** | Beyond Arrakis | Travel to other planets |

Version 0.1 is out as a beta. The rest is planned and may change, and 1.0 is the full launch.

It is designed for solo play and small co-op groups.

## Installing

These are test builds, so back up any world you care about.

1. Install [NeoForge](https://neoforged.net/) for Minecraft 1.21.1, version 21.1.200 or later.
2. Download the jar from [Releases](https://github.com/TDWolff/Arrakis-A-New-Frontier/releases).
3. Put it in your `mods` folder.
4. Create a new world and choose **Arrakis** as the world type.

In multiplayer, the server and every player need the mod.

## Building from source

You need JDK 21.

```bash
./gradlew build
```

The jar is written to `build/libs`. To launch a development client:

```bash
./gradlew runClient
```

See [docs/DESIGN.md](docs/DESIGN.md) for the design decisions.

## Feedback

Bugs and ideas go in [Issues](https://github.com/TDWolff/Arrakis-A-New-Frontier/issues). For a crash, please attach the crash report and your mod list.

## Licence

The code is [MIT](LICENSE). Models, textures, sounds and other art are [all rights reserved](LICENSE-ASSETS.md).

This is an unofficial, free fan project. It is not affiliated with or endorsed by the Frank Herbert estate, Herbert Properties LLC, Legendary, Funcom, Mojang or Microsoft. *Dune* and related names belong to their respective owners. All assets are original.

The ideas, design decisions and play-testing are TDWolff's. The code, art and sounds were made with AI tools.
