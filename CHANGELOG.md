# Changelog

All notable changes to Arrakis: A New Frontier are recorded here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

Each version's section is also published as the description of its GitHub release.

## [Unreleased]

### Added
- **Spice blows.** Every 8 to 10 minutes the sand somewhere near a player rumbles for 5 minutes, and then explodes. Small ones happen on any open sand, medium ones are rare, and large ones only happen in the Deep Desert, where a shockwave races out over the dunes. Look for the plume in the sky and the dust jumping off the sand. Stand on it when it goes and you die, with everything you carried flung across the dunes.
- **Spice.** A blow leaves a layer of spice sand to dig up. You have a minute or two before worms take an interest. After that your steps on it are twice as loud, and every block you dig adds more noise. Storms bury it, and whatever is left is gone after 2 days. You can't use spice for anything yet.
- **Drum sand.** Brick red patches of packed sand now lie out on the dunes. They drum under you as you cross, faster the faster you go, and every step makes twice as much noise. The edges of your screen redden as the danger grows. Sneak across or walk around. You can dig it up and lay it somewhere else. It only appears in land you have not been to yet.
- **Stilltent.** A tent for one, made from 4 leather, 3 desert fibre and 2 sticks. Sit inside out of the sun and the storms, and it saves most of the water you lose for you to drink. At night you can sleep in it, though you will never respawn there. Worms don't care that you are in a tent.
- **Worms that pass by.** About once a day a worm races past you out on the sand. It leaves you alone, unless you make too much noise near it. Then it may turn on you, or dive and come back for you later.
- The `arrakisSpiceBlows` game rule turns blows off, and the server config sets how often and how far away they come.

### Changed
- **Worms give you a head start.** Before it chases you for a charge, a worm now bursts high out of the sand, calls, and arcs back in with its body sliding through after its head. It moves with real weight, so bigger worms take longer. Use those seconds to run. The ones that come from below still give no warning.
- **You can never be sure that a worm hasn't heard you.** One still always comes at 100 noise, but now there is also a 10% chance at 50 and a 50% chance at 75.
- **Worms sound like themselves.** A travelling worm now rumbles deep under the sand, with a dry sizzle of grains rushing past it. Listen for its call, two heavy knocks. Older worms sound deeper, and you can hear all of them from much further away.
- The noise line is a brighter gold, and a brighter red once a worm has heard you.

### Fixed
- The character screen now says that a Mentat's mental map knows about wrecks.

## [0.1.0-beta] - 2026-12-31

**Survive the Sand.** The first chapter of Arrakis can now be played from start to finish. It is the same game as 0.0.9-alpha, now considered ready for more players. It is still a beta, so expect rough edges, and back up any world you care about.

If you are new here, this is what's waiting for you:

- **A world of rock and sand.** Choose Arrakis as the world type. There is no Overworld, Nether or End, only islands of rock with open dunes between them, and a Deep Desert far from the start.
- **Sandworms** in three sizes, which hunt by sound and can't be killed. A line on your screen shows the noise you make. Rock keeps you safe, and a thumper draws them away.
- **Thirst and heat.** Gather dew overnight, carry it in a jug, and wear a patchwork suit or a full stillsuit to win water back.
- **Sandstorms** that roll in over the horizon and send you running for shelter.
- **Crashed ships** in three sizes, with salvage for tools, a stillsuit and a thumper.
- **Hunting, gathering and farming.** Desert mice, scrub bushes, and sand tubers you can grow yourself.
- **Your own character.** Your homeworld and background change how you start and survive.

## [0.0.9-alpha] - 2026-12-31

Watch the horizon. Sandstorms now sweep across Arrakis, and rock is no longer only for hiding from worms. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Sandstorms.** Every 3 days there is a 50/50 chance that a wall of dust rolls in over the horizon. You have a minute and a half to find shelter, and it takes 2½ minutes to pass. In the open you see about 6 blocks, water runs out 3 times as fast and the sand cuts you, unless you wear a full stillsuit. Anything solid between you and the wind keeps you safe. Worms can't hear a thing while it blows. The `arrakisSandstorms` game rule turns storms off, and the server config sets how often they come.
- A focusing Mentat now recalls the nearest small, medium and large wreck, as far as 1,600 blocks away.

