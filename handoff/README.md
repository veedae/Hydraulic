# Handoff

Where the work on converting modpacks stands, so it can be picked up without any earlier context. This folder isn't
part of the mod: delete it before merging anywhere.

- `README.md`: this file
- `ISSUES.md`: the 85 upstream issues with a verdict for each, eight bug fixes, and suspected bugs that aren't fixed
- `replaced-pig-renderer.patch`: a change that was in progress, see section 2 of `ISSUES.md`
- `tools/`: the scripts that start modpacks, score the conversion and join with a Bedrock test client

## Goal and rules

Convert as much of any mod as possible for Bedrock players, as close to Java as possible and without anyone's help, and
test it on big modpacks. Some things will need compat addons. The code must match the repository's style and be readable
and maintainable.

- Work on `feature/modpack-conversion` in `veedae/Hydraulic`. Never push to upstream, and open no pull request unless asked.
- No attribution lines in commits or anywhere else. Commits are authored by veedae with the GitHub no-reply address.
- `claude/pensive-clarke-s3e4d2` is the same work with its old history. Don't merge it back; it should be deleted.
- One focused commit per change with a short imperative title. The full unit tests must pass first.
- The repository is a public fork, so GitHub doesn't offer to make it private.

## State

Minecraft 26.3, Java 25, Geyser 2.12.2-SNAPSHOT. The unit tests pass and both loaders build.

Last measured scores against the Java models:

| Pack | Blocks | Items |
|---|---|---|
| rural-society (Fabric) | 45219 / 45250 | 1800 / 1822 |
| reality-broken (NeoForge) | 48037 / 48061 | 1931 / 2008 |
| soulstead (Fabric) | 63777 / 63971 | 1448 / 1463 |
| mellow-reverie (Fabric) | 9357 / 9390 | 1988 / 2022 |
| driftwild (NeoForge) | 189045 / 189461 | 6941 / 7418 |
| smp-aesthia (NeoForge) | 445598 / 459881 | 8112 / 8951 |
| block-railway-engineering (Fabric, Create) | 126410 / 130288 | 2614 / 2904 |
| long-haul (Fabric) | 99.99% | 6681 / 6699 |

Only the first two were measured with the latest commit, long-haul well before the others.

- Models over Bedrock's 30 pixel limit are squeezed on purpose and count as different. Most of driftwild's items are that.
- "Texture file missing" for `lootr:trophy` and `mutantmonsters:throwable_block` is a false alarm: they use textures built into Bedrock.

**Nothing has been looked at in the real Bedrock game.** The test client joins and reads everything, but can't draw.

## What to do next

1. **Join from a real Bedrock client.** Driftwild matters most: it sends about 45 MB of block data, and the test client only
   took it after its 10 MB limit was raised. Also look at Create's doors (they open like vanilla ones) and the mobs.
2. **Replaced vanilla entities** (section 2 of `ISSUES.md`). In soulstead, enderscape replaces the enderman, and both
   entity events end with an error, so entities after it are lost. The most valuable known bug.
3. **The other bugs in section 4 of `ISSUES.md`**, starting with items with unknown special models and fonts with wide spaces.
4. **The 15 upstream issues that aren't checked yet.** Most "already fixed" verdicts come from reading, not reproducing.
5. **Modded menus.** `BedrockMenu` shows them as chests. Simple ones with slots are realistic, custom screens aren't.
6. **Waystones' runes**, which come from the mod's own model loading.

## Known gaps, with the reason

Not realistic without an addon:
- Create's moving machines and contraptions, and the sliding of its doors. They are drawn from Create's own model cache,
  which only its client start-up fills. The doors are shown with the still models next to their particle model.
- Blocks that look like what is stored or built in them: `ae2:cable_bus`, `ae2:paint`, `offgrid:mixed_slab`,
  `strapped:backpack`, `chopt:shrinking_stump`, copycats.
- Better Combat's weapon trails, Waystones' travel list and other custom screens.
- Models in a mod's own format or picked by its data: tcad's dart frogs, `spell_engine:*`, `camerapture:picture_frame`.

Nothing to convert:
- Invisible on Java too: `naturalist:glow_goop`, `hole_filler_mod:light_block`, `icys-better-horses:hearthlight`,
  `ae2:matrix_frame`, `create:water_wheel_structure`, culturaldelights' beanstalk signs.
