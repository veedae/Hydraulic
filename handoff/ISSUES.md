# Handoff: upstream issues and bug hunt

State when the work was paused. Nothing here was confirmed with a real Bedrock client.

## 1. Fixes that are committed

Each commit passed the full `:shared:test` suite. "No test" means that no test covers the fix itself; the Geyser classes aren't on the test classpath.
Afterwards both jars were built at 4c54940 and rural-society (Fabric) and reality-broken (NeoForge) were run: they start, and block and item scores are the same as before. The individual fixes were not triggered on purpose.

| Commit | What went wrong | Fix | How it was tested |
|---|---|---|---|
| 3a99afa | Two mods in one jar got the same pack UUID, so Geyser refused the second pack. Seen in the log of a NeoForge pack for two mods. On later starts the packs after it were lost too. | The mod id is part of the UUID (`PackUtil.packUUID`). | `PackUtilTest` |
| 898a756 | A cached pack without a manifest, or with a broken one, stopped the packs of every mod from loading. | `PackUtil.readPackUUID` returns null for damaged packs, which are converted again. | `PackUtilTest` |
| 8c43a40 | If a mod no longer needed a pack, or writing the new one failed, the old file was still sent. | `PackPackager` deletes the old file first, and `PackManager.createPack` returns false when exporting fails. | `PackPackagerTest` for the empty pack. No test for a failed export. |
| 93a19d6 | Conversion threads added packs to Geyser's plain map at the same time, so packs could be lost. One refused pack also stopped the cached packs after it. | `PackListener` converts in parallel, then registers in order on one thread, with a guard for each pack. | No test. Found by reading; a lost pack was not observed. |
| 0d84704 | Geyser throws for values Java allows, so the item was missing. Seen in a log: `toms_storage:inventory_configurator`, with a default mining speed of 0. | `ComponentConverter` limits mining speed, eating time, food, armor, stack size, damage and enchantability, and drops duplicate tool rules and empty holder lists. | No test. Only the mining speed case was seen in practice; the others come from Geyser's source. |
| b64cb09 | Block shapes are worked out in a level where every block is the same, so a block that looks for the end of its column never found it. Errors that aren't exceptions also stopped the mod's other blocks. | `SingletonBlockGetter` has air more than 16 blocks away, and `BlockShapes` also catches `LinkageError` and `StackOverflowError`. | `SingletonBlockGetterTest`. No real mod with this problem is known. |
| 1b99e9f | One item or block that throws cost the mod its other ones. Light outside 0-15 made Geyser refuse the block. | A guard for each block and item in `BlockPackModule` and `ItemPackModule`, and limited light values. | No test. Found by reading. |
| 4c54940 | `fabric.mod.json`, language, OBJ/MTL and particle files that aren't valid UTF-8 failed to be read. A broken or empty language file hid the mod's other translations. | `IOUtil.reader` replaces bad characters like the game, and language files are read one by one. | `ModTranslationsTest`. The other file types have no test. |

## 2. Change in progress (not applied)

Saved as `handoff/replaced-pig-renderer.patch`: `git apply handoff/replaced-pig-renderer.patch`.

Files:
- `shared/src/test/java/org/geysermc/hydraulic/entity/EntityScannerTest.java` (new test `leavesVanillaEntitiesAlone`)
- `test/src/main/java/org/geysermc/hydraulic/fabric/test/client/HydraulicTestModClient.java` (registers the new renderer for the pig)
- `test/src/main/java/org/geysermc/hydraulic/fabric/test/client/ReplacedPigRenderer.java` (new)

**The bug:** mods can replace the renderer of a vanilla entity. `EntityScanner.scan` returns that entity as if it was the mod's own. Geyser refuses the `minecraft` namespace, which ends the loops in `EntityPackModule.onDefineEntities` and `onDefineEntityProperties`, so entities after it aren't registered. The pack also gets a client entity file for the vanilla entity. This is in the log of the soulstead-fabric run: enderscape replaces the enderman, and both events end with an error.

**The test does not show the bug yet: it passes without a fix.** The last run was `EntityScannerTest` alone and it succeeded. Either the scan doesn't find the pig, or Gradle didn't rerun the tests because only the test mod changed. Which one was not checked. Start with `:shared:test --rerun`.

