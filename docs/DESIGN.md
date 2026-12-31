# Design

What has been decided, and what is still open.

## Pillars

1. **Rock is safe, sand never is.** Worms cannot enter rock. Every trip across open sand is a risk, and where you build matters.
2. **Tense but fair.** Water always matters, but the player always has an answer: shade, night travel, a stillsuit, a distraction.
3. **Faithful to the books.** Names and lore follow the novels. The films influence mood only. All art is original.
4. **The world remembers who you are.** Character choices change the start and how factions react.

## Decided

| Topic | Decision |
| --- | --- |
| World | Arrakis is the world itself, as its own world type. Other world types are untouched. |
| Layout | Rock islands (outcrops, mesas, plateaus) separated by open dunes |
| Deep desert | Its own biome, in a ring: from about 2,000 blocks from the middle of the world (the spawn is close to it) with a slightly wavy edge, there is nothing else. Mostly flat with patches of dunes. The only rock is scattered formations, at most one to each 340-block square (9 in 10 have one), with rubble at the foot that can be walked up from the sand. There are eight kinds (`RockFormation`): needle, table, mushroom, hoodoo, arch, window, bridge and crown, each shaped at random. Single rocks often have a second beside them, joined by a natural bridge you can walk across if both are tall enough. Worms treat the ground under a bridge or arch as rock and cannot pass. Rock islands thin out before the edge. Places where the grandfather comes are listed in the `arrakis:deep_desert` biome tag. |
| Vanilla content | No Nether or End on Arrakis. Dune resources and progression replace vanilla's. |
| Sandworm look | Our own creature: overlapping dark plates with pale rims and a double row of blunt fins. The mouth is the front end of the same body: one solid, round ring that never closes, in the same plates and colours, lined with staggered rows of crooked plated teeth that hook downward. No hinged jaws, no glow and no bristles. |
| Sandworm | Cannot realistically be killed. Swallows players, mobs and machines on sand. |
| Sandworm ages | Age sets the size: juveniles are 7 blocks wide, adults 14, the grandfather 50. Each is rarer than the last, and adults are more common further out. The grandfather has a 5% chance, only in the deep desert biome. Seeing two should be very unlikely. |
| Worm spawning | Random, weighted by place. Worms are never saved or tracked while nobody is near, to avoid lag. |
| Placed rock | Two layers protect you, from being heard and from worms. One layer does not. |
| Being swallowed | You lose everything on you: items, armour and experience. Nothing is recoverable. |
| Thirst | Ten water drops above the hunger bar, with our own icons. At zero you lose health straight away until you drink or die, in about 40 seconds from full health, and wounds do not heal. A full bar lasts one easy day (20 minutes). Sprinting and heat use it faster; shade and night slower. You respawn with a full bar. |
| Heat | No bar. An orange-red glow creeps in from the edges of the screen towards the middle the longer you stay hot, and water runs out exponentially faster, up to 8 times at full heat. You heat up whenever the sun can see you, even standing still: about 1% a second under a high sun on sand, so 100 seconds to full. A low sun is slower, rock takes twice as long and sprinting is half as fast again. Any real shadow counts as shade, from a roof, a cliff or a wall, and it moves with the sun. Glass gives none. Cooling down takes a minute and a half in shade or at night, and drinking helps. Heat never hurts directly. It switches on and off with thirst. |
| Build order | Gameplay mechanics first. Crafting and ways to get items come later. |
| First water | A dew collector on rock fills overnight. One collector gives 4 drinks a night, on rock under open sky. It fills gradually for as long as it stands out at night, including while players sleep or are far away, so one put up late gives less. Changing the clock with a command gives nothing. Water is carried in a leather water jug, which holds 4 drinks and replaced the clay dew flask. Players do not start with either. |
| Thirst switch | The `arrakisThirst` game rule is on by default, by the owner's choice. It only has an effect in dry dimensions. A world keeps the value it was saved with. Dry dimensions are listed in the `arrakis:dry` tag. |
| Thumper | A stationary worm decoy planted on sand: an upright black and grey capsule, held by a spike, whose top half is pulled down by suction and pounds once every second and a half. Twisting the top gives 15 seconds a turn, up to 4 turns, and it starts at once. Worms of every age go for whatever is louder: it beats walking but not sprinting (`thumperNoise`). With no worm about, about 22 seconds of pounding calls one, so a single turn does not. A worm it calls is more likely to be old the further the thumper is from rock, with the full effect from 64 blocks: adults go from 15–45% to 45–75% (near spawn to deep desert) and the grandfather from 5% to 20%. He still only comes in the deep desert, and to a thumper only with no rock within 64 blocks. This makes it riskier now and useful for worm riding later. The worm eats it, even where `mobGriefing` is off, and leaves. If it winds down first, the worm loses interest and it can be picked up. Made from 6 salvaged metal and a sealing resin. Preview: `docs/concepts/thumper.html`. A decoy that runs across the sand was sketched first and dropped. |
| Stillsuits | Two suits, each four pieces in the normal armour slots. They catch part of the water you lose, so water lasts longer, but never make new water. Nothing is caught without both helmet and chest (patchwork 20%, stillsuit 40%). Leggings add 7% or 12%, boots 5% or 8%, and all four of one suit seal it, which jumps to 40% or 75%. Pieces mix, but a mix never seals. Caught water collects in a pocket on the chest piece (2 or 3 drops) and the rest is lost once it is full. The sip key (`G`) drinks it, and needs helmet and chest. Sipping does not cool you. Protection is about that of leather and chainmail. The patchwork helmet is only a mask on straps. The shapes and textures come from `docs/concepts/stillsuit.html`. Each stillsuit piece is made from the patchwork one with salvaged metal and sealing resin. |
| First materials | No clay. Desert mice, our own animal, are hunted for leather (1 or 2) and raw mouse (0 or 1), which fills half a drumstick raw and one and a half cooked. They come out at night and in shade, keep about 8 blocks from players unless someone sneaks up, run almost as fast as a sprint, and dig themselves in if the sun finds them with nowhere to hide. Scrub bushes grow on sand beside rock and give 2 or 3 things: up to 2 desert fibre and up to 2 sticks. Loose stones lie on and around rock, come up by hand and make our stone tools, because rock itself only drops with a pickaxe. Recipes: water jug (2 leather, 2 fibre), crafting table (2 fibre, 2 sticks), dew collector (3 fibre, 5 sticks), patchwork suit (10 leather, 14 fibre). Shapes come from `docs/concepts/survival.html`. |
| Thatch bed | 6 desert fibre in the shape of a door. A thin mat close to the floor, so it neither softens a fall nor bounces. An ordinary bed in every other way. Preview: `docs/concepts/thatch-bed.html`. |
| Sandstorms | A 50/50 chance every 3 days (give or take half a day, counting nights slept through), never in the first 2 days. One wall crosses the land in a straight line at 8 blocks a second: 90 seconds of warning, 2½ minutes inside. In the open: about 6 blocks of sight, water 3 times as fast, half a heart every 4 seconds. A sealed stillsuit (not the patchwork one) stops the damage but not the thirst. Shelter is anything solid within 14 blocks upwind. Worms and thumpers go unheard. Uncovered, unsheltered farms dry out, dew collectors stop, mice dig in, builds are never harmed. Where a storm is follows from the world's age alone (`Sandstorm`), so the client draws it without being told more than once. Test with `/arrakis storm`, `storm now` and `storm stop`. Preview: `docs/concepts/sandstorm.html`. |
| Farming | No soil. A drink poured on dune sand (sneaking, so nobody wastes one by accident) makes damp sand, the only ground things grow in. One drink lasts one harvest. About 4 minutes of high sun dry it out, and the plant then waits without dying. Shade, a thatch cover (1 desert fibre, gone with the harvest) or a dew collector next to it keep it damp. Sand tubers ripen in two nights and give 3 or 4. A stick grows into a scrub bush. Worms and sinkholes ruin a farm for good. Preview: `docs/concepts/tuber-farm.html`. |
| Wiki | `docs/wiki/index.html`, one page that works on its own. `docs/wiki/build.py` makes it: recipes, names, icons, blocks, ships and settings are read from the mod, and the words are in `pages.py`. |
| Wildlife | Only our own. Phantoms, patrols and wandering traders ignore a biome's list of animals, so they are kept out by the `arrakis:own_wildlife` dimension tag and two of Minecraft's biome tags. |
| Builds on sand | Never safe. Worms pass under anything built in the air above the sand, and a charge smashes what the mouth can reach. Only two layers of rock overhead stop them. |
| Wrecks | Crashed ships are safe zones on the sand: within 7 blocks of the hull, following its shape, nothing can be heard and worms never enter. The edge is never shown. It lasts forever, even once the wreck is stripped, and thumpers inside it call nothing. Three tiers with one design each for now: small (about 2 within a 36-chunk view), medium (about 1) and large (only in the Deep Desert, never near rock formations). No guards yet. Nothing lies within 4 chunks of a small wreck, 8 of a medium one or 12 of a large one, from hull to hull, and the smaller one makes way (`WreckTier.apart`). They are world structures (`wreck` package), so the zone is saved with the land. Scrap comes only from loose plating and resin only from lockers, so each wreck holds a set amount. The rest of the hull needs a salvaged pick and is only for building. The small one is a crashed ornithopter, the medium one a wide flat flyer lying on one edge, and the large one a vast hull of flat dark planes that broke in two. The large one has about 20 rooms where rogue NPCs will live later: two floors round a tall hold in the stern, one floor and a bridge in the bow, and never more than three floors. `docs/wrecks/ships.py` designs them, and the game builds exactly what it exports (`data/arrakis/wreck`). Every wreck turns one of four ways and works different plates loose. Preview: `docs/concepts/blocks.html`. |
| Tools | Our own instead of Minecraft's: a pick, a spade and a knife, in stone (`arrakis:tool_stones`) and in salvaged metal. As good as Minecraft's stone and iron. |
| Food and light | Sand tubers, scrub torches that never burn out, and glowglobes, as in `docs/concepts/salvage.html`. |
| Character | Homeworld and background (permanent), allegiance (can change) and look (can change at any time, `/arrakis look`). The builder opens as soon as a player first joins an Arrakis world and cannot be skipped, but Escape still reaches the pause menu. Nothing can hurt them until they finish. It is asked once per player per world, saved with the player, and kept after death. Players in older worlds are asked the next time they join. `/arrakis character reset` (operators) forgets the character and its perks and asks again, without touching items, experience or advancements. Starting items come with every answer, so a reset gives them again, but never after dying. The question is asked in dimensions tagged `arrakis:asks_for_character`. |
| Character perks | Homeworld: Arrakis loses water 15% slower; Caladan starts with a full jug but heats up 20% faster; Giedi Prime mines 20% faster but loses water 10% faster; the trader starts with 12 sticks, 12 fibre and 6 leather. Background: the Swordmaster does a full heart more with blades and starts with a crysknife; the Mentat has the mental map; the Bene Gesserit is 25% quieter and mice let them within 4.5 blocks; the Trooper has two more hearts but gets hungry a little faster; the Planetologist always gets 3 things from a bush and their dew collectors fill 25% faster. Allegiance is stored but does nothing until there are factions. |
| Crysknives | Daggers, quicker than a sword but weaker and half a block shorter. The Fremen Crysknife goes to Fremen and anyone born on Arrakis, the Offworld Crysknife to everyone else. |
| Noise line | A seismograph above the bars (`Seismograph`): a dark orange line without a background, as long as the row of hearts and centred on the screen. Each footfall jolts it, further the louder the step and the more noise has built up. Once a worm has heard the player it turns red and goes wild until the worm loses them. Hidden when there is no noise. |
| Logo | Rendered in Blender from the real worm model, which `docs/logo` also holds the scene script for. Smooth dunes, but the sand in the air is blocks of dune sand and pixelated dust like the game's. Square for icons, wide with the title in blocks. |
| Mental map | A Mentat holds the focus key (`V`) while standing still. After a second and a half they see which way things lie and a rough distance in words, never an exact spot: up to three rocks, home, their nearest dew collector, the Deep Desert or its edge, and the nearest wreck of each size within 1,600 blocks. Structures join it as they are added (`Recollection`). |
| Audience | Solo and small co-op, with NPC factions providing conflict |
| Art | Vanilla-plus: 16x textures, blocky models, smoother animation |
| Difficulty | Tense but fair by default, configurable |