## [0.0.8-alpha] - 2026-12-31

Settle in. You can grow your own food in the sand now, and there is finally a bed to sleep in. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Thatch bed**, made from 6 desert fibre in the shape of a door. Sleep through the night, and come back there when you die.
- **Growing sand tubers.** Sneak and pour a drink from your jug on dune sand to make damp sand, then plant a tuber in it. It ripens in two nights and gives 3 or 4. The sun dries the sand out, so plant in the shade or lay 1 desert fibre over it. Dried out plants don't die, they wait for more water.
- **Growing scrub bushes.** A stick pushed into damp sand turns into a bush.
- Dew collectors keep the sand on all four sides of them damp every night.

### Changed
- The noise line is shorter: as long as your hearts, in the middle of the screen.

### Fixed
- Phantoms, pillager patrols and wandering traders no longer turn up on Arrakis.

## [0.0.7-alpha] - 2026-12-31

Something is lying out there in the sand. Crashed ships give you a reason to cross it, a safe place once you arrive, and the metal for tools, a real stillsuit and a thumper. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Crashed ships.** Three kinds lie half buried in the sand: ornithopters that went in nose first, wide flat cargo flyers, and huge dark hulls that broke in two. Those last ones only turn up in the Deep Desert, far from any rock, and have two floors of rooms inside to explore. They keep their distance from each other: nothing lies within 4 chunks of a small one, 8 of a medium one or 12 of a large one. Only new land has them.
- **Safe ground around every wreck.** Within 7 blocks of the hull nothing you do can be heard, and worms never come. It lasts even after you strip the ship. Thumpers call nothing from there.
- **Salvage.** Loose plating gives hull scrap, which melts down into salvaged metal, and ship lockers hold sealing resin.
- **Our own tools.** A pick, a spade and a knife, in stone and in salvaged metal.
- **Recipes for the thumper and the full stillsuit.** Each stillsuit piece is built from its patchwork piece.
- **Sand tubers**, a root that grows beside rocks. Raw ones hold a little water, and roast ones are a proper meal.
- **Light:** scrub torches, made from a bush, and glowglobes, which float wherever you put them.

### Changed
- Stones and rock no longer make Minecraft's stone tools. They make ours instead.

## [0.0.6-alpha] - 2026-12-30

See your own noise, and see what it brings. Worms now show you their open mouths from far off and smash straight through thin dunes. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Noise line.** Everyone can now see the noise they make on the sand: a dark orange line above your bars that jumps with every step, further the more has built up. When a worm hears you it turns red and goes wild until the worm loses you. It hides when there is nothing to show.
- The mod has a logo, with our own grandfather worm on it.

### Changed
- **Charging worms** no longer swell at the mouth. It stays as wide as the body, and the worm rises further out of the sand as it closes in, until only the bottom quarter of its mouth is under. The mouth also catches things slightly higher up, to match.
- **Worms barrel through thin dunes** instead of being thrown up over them. They smash a gap and send blocks of sand flying, though the grandfather simply wipes the sand away. After a little over a minute the gap fills back in. The bigger the worm, the wider the dune it goes through, and standing on top won't save you from a charge.
- **Worms go under planks** and anything else built in the air above the sand, which used to stop them. A charge smashes whatever hangs low enough to hit. Two layers of rock overhead still keep them out.
- **Worms open their mouths much earlier**, so you can see what is coming for you. They charge from as close as before.

## [0.0.5-alpha] - 2026-12-30