**Planned fix, not written:**
1. In the renderer loop of `EntityScanner.scan`, skip ids in the `minecraft` namespace. That also covers the GeckoLib and sprite entities.
2. In `EntityPackModule`, guard each entity in both event methods, so one that Geyser refuses doesn't cost the others.

## 3. Upstream issues

85 issues: 29 already fixed, 39 not a bug here, 15 not checked yet, 2 can't fix. No commit so far was made for a specific issue, so none is marked "fixed now".

The body of every issue was read; comments were not available. "Code read" means the verdict comes from reading this repository's code, not from reproducing the issue. "Text only" means it was judged from the issue alone.

| Issue | Title | Verdict | Reason |
|---|---|---|---|
| 134 | When encountering an illegal resource, it should skip and warn instead of throwing an exception | already fixed | Code read, not reproduced: `MinecraftResourcePackReaderImplMixin.injectKeyCreation` replaces illegal characters in file names, unreadable JSON is logged and skipped, and `PackManager.readPack` treats a pack that still fails as empty. |
| 133 | Can it support key mapping for the Java version? | not a bug here | Text only: feature request (key mapping). |
| 131 | Mobs not showing up on bedrock despite their entity existing on java | already fixed | Code read, not reproduced: mobs are converted by `EntityPackModule` / `EntityScanner`. The mod in the issue was not tested. See the vanilla-entity bug in section 4, which can still lose every entity of one mod. |
| 130 | Armors and walls from mythic upgrades not showing on bedrock | already fixed | Code read, not reproduced: `ArmorPackModule` uses the equipment assets of all mods. The mod in the issue was not tested, and the part about walls was not checked. |
| 129 | Blocks disappear client-side after interacting and only come back after a while on bedrock | not checked yet | Likely related to block updates or prediction after an interaction. Not investigated; no cause known. |
| 124 | Hydraulic&Kaleidoscope | not checked yet | Code read, not reproduced: `BedrockMenu` shows modded menus as chests, which should cover the menu part. The crash described comes from the mod's own code reading an item when a menu closes. Not reproduced. |
| 123 | Can someone please update this mod to 26.3 | not a bug here | Text only: request for a newer Minecraft version; this fork is on 26.3. |
| 122 | custom end portal frame | already fixed | Code read, not reproduced: unbreakable blocks (negative destroy time) get `UNBREAKABLE_DESTROY_TIME` in `BlockPackModule.registerBlock`. |
| 120 | Can someone update this mod to 26.3 | not a bug here | Text only: request for a newer version. |
| 119 | Hydraulic convert isn't working | can't fix | Text only: the report only has a video and no log, so what failed can't be determined. |
| 118 | immersive aircraft | already fixed | Code read, not reproduced: covered by the general entity conversion. The mod was not tested. |
| 116 | Modded special render types and tint sources drop an item's model entirely | not checked yet | Partly fixed: `ItemSerializerMixin` uses the model inside unknown item model types. Logs of existing runs show it still loses the whole item when a `minecraft:special` model has an unknown type, also when only the fallback of a `select` does. See section 4. Tint sources were only reasoned about. |
| 112 | Issue with CC:Tweaked - Error Message | already fixed | Code read, not reproduced: unknown item model types fall back to a nested model, and `StateDefinition` works out blockstate conditions. That the exact message is gone was not confirmed. |
| 108 | Bug: Incorrect textures / question marks for certain Farmer's Delight and canvas blocks | not checked yet | Block entity drawing (`BlockRenderers`) should cover the signs. A pack with that mod was not looked at. |
| 107 | Compatibility issue with trimmable tools mod | already fixed | Code read, not reproduced: `MetadataSerializerMixin` skips metadata sections that can't be read instead of losing the pack. |
| 103 | New version, "1.20.1" | not a bug here | Text only: request for an older Minecraft version. |
| 102 | Can someone please update hydralic to minecraft java version 26.2 | not a bug here | Text only: request for another version. |
| 101 | Add support for 1.20+ | not a bug here | Text only: request for an older version. |
| 100 | Add support for 1.20.1 | not a bug here | Text only: request for an older version. |
| 98 | Is there any way to get hydraulic to work when I'm using geyser standalone? | not a bug here | Text only: question about standalone Geyser. |
| 97 | Conversion warnings logged once per blockstate/item instead of once per block — floods the log (hundreds of duplicate lines per mod) | already fixed | Code read, not reproduced: blocks are converted once each in `BlockPackModule`. The issue text says it was withdrawn. |
| 96 | Transparent block textures (glass) render opaque/black on Bedrock — render_method is derived only from canOcclude() | already fixed | Code read, not reproduced: `BlockPackModule.renderMethod` picks the method from the transparency of the textures. The issue text says it was withdrawn. |
| 95 | Custom block faces that reference a vanilla texture render as missing-texture on Bedrock | already fixed | Code read, not reproduced: `TerrainAtlas` handles vanilla texture ids. The issue text says it was withdrawn. |
| 94 | Bedrock clients never re-download regenerated packs (manifest `version` is always `[1,0,0]`) | already fixed | Code read, not reproduced: the pack UUID is made from the mod's and Hydraulic's files, so a changed pack is downloaded again. Covered by `PackUtilTest.packChangesWithTheMod` (commit 3a99afa). |
| 93 | Lootr is TOTALLY not working | not checked yet | Logs of existing runs show the mod's chest and shulker item definitions still fail to load ("Unknown item model type"). Whether the items and blocks look right anyway, drawn as blocks, was not checked. |
| 92 | Waystones issue | not checked yet | Code read, not reproduced: `BedrockMenu` shows modded menus. Logs of existing runs still have warnings that some of the mod's blocks could not be drawn. Not tested in a client. |
| 91 | Farmer's delight Canvas anything not working | not checked yet | Same as issue 108. |
| 89 | Want download for 1.21.11 nowere available | not a bug here | Text only: asks for a download. |
| 87 | Not functioning with a 26.1.2 server | not checked yet | About metadata with a minimum pack format above its maximum. Logs of existing runs show such sections are now ignored with a warning, but the issue's case was not confirmed. |
| 82 | I would like support for 1.21.1 | not a bug here | Text only: request for an older version. |
| 81 | [NeoForge 1.21.1] Server silently freezes on startup during ModLauncher Bootstrap | not a bug here | Text only: freeze on 1.21.1, which this fork doesn't support. |
| 80 | where are releases? | not a bug here | Text only: asks where releases are. |
| 78 | Update version for 26.1.2 | not a bug here | Text only: request for another version. |
| 77 | Minecraft wont open after adding hydraulic | not a bug here | Text only: installation problem without a usable log; judged support, not confirmed. |
| 75 | Make it downloadable on Modrinth and Curseforge plis | not a bug here | Text only: asks for a download page. |
| 74 | PS5 client texture dont work GeyserMC API custom items HYDRAULIC | already fixed | Code read, not reproduced: `PathShortener` keeps pack paths under 80 characters, tested by `PathShortenerTest`. That this is the cause on the console was not confirmed. |
| 73 | Hydraulic NioDirectoryFileException in converter-SNAPSHOT | already fixed | Code read, not reproduced: the NeoForge bootstrap opens jars as file systems for a mod's roots. |
| 72 | HydraulicMC(Seperate Project thats same as this just 1 click install and done) | not a bug here | Text only: advertises another project. |
| 71 | Only one version | not a bug here | Text only: request for more versions. |
| 70 | Bedrock players are unable to walk through modded doors | already fixed | Code read, not reproduced: collision boxes are made for every block state in `BlockShapes` / `BlockPackModule.createComponents`. |
| 69 | Bedrock players are unable to craft | not checked yet | Not investigated. Recipes with modded registry ids would be the place to start. |
| 68 | Feature Request: Add support for Minecraft 1.21.x | not a bug here | Text only: request for an older version. |
| 65 | StringIndexOutOfBoundsException in TextureConverter when converting Farmer's Delight | already fixed | The converter source read here guards textures without a directory in `TextureConverter`. Not reproduced. |
| 63 | Hydraulic插件导致服务器崩溃：NotDirectoryException | already fixed | Same as issue 73. |
| 62 | Possibly incompatible with Lithostitched | not checked yet | `MetadataSerializerMixin` skips unreadable sections, but it was not confirmed that the message in the issue is thrown inside the guarded part. |
| 57 | Seems to be incompatible with Forge Config API Port | already fixed | Same as issue 107. |
| 56 | Crashing server while trying to startup | can't fix | Text only: only refers to an attached crash log that isn't available. |
| 55 | Invalid Key | already fixed | Same as issue 134. |
| 54 | Hydraulic crashes the server (1.21.10) | already fixed | Same as issue 107. |
| 53 | Possibly incompatible with C2ME | not checked yet | A workaround for that mod was read in the Fabric code, but it was not confirmed that it covers the report. |
| 51 | (Suggestion) Forge support for older version (1.20.X) | not a bug here | Text only: request for Forge. |
| 50 | Persistent Gson JsonParseException (Unescaped Control Characters) in Hydraulic Mod with Minecraft 1.21.8 + Full Fabric Ecosystem | already fixed | Code read, not reproduced: `fabric.mod.json` is read with a lenient parser. That control characters are accepted was not tested. Commit 4c54940 also accepts files that aren't valid UTF-8. |
| 49 | Arch Linux Only: Newer versions have more error blocks with Biomes O' Plenty compared to older versions | not checked yet | Conversion of blocks was rewritten since. The mod in question was not compared. |
| 48 | How do I create a build for fabric 1.20.1? | not a bug here | Text only: build question for an old version. |
| 47 | Latest version causes more error blocks compared to previous version | not checked yet | Same as issue 49. |
| 46 | Porting to other versions of Minecraft | not a bug here | Text only: porting request. |
| 44 | Add support for Repackaged Datapack Mods | not a bug here | Text only: feature request. |
| 43 | Custom Hanging Signs Don't Render Properly and Allow Xraying | not checked yet | `BlockRenderers` draws signs, which should cover it. Hanging signs were not checked. |
| 39 | Make a file to put in a folder | not a bug here | Text only: feature request. |
| 37 | 1.21.6 | not a bug here | Text only: request for a version. |
| 36 | 80 characters limit in resource path | already fixed | Code read, not reproduced: `PathShortener`, tested by `PathShortenerTest`. |
| 34 | Error code 1, crash on java 21 and not run on java 17 | not a bug here | Text only: wrong Java version for an old release. |
| 32 | Some block/item models cause a crash in the creative inventory when loaded | already fixed | Code read, not reproduced: models are made by `BlockModelConverter` with `ModelConverterMixin`. Needs a real client to confirm. |
| 31 | resource is null | already fixed | Code read, not reproduced: parts that failed to load are skipped in `MinecraftResourcePackReaderImplMixin.addTo`. |
| 30 | Update to 1.21.4 | not a bug here | Text only: request for a version. |
| 28 | Crashes 1.20.6 server | not a bug here | Text only: crash on 1.20.6. |
| 27 | I don't understand | not a bug here | Text only: support question. |
| 26 | Can 1.18.2 Mohist use this plugin? | not a bug here | Text only: question about 1.18.2. |
| 25 | NeoForge check is not bypassed, kicking bedrock players | already fixed | Code read, not reproduced: handled by a network mixin in the NeoForge module. |
| 24 | 1.21 update? | not a bug here | Text only: request for a version. |
| 23 | i was unable to join a server after the update and my friend said that i need to wait for the devs to fix it but i dont believe that its true. could you kindly give a tutorial on how to fix this problem. | not a bug here | Text only: support question. |
| 22 | crashes the server fabric (1.20.6) | not a bug here | Text only: crash on 1.20.6. |
| 21 | I have a question | not a bug here | Text only: question. |
| 20 | error by loading geyser-fabric-2.3.2-SNAPSHOT+build.697.jar | not a bug here | Text only: old Geyser build on 1.20.6. |
| 19 | 1.20.1 with mohist, some mods not loaded | not a bug here | Text only: 1.20.1 on a hybrid server. |
| 18 | (Suggestion) Geyser-Standalone and Proxy Support | not a bug here | Text only: feature request. |
| 17 | tool type must be set if the custom item is chargeable! | already fixed | Code read, not reproduced: bows and crossbows get the chargeable component of the current API in `ItemPackModule`; the old tool type is gone. |
| 16 | Polymer support | not a bug here | Text only: feature request. |
| 13 | armor model does not work when being worn | already fixed | Code read, not reproduced: worn armor is made by `ArmorPackModule`. Horse, wolf and llama armor still has a TODO there. |
| 12 | Ad Astra render issues | already fixed | Same as issue 11. The mod was not tested. |
| 11 | Blocks that are bigger than bedrocks rendering bounds break custom blocks in a chunk | already fixed | Code read, not reproduced: `SizeLimit` squeezes models over Bedrock's limit, tested by `SizeLimitTest`. |
| 10 | Replace GeyserRelocationMixinExtension with a build time script | already fixed | Code read, not reproduced: the class no longer exists. |
| 4 | the mod works right but ... | not checked yet | Modded menus are covered by `BedrockMenu`; the other parts of the report were not checked. |
| 2 | Hydraulic conflicts with MCXBOX broadcast extension | not a bug here | Text only: conflict with another project's extension. |
| 1 | Error on compiling | not a bug here | Text only: build problem of an old state. |