## Sandworm movement

A worm moves like a submarine or a breaching whale, never like a snake.

**Travelling (wormsign).** The long back rides just clear of the sand from nose to tail, as one connected body and never as loose rings. Slate-violet plates with pale rims overlap along it, with a double row of blunt fins down the spine. Players see pulsing clouds of golden dust around the nose and along both flanks, with a few grains of sand in them. The dunes stay blocky. A charge throws up far more: a low bank rolling ahead of the mouth, and a ring billowing off the whole rim.

**Breaching.** The body is stiff. It leaves and re-enters the sand along one large arc, with sand pouring off overlapping rings. Neighbouring rings turn against each other. The maw opens like an iris.

**Surfacing.** The nose breaks the surface first and the body slides out behind it from the same spot as the worm drives on. It never rises flat.

**Diving.** The worm never stops and sinks flat. The head goes under first and the body keeps driving forward, following it down through the same spot until the tail is gone. Dust rolls away from the spot where it goes under.

**Charging.** This is how a worm usually feeds. It opens its mouth from far off (4 widths, at least 40 blocks) and comes on half risen, so its prey sees it coming. At 1.6 widths it charges in a straight line, faster than before. The mouth is always exactly as wide as the body. The front of the worm rises steadily out of the sand as it comes, until only the bottom quarter of the mouth is still under. Worms follow the broad shape of the land and go straight through any peak thinner than they are wide, however tall. The sand in the way is smashed out: juveniles and adults hurl some of the blocks, the grandfather only wipes them away. After 75 seconds the gap fills back in from the bottom, around anything built in it. The level saves what was taken (`SmashedDunes`). Standing on top of one is no escape from a charge. It aims once, so running sideways can save you and running straight away cannot. If it misses, or reaches rock, it dives.

