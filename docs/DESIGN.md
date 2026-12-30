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
| Vanilla content | No Nether or End on Arrakis. Dune resources and progression replace vanilla's. |
| Sandworm look | One round maw of long bristles, ragged lip, weathered-rock skin |
| Sandworm | Cannot realistically be killed. Swallows players, mobs and machines on sand. |
| Sandworm ages | Age sets the size: juveniles are 7 blocks wide, adults 14, the grandfather 50. Each is rarer than the last, and adults are more common further out. The grandfather has a 5% chance, only in the deep desert (2,000 blocks from the world spawn). Seeing two should be very unlikely. |
| Worm spawning | Random, weighted by place. Worms are never saved or tracked while nobody is near, to avoid lag. |
| Placed rock | Two layers protect you, from being heard and from worms. One layer does not. |
| Being swallowed | You lose everything on you: items, armour and experience. Nothing is recoverable. |
| Builds on sand | Never safe |
| Character | Homeworld, background, allegiance, appearance. Origin is fixed; allegiance can change. |
| Character perks | As shown on the concept sheet (`docs/concepts/index.html`) |
| Audience | Solo and small co-op, with NPC factions providing conflict |
| Art | Vanilla-plus: 16x textures, blocky models, smoother animation |
| Difficulty | Tense but fair by default, configurable |

## Sandworm movement

A worm moves like a submarine or a breaching whale, never like a snake.

**Travelling (wormsign).** The long back rides just clear of the sand from nose to tail, as one connected body and never as loose rings. Slate-violet plates with pale rims overlap along it, with a double row of blunt fins down the spine. Players see a V-shaped wave of sand, like a ship's wake, with boiling sand above the worm, ridges slumping inward behind it, and low golden dust that hangs in a long trail.

**Breaching.** The body is stiff. It leaves and re-enters the sand along one large arc, with sand pouring off overlapping rings. Neighbouring rings turn against each other. The maw opens like an iris.

**Surfacing.** The nose breaks the surface first and the body slides out behind it from the same spot as the worm drives on. It never rises flat.

**Diving.** The worm never stops and sinks flat. The head goes under first and the body keeps driving forward, following it down through the same spot until the tail is gone. The wave rolls on a little way ahead and settles.

**Stopping to feed.** The loosened sand settles at once into a turning sinkhole that pulls in anything on the surface. When the worm is feeding, the middle drains away and slowly uncovers its huge open maw, bristles and all. Afterwards the sand fills back in.

The wave, dust and sinkhole are visual unless a rule says otherwise, so that a passing worm does not permanently rewrite the terrain.

## Sandworm build plan

Stages 1 to 3 are built and pass their game tests; their values still need tuning by playing. Stages 4 and 5 are not started, so a worm that reaches you passes underneath and leaves.

1. **Hearing.** Each player on sand builds up noise from distance moved: sprinting is loudest, sneaking is close to silent. It fades with time, and faster on rock. Too much noise calls a worm from about 90 blocks away.
   - A worm is called at 100 noise and loses the player once it fades to 30. Sprinting gets there in about 13 seconds, walking in about 50.
   - Steps carry through up to 8 blocks of floor to the sand below. Two layers of rock (`arrakis:worm_proof`) or an air gap stop them.
   - Dimensions with worms are listed in the `arrakis:worm_territory` tag.
   - Creative and spectator players make no noise.
2. **Hunting.** The worm heads for the last place it heard you, faster than a sprint. If you go quiet or reach rock, it loses you, then dives. It never enters rock.
3. **Wormsign.** Drawn on the client over the real dunes, without changing blocks.
4. **Sinkhole.** Sketch for critique: `docs/concepts/sinkhole.html`. The warning tremble is only 1 to 4 pixels high; whole blocks move only once the sand starts sinking. When it reaches you, real sand blocks are removed to form the funnel. The entity must save which blocks it took and put them back at the end, when it is killed, or after a reload, so no scars are left. Remove and restore them without neighbour updates, or the surrounding sand will fall.
5. **Swallow.** Kills anything in the maw with its own damage type. Cancelling the drops of that damage type destroys the items while still respecting `keepInventory`. Creative and spectator players are immune.

## Open

- Whether a walkway raised above the sand is safe. For now it makes no noise.
- Whether worms destroy every block on sand or only what they pass through
- What replaces wood, and how early each tool tier arrives
- Sandworm lengths, breach heights and sinkhole sizes for each age. Proposals are in `docs/concepts/worm-ages.html`.
- Final look of the stillsuit and character screen
- Sound and music
- How to spare players Minecraft's "experimental settings" warning, which any custom world type triggers

## Constraint for later

Interplanetary travel is a distant goal. Arrakis rules (heat, thirst, worms, storms) should be attached to a dimension through data, never assumed to apply everywhere.
