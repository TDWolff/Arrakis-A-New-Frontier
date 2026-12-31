![Arrakis: A New Frontier](docs/logo/banner.jpg)

# Arrakis: A New Frontier

**The whole world is desert. Water is life, spice is power, and something under the sand can hear you walking.**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-62b47a) ![NeoForge 21.1](https://img.shields.io/badge/NeoForge-21.1-d7742f) ![Status: in development](https://img.shields.io/badge/status-in%20development-lightgrey) ![Code: MIT](https://img.shields.io/badge/code-MIT-blue)

Arrakis: A New Frontier turns Minecraft into a survival game on the desert planet of Frank Herbert's *Dune*. There is no Overworld to go home to, no Nether and no End. There is rock, there is sand, and there is the distance between them.

> **Early test builds only.** The 0.0.x builds are prototypes with most features missing. Everything below is the plan for 0.1.0 and may change. The [changelog](CHANGELOG.md) lists what actually exists.

![Mesas rising out of open dunes](docs/screenshots/mesas.jpg)
*In-game, development build. The Arrakis world type is the first piece in place.*

## What 0.1.0 will bring

### Rock is safe. Sand never is.
Mesas, outcrops and plateaus rise out of open dunes. Worms cannot enter rock, so that is where you live. Anything you build on the sand can be lost.

### Shai-Hulud
You can't kill a sandworm. Footsteps, machines and other vibrations draw one in. Watch for wormsign, then run for rock or give it something louder to chase.

### Thirst and heat
Daytime sand is dangerous, water always matters, and shade, night travel and a stillsuit are how you cope. The aim is tense but fair, and the difficulty is configurable.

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

The 0.0.x test builds lead up to 0.1. Beta starts at 0.5, once the features above are in, and 1.0 is the public launch.

It is designed for solo play and small co-op groups.

## Installing

Test builds are for invited testers while the project is private.

1. Install [NeoForge](https://neoforged.net/) for Minecraft 1.21.1, version 21.1.200 or later.
2. Download the jar from [Releases](https://github.com/TDWolff/Arrakis-A-New-Frontier/releases).
3. Put it in your `mods` folder.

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
