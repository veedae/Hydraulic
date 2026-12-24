# Mod compat

Hydraulic converts most of a mod on its own. A compat folder fixes the parts it can't.

## Where the folder goes

The folder is named after the mod's ID. The first place that has something wins:

| Place | For |
|---|---|
| `config/hydraulic/compat/<mod id>/` | Server owners |
| `hydraulic/<mod id>/` in any mod's jar | Mod authors, for their own mod or an addon |
| `shared/src/main/resources/hydraulic/<mod id>/` in this repository | Fixes shipped with Hydraulic. Open a PR! |

## What goes in it

```
hydraulic/examplemod/
├── compat.json
├── screens.json
└── assets/examplemod/models/block/machine.json
```

### `assets`

These are normal Java resource pack files, and are used instead of the mod's own. For example, a block that is drawn by
code has an empty model, so give it a model that looks like it. Models can also use an OBJ file with NeoForge's or Forge's
loader.

Chests can use Hydraulic's own chest model with their texture. They also need a block state that turns the model, which
faces south. [`lootr`](../shared/src/main/resources/hydraulic/lootr) is an example:

```json
{
  "parent": "hydraulic:block/chest",
  "textures": { "chest": "examplemod:entity/chest/iron" }
}
```

### `compat.json`

Everything in it is optional.

```json
{
  "menus": {
    "examplemod:machine": {
      "buttons": [
        { "id": 0, "name": "Start", "icon": "minecraft:lime_dye" }
      ],
      "info": [ "Progress: {0} of {1}" ]
    }
  },
  "actions": [
    { "name": "Open backpack", "payload": "examplemod:open_backpack" },
    { "name": "Next mode", "payload": "examplemod:change_mode", "data": "01" }
  ],
  "parts": {
    "examplemod:machine": [
      { "model": "examplemod:block/machine_wheel", "x": 90, "when": { "powered": "true" } }
    ]
  },
  "items": {
    "examplemod:pedestal": { "Item": [0.5, 1, 0.5] },
    "examplemod:shelf": { "Books[0]": [0.75, 0, 0], "Books[1]": [0.25, 0, 0] }
  },
  "models": {
    "examplemod:backpack": {
      "parent": "examplemod:block/backpack_base",
      "textures": { "0": "$backpackTexture" }
    }
  }
}
```

**`menus`** describes what only the Java screen knows, by menu type:
- `buttons` replaces the buttons Hydraulic finds. The `id` is what the menu's `clickMenuButton` gets.
- `info` describes the menu's values. `{0}` is replaced with its first data slot, `{1}` with its second and so on.

**`actions`** replaces the actions Hydraulic finds for the mod's keys. Bedrock players choose from them by emoting while
sneaking, or with `/hydraulic actions`.
- `payload` is the payload the Java client sends when the key is pressed.
- `data` is the content of that payload in hexadecimal, for payloads that have any.

**`parts`** adds what the mod's code draws on top of a block, like the moving parts of a machine. Without it, Hydraulic adds
the parts that the block's item has and the block doesn't, so only blocks that still look incomplete need it.
- `model` is the model of the part. Hydraulic shows it on top of the model from the block state, and turns it with the block.
- `x`, `y` and `z` turn the part first, like in a block state.
- `when` only shows the part in some states, like in a multipart block state.

If the block has no model of its own, it's turned by its `facing` or `axis`. [`create`](../shared/src/main/resources/hydraulic/create)
is an example.

**`items`** is where blocks show the items they hold, such as the one on a pedestal. Without it, Hydraulic shows the items of
every block whose renderer draws some, on top of the block. With it, only the blocks in it show items.
- The blocks are listed by the ID of their block entity, which `/data get block` shows as `id`.
- The items are listed by the [path](https://minecraft.wiki/w/NBT_path) to them in what the block entity sends to the client,
  which is usually what `/data get block` shows too.
- The position goes from 0 to 1 in the shape of the block when it faces north, so a `y` of 1 is on top. Hydraulic turns it with
  the block.

**`models`** says how to write a model format that the mod adds in vanilla's, for models and block states with a
`fabric:type`, a `loader` or, in block states for NeoForge, a `type`. `$backpackTexture` is replaced with that field of
the original, and `$state.x` with the `x` inside its `state`.

### `screens.json`

Menus get a Bedrock screen that looks like their Java one when Hydraulic can read it from the mod's client code. It also
has to know where the slots are, which it finds by creating the menus of the mod and its blocks when the server starts. Some
menus need more than that, such as those of items. Hydraulic saves the layout of these when a Bedrock player first opens
them, in `config/hydraulic/compat/<mod id>/screens.json`, and uses it after a restart. Ship that file to have the screen
right away:

```json
{
  "examplemod:machine": {
    "menu": "com.example.examplemod.MachineMenu",
    "slots": [ [ 44, 17 ], [ 116, 35 ], [ 44, 53 ] ],
    "inventory": [ 8, 84 ],
    "hotbar": [ 8, 142 ]
  }
}
```

## Entities that are made of blocks

Elevators, ships and the like are drawn by code too. If the entity implements
[`BlockStructure`](../shared/src/main/java/org/geysermc/hydraulic/api/BlockStructure.java), Hydraulic shows its blocks to
Bedrock players and moves them along. Hydraulic does this for Create's contraptions with a
[mixin](../shared/src/main/java/org/geysermc/hydraulic/mixin/create/AbstractContraptionEntityMixin.java), which also works
for mods that can't depend on Hydraulic.

Blocks for which `isUsable` is true can be tapped, which calls `useBlock`. Passengers sit on the block that `seat` returns for
them. That's how Bedrock players sit in Create's trains and drive them.

## Items that lie in blocks

Hydraulic shows the items that a block draws where [`compat.json`](#compatjson) says, or on top of the block. If they move,
like on a belt, the block entity can implement
[`ItemHolder`](../shared/src/main/java/org/geysermc/hydraulic/api/ItemHolder.java) to say where they are. Hydraulic does this
for Create's belts.

## Settings that are changed on the block

Some blocks have settings that Java players change by clicking on a part of them, like the speed of a motor. If the block
entity implements [`BlockSettings`](../shared/src/main/java/org/geysermc/hydraulic/api/BlockSettings.java), Bedrock players
get a form with them when they use the block while sneaking, without holding an item. Hydraulic does this for Create's
machines, whose filters are chosen from the player's inventory.

## Menus that show more than slots

Some menus are only a list to choose from, like the waystones a player can teleport to. If the menu implements
[`ChoiceMenu`](../shared/src/main/java/org/geysermc/hydraulic/api/ChoiceMenu.java), Bedrock players get a form with a button
for each choice. If it is a list of settings instead, like the name of a waystone, it can implement
[`SettingsMenu`](../shared/src/main/java/org/geysermc/hydraulic/api/SettingsMenu.java). Hydraulic does both for
[Waystones](../shared/src/main/java/org/geysermc/hydraulic/mixin/waystones). Create's stock keeper is a `SettingsMenu`
too, which places the order in `submit`.

A `SettingsMenu` can have slots as well, like Create's filters, which need items and a choice between allowing and denying
them. These menus get a button that opens the form, and come back when it is closed.

## Testing

`./gradlew :fabric:runServer` starts a server with the test mod, whose compat folder is in `test/src/main/resources/hydraulic`.
Bedrock players can use `/hydraulictest machine` there to open its menu.