**Feeding from below.** Only now and then (15% by default), and never the grandfather. The loosened sand settles at once into a turning sinkhole that pulls in anything on the surface. When the worm is feeding, the ground first trembles by a few pixels, then everything sinks slowly together. The worm goes under well short of its prey (20 blocks for a juvenile, 35 for an adult), so there is a quiet gap first. The sand never opens until its whole body is out of sight. The mouth then lies still under the sand, which slowly drains off it. Once it has fed, the worm only sinks, slowly, as the sand closes over it. Afterwards the sand fills back in.

The dust and sinkhole are visual unless a rule says otherwise, so that a passing worm does not permanently rewrite the terrain.

## Sandworm build plan

All five stages are built and pass their game tests; their values still need tuning by playing. Sizes and timings for each age are in `SinkholeShape`.

1. **Hearing.** Each player on sand builds up noise from distance moved: sprinting is loudest, sneaking is close to silent. It fades with time, and faster on rock. Too much noise calls a worm from about 90 blocks away.
   - A worm is called at 100 noise and loses the player once it fades to 30. Sprinting gets there in about 13 seconds, walking in about 50.
   - Steps carry through up to 8 blocks of floor to the sand below. Two layers of rock (`arrakis:worm_proof`) or an air gap stop them.
   - Dimensions with worms are listed in the `arrakis:worm_territory` tag.
   - Creative and spectator players make no noise.