- smp-aesthia's Create ships without its textures and models, so its honey and chocolate stay magenta.

Skipped, as a general fix would show them wrong or frozen: `wilderwild:firefly`, `tcad:dice`, `tcad:card`. Their look
depends on the colour, roll or flight direction of each entity.

Animations with parts that don't compile (search the debug log for "Could not compile", which gives the reason):
- `archers:spirit_wolf` and `wizards:frost_elemental`: conditions from vanilla's animation loops, unrolled
- `guardvillagers:guard`: the hat
- `connectiblechains:chain_knot`: depends on the chains attached
- `village-quest` NPCs and `wilderwild:jellyfish`: only the visibility of a part

## How it works

- `pack/`: `PackManager` reads mods and runs every `PackModule` (found through AutoService); `PackListener` registers the
  packs with Geyser. `ModAssets` looks assets up across mods, and `RenamedSprites` handles atlases that rename textures.
- `block/`: `BlockModelConverter` picks the models of each state, `ElementBaker` and `CubeBaker` turn them into cubes,
  `SizeLimit` squeezes large ones, and `BlockPackModule` writes and registers them.
- `renderer/`: runs the block entity renderers of mods on the server and records what they draw. Client classes come from
  the vanilla client jar through `RendererClassLoader`; `MissingCodeRemover` takes out calls to what isn't kept, and those return 0 or null.
- `entity/`: `EntityScanner` reads renderers from their code with the Conduit library. `RendererReader` finds the model,
  texture and pose, `animation/` compiles model code into Molang, `SpriteEntity` and `ShownItems` handle entities drawn as
  an item, and `VanillaLookalikes` picks the vanilla stand-in for the rest.

Things that cost time before:
- Anything written to packs needs an ordered map, or players download packs again after each restart.
- Skulls must be looked up by `SkullBlock.Type.getSerializedName()`: evaluated types are other objects.
- JOML's `Math.clamp` and `Math.lerp` take their arguments in another order than Minecraft's `Mth`.
- The unit tests have no Geyser classes and no mixins.
- Creating mod objects can hang or throw anything, including errors that aren't exceptions.

## Testing

Unit tests:

```bash
./gradlew :shared:test
```

Jars:

```bash
./gradlew :fabric:mergeShadowAndJarJar :neoforge:mergeShadowAndJarJar
```

The scripts in `tools/` expect a folder `/tmp/hydraulic-work` with this in it. The paths are written into the scripts, as
are a few Gradle cache paths and the checkout in `/home/user/Hydraulic`, so change those to fit.

- `tools/`: this folder
- `server/`: `server.jar` and `client.jar` of Minecraft 26.3, `geyser-fabric.jar`, `geyser-neoforge.jar`, `vineflower.jar`,
  and `lib/` with Fabric Loader and its libraries (ASM and Sponge Mixin). `audit.jar` and `audit-neoforge.jar` are built by
  `tools/audit-mod/build.sh` and `build_neo.sh`.
- `neo/server/libraries`: made by the NeoForge installer. Each NeoForge run has a file `NEOFORGE` with its version
  (driftwild 26.3.0.119, reality-broken 26.3.0.115, smp-aesthia 26.3.0.95).
- `src/`: unpacked sources of `geyser-core`, `mcpl`, `converter`, `conduit` and `creative-api`. The scores need `src/converter/mappings/textures.json`.
- `runs/<pack>-<loader>/`: a server for each modpack, with the name of the pack on Modrinth

Main scripts:

| Script | What it does |
|---|---|
| `packs.py <folder>` | downloads modpacks for 26.3 from Modrinth |
| `fetch_mods.py <mrpack> <run> <cache> [mods to skip]` | fills a run with the server mods of a modpack |
| `build.sh`, `build_neo.sh` | build a jar and put it in `server/` |
| `full_run.sh <run>` | starts a pack and scores blocks, items and entities, in 2 to 5 minutes |
| `several.sh <run>...` | the same for several packs, listing blocks that show nothing |
| `bot/build.sh`, `bot/joins.sh <run>...` | build the Bedrock test client, and join packs with it |
| `dec.sh <jar> <name> <glob>...` | decompiles classes of a mod |

Only one server can run at a time. After `joins.sh`, wait for `run_server.py` to end before starting another.
Debug logs are in `runs/<run>/logs/all-debug.log`.