## 4. Suspected bugs that aren't fixed

Seen in the logs of existing runs:
- **Vanilla entities with a replaced renderer:** see section 2.
- **Items with unknown special models:** `mixin/creative/ItemSerializerMixin.nestedModel`. It tries the first nested model only, so a `select` with a normal model for `gui` and an unknown special type as `fallback` loses the whole item (`mutantmonsters:endersoul_hand`). Plan: try each candidate and skip the ones that throw, and use nothing from a `minecraft:special` node itself, as known special types also give no model.
- **Fonts with very wide spaces:** the converter's `FontTransformer.transform`. A `space` provider in `minecraft:default` with an advance of 8192 probably makes the glyph image 131072 pixels wide, which throws and loses the mod's whole pack (seen for stellarity; that the space provider is the cause is inferred). Plan: a mixin that leaves out very wide spaces, and a guard around each texture transformer in `TextureConverter.extract`, so one that throws doesn't cost the pack.
- **NeoForge atlas sources:** an atlas with `neoforge:namespaced_directory` can't be read, so its other sources are lost too. What that changes visibly was not checked.

Only from reading the code:
- `BowPackModule`: a bow with fewer than three pulling frames leaves `texture.bow_pulling_1` or `_2` undefined, though the render controller uses them.
- `EntityPackModule.convertModel`: files are named after the entity's path only, so two namespaces in one jar with the same path overwrite each other's client entity, render controller and animation.
- `BlockPackModule.preProcess` and `PackManager.registerAssetOwner`: a blockstate file from another mod that overrides this one is ignored, while Java uses it.
- `CullingRules.identifier`: `a/b_c` and `a_b/c` may give the same identifier.
- `PackManager.initialize`: if the vanilla pack can't be downloaded or read, starting may fail. Not checked.
- The pack UUID doesn't depend on other mods, so a cached pack stays the same when another mod that affects it changes.
- Textures with the same path in two namespaces of one mod may collide, as the converter's output path has no texture namespace.
- NeoForge's own assets are ignored, so models with a `neoforge:` parent may lose what they inherit.

Looked into and not bugs: random damage to PNG files (75,000 variants) never made `ImageIO` throw anything but `IOException`. The game should also refuse a model element without faces, which is from memory rather than checked in its code.

## 5. What was and wasn't reviewed

**Read:** pack, item, component, block (with OBJ models), compat, menu, network, sound, config, storage and most of util in `shared`; the creative, converter, geyser and minecraft mixins; the `fabric` and `neoforge` modules. In `entity`: `EntityPackModule` and most of `EntityScanner`.

**Not reviewed:** the rest of `entity` (runtime, animation, geckolib, layer, vanilla), `particle`, `renderer`, `client`, and the conduit and geckolib mixins.

**Not run:**
- Afterwards both jars were built at 4c54940 and rural-society (Fabric) and reality-broken (NeoForge) were run: they start, and block and item scores are the same as before. The individual fixes were not triggered on purpose. Soulstead and driftwild were not rerun, and the Bedrock test client has not joined with these fixes.
- Scores to compare with (blocks identical, items identical): rural-society 45219/45250, 1800/1822; reality-broken 48037/48061, 1931/2008; soulstead 63777/63971, 1448/1463; driftwild 189045/189461, 6941/7418.
- Item and pack counts may change, as items and packs that were missing are now registered.