Decide who you are. The first time you join, you build a character whose homeworld and background change how you survive the desert. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Character builder.** The first time you join an Arrakis world, you choose who you are: a homeworld, a background, an allegiance and a look. Homeworld and background give you perks and starting items, and stay with you even when you die. Allegiance is remembered but does nothing yet. In worlds you already have, you are asked the next time you join.
- **Five backgrounds:** Swordmaster, Mentat, Bene Gesserit, Trooper and Planetologist, each with their own perks.
- **Mental map.** Mentats can stand still and hold `V` to see which way rocks, home, their dew collector and the Deep Desert lie, and roughly how far.
- **Crysknives.** Two quick daggers, one Fremen and one offworld. Swordmasters start with the one that fits where they come from.
- **Spice eyes.** Glowing blue eyes on your own skin. Change your look at any time with `/arrakis look`.
- `/arrakis character reset` lets operators give a player a fresh start with a new character and its starting items. Nothing they already have is taken away.

## [0.0.4-alpha] - 2026-12-30

You can now live off the desert. Hunt mice, gather scrub and stones, and craft your first water jug, dew collector and patchwork suit. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **You can now survive without creative mode.** Everything you need for water can be found and crafted. Bushes and stones only appear in new land, so start a new world or explore further out.
- **Desert mice.** Small, big-eared and quick. They come out at night and in the shade and bound away when you get close, unless you sneak up on them. They drop leather and sometimes raw mouse, which is much better cooked: one and a half drumsticks instead of half.
- **Scrub bushes.** They grow on sand beside rocks and give desert fibre and sticks.
- **Loose stones.** Pick them up by hand around the rocks to make your first stone tools.
- **First recipes.** Craft the water jug, a crafting table without any wood, the dew collector and the whole patchwork suit from leather, fibre and sticks.
- **Stillsuits.** Two suits that catch part of the water your body loses, so a full bar lasts much longer. The patchwork suit catches up to 40% and the stillsuit up to 75%. You need the helmet and the chest before anything is caught. Leggings and boots add more, and it jumps once all four pieces match and the suit is sealed. Caught water collects in a pocket on the chest, shown beside your water bar. Press `G` to sip it before the pocket is full. They also protect you a little, like leather and chainmail. The patchwork suit can be crafted. The stillsuit is creative only for now.

### Changed
- **The water jug replaces the dew flask.** It is made of leather and still holds 4 drinks. Flasks you already have turn into jugs.
- **Heat follows the sun.** You heat up whenever the sun can see you, all day long and even if you stand still, by about 1% a second when it is high. Step into any shadow to cool down: a roof, a cliff, a wall or an arch. Shadows move with the sun.

## [0.0.3-alpha] - 2026-12-30

The desert itself is now against you. You get thirsty, the midday sun wears you down, and past the rock islands lies the Deep Desert, home of the grandfather. This is a test build, so expect rough edges.

**Create a new world for this version.** Worlds from earlier versions don't have the Deep Desert, and new land in them won't line up with the old.

### Added
- **Thirst.** Ten water drops sit above the hunger bar. Sprinting and heat use them up faster, and shade and night slower. When they run out you start dying at once, and wounds stop healing until you drink. It is on in new worlds and only affects Arrakis. There is no way to get water in survival yet, so turn it off with `/gamerule arrakisThirst false` if you want to survive for long. Worlds made with 0.0.2-alpha or earlier start with it on too.
- **Heat.** Midday sun slowly heats you up, faster on sand than on rock. An orange-red glow closes in from the edges of the screen, and your water runs out faster and faster. Shade, night and drinking cool you down. It is switched on and off together with thirst.
- **Dew collector.** Fills little by little through the night, up to 4 drinks, if it stands on rock under open sky. Put it up halfway through the night and you get half. Creative only for now.
- **Dew flask.** Fill it at a dew collector. It holds 4 drinks and shows how much is left. Creative only for now.
- **Deep Desert.** A new biome that rings the world: from about 2,000 blocks out in every direction, it is all there is. Mostly flat sand with patches of dunes, and only scattered rocks to run to. They come in eight designs, no two the same: needles, tables, mushrooms, stacked boulders, arches, walls with holes worn through, crowns of towers, and pairs joined by a natural bridge. You need to create a new world to get it.
- **Thumper.** Plant this capsule on sand, right-click to wind it up to 4 turns, and get away. It pounds the ground for 15 seconds a turn and worms go for it instead of you, unless you sprint, which is louder. The worm swallows it and leaves. If it winds down first, pick it up and use it again. With no worm about, it calls one after about 22 seconds, and the further it stands from rock, the bigger that worm is likely to be. Creative only for now.
- `/arrakis water <0-20>` and `/arrakis heat <0-100>` let operators set their water and heat.