2. **Hunting.** Within 1.6 widths of the noise it strikes: usually a charge, rarely a sinkhole. The worm heads for the last place it heard you, faster than a sprint. If you go quiet or reach rock, it loses you, then dives. It never enters rock.
3. **Wormsign.** Clouds of dust from particles (`WormDust`), without changing or covering any blocks. A smooth wave of sand was tried first and dropped, because it did not look like Minecraft. Preview: `docs/concepts/plumes.html`.
4. **Sinkhole.** Pacing sketch: `docs/concepts/sinkhole.html` (its hinged mouth was dropped). The warning tremble is only 1 to 4 pixels high; whole blocks move only once the sand starts sinking. When it reaches you, real sand blocks are removed to form the funnel. The entity must save which blocks it took and put them back at the end, when it is killed, or after a reload, so no scars are left. Remove and restore them without neighbour updates, or the surrounding sand will fall.
   - The hole takes sand, and the stone deep below it. Rock near the surface (under less than 6 blocks of sand) is left alone, and no hole opens where a mouth would not fit.
   - Anything built on the sand breaks and falls in. Builds are left alone if the `mobGriefing` rule is off.
   - Large holes change one part at a time, so that the grandfather does not stall slower computers.
5. **Swallow.** Kills anything in the maw with its own damage type. Cancelling the drops of that damage type destroys the items while still respecting `keepInventory`. Creative and spectator players are immune.

## Open

- Whether walking on a walkway raised above the sand should make noise. For now it does not, and only low ones get smashed.
- Whether worms destroy every block on sand or only what they pass through
- The grandfather's attack from below, saved for when machinery is added. It should open the sand with no run-up: no travelling worm beforehand, unlike the younger ages. Its sizes are still in `SinkholeShape`.
- How early each tool tier arrives
- Where to find crysknives. They stay rare for now and will turn up in sietches and Fremen outposts once those exist.
- What our ornithopter looks like. The small wreck in `docs/concepts/blocks.html` is a crashed one and a first idea: a teardrop body with a faceted cockpit over most of the nose, round shoulder joints, four long thin blade wings with an orange band near the tip, and a thin tail with two small blades. It does not tie us to anything.
- Sandworm lengths, breach heights and sinkhole sizes for each age. Proposals are in `docs/concepts/worm-ages.html`.
- Sound and music
- How to spare players Minecraft's "experimental settings" warning, which any custom world type triggers

## Constraint for later

Interplanetary travel is a distant goal. Arrakis rules (heat, thirst, worms, storms) should be attached to a dimension through data, never assumed to apply everywhere.