### Changed
- The grandfather now comes only in the Deep Desert biome, instead of anywhere 2,000 blocks from the world spawn.

## [0.0.2-alpha] - 2026-12-29

Worms can now eat you. This is a test build, so expect rough edges, and back up any world you care about.

### Added
- **Worms can now eat you.** Close to you, a worm rears up out of the sand, opens its huge round mouth and charges. It aims once, so dodge to the side or reach rock. You can't outrun it in a straight line.
- **Now and then one comes from below instead.** A juvenile goes under about 20 blocks away and an adult about 35, then tunnels to you. The sand trembles, sinks into a wide bowl that drags you in, and slowly drains off the mouth waiting below. You have about 4 seconds to get out from under a juvenile and 5 for an adult. The grandfather always charges.
- Being swallowed destroys everything you carry: items, armour and experience. The `keepInventory` rule is respected, and creative and spectator players are safe.
- Mobs and dropped items are swallowed too. Anything built on the sand in a feeding worm's way breaks, unless the `mobGriefing` rule is off.
- The sand always fills back in afterwards, even if the game closes halfway through.

### Changed
- Moving worms now throw up rolling clouds of dust, much thicker around the mouth when they charge. The smooth wave of sand they used to push along is gone, so the dunes always stay blocky.
- `/arrakis worm adult ahead` or `below` picks how the worm will attack. The server config sets how often they come from below.

## [0.0.1] - 2026-12-29

The first complete build of the desert and the worms that hunt you across it. Explore an all-desert world of rock islands and dunes, where noise on the sand calls a worm: a juvenile, an adult or, far from home, the grandfather. Reach rock or go quiet to escape. Worms can't hurt you yet.

To play, create a new world and set **World Type** to **Arrakis** on the World tab. You need NeoForge 21.1.200 or later for Minecraft 1.21.1.

### Changed since 0.0.1-alpha.1
- Worms now slide out of the sand nose first, with the body following from the same spot, instead of rising all at once.
- Worms move smoothly instead of in small steps.
- Worms now burrow when they leave. The head goes under first and the whole body follows it down, still moving, until the tail slips out of sight.

## [0.0.1-alpha.1] - 2026-12-29

### Fixed
- The mod asked for a NeoForge version newer than some launchers offer. It now runs on NeoForge 21.1.200 and later.

## [0.0.1-alpha] - 2026-12-29

The first test build: the desert, and the first worms to hunt you across it. Worms can't hurt you yet.

### Added
- **Arrakis world type.** Choose it when creating a world. Rock islands rise in cliffs out of open dunes, with no water, Nether or End. You start on rock.
- Dunes shaped by the wind, with a long slope on one side and a steep slip face on the other.
- Dusty, cloudless skies.
- Dune Sand, Desert Rock and Dark Desert Rock, with their own creative tab. Both rocks work as cobblestone in recipes.
- Worm hearing. Moving on sand makes noise: sprinting is loudest, sneaking is close to silent, and rock at least two blocks thick hides you. Floors built on sand do not.
- Worms travelling under the sand. Make too much noise and one comes for the last place it heard you, faster than you can sprint. Its long ridged back breaks the surface behind a V-shaped wave of sand and a trail of dust, and you can hear it rumble. It can't enter rock, and it can't do any harm yet.
- Three ages of worm: juveniles (7 blocks wide), adults (14) and the grandfather (50). Older worms are rarer, and adults become more common the further you go from the world spawn. The grandfather only comes in the deep desert, 2,000 blocks out or more, and is a rare sight even there.
- `/arrakis worm juvenile`, `adult` or `grandfather` lets operators call a worm.
- `/arrakis noise` shows operators how much noise they are making. The values can be changed in the server config.
