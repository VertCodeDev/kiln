# Custom items

Kiln finds both kinds of custom item in the Java pack:

- **Item models** (1.21.4 and later): every `assets/<namespace>/items/<path>.json` outside
  `minecraft`. An item a player holds names it as `item_model: <namespace>:<path>`.
- **Legacy overrides**: every `custom_model_data` override in `assets/minecraft/models/item/<item>.json`.

A model whose parents end at `item/generated` or `item/handheld` is flat: its icon is its layers. Any
other model is 3D: it becomes Bedrock geometry with its textures in one atlas, an attachable so it is
held as the model, and an icon drawn from above like a block in Java's inventory.

Since 1.21.4 any Java item can wear any item model, so tell Kiln which item the server puts custom
models on:

```yaml
bedrock:
  items:
    base: minecraft:paper              # the default
    bases:
      "myserver:tool/": minecraft:diamond_pickaxe   # models whose id starts with this
      "myserver:egg/": [minecraft:paper, minecraft:egg]   # models the server puts on more items
```

Geyser only finds a model on the Java items it was told about: a model the server puts on an item
missing here shows as that plain item on Bedrock. List every item a prefix is used on; the first is
the main one. Each other item gets its own Bedrock id, the main id with `__on_<item>` on the end,
and its own copy of the icon and attachable.

## Worn armor

Java draws a worn piece with the equipment asset its `equippable` component names. That component
is set by the server, so tell Kiln which asset each piece uses, by model id prefix:

```yaml
bedrock:
  items:
    armor:
      "myserver:armor/ruby/": myserver:ruby     # assets/myserver/equipment/ruby.json
```

Kiln then writes the piece an attachable like Bedrock's own armor: the humanoid armor geometry for
its slot, with the texture of the asset's `humanoid` layer (`humanoid_leggings` for leggings). The
slot comes from the Java item (`minecraft:diamond_chestplate`) or, failing that, from the end of
the model id. Without this, a Bedrock player wearing the piece shows nothing on that slot.

The build writes `<id>-<version>.geyser.json` next to the packs: Geyser's own item mappings
(format 2). `kiln-geyser` registers them through Geyser's API, or copy the file into Geyser's
`custom_mappings/` when you do not use the extension.

## Held in the hand

A 3D item is held where its Java model's `display` block says, for the right and left hand in first
and third person and on the head. Kiln turns each into an animation on the item's attachable and
picks the right one with Bedrock's `c.is_first_person` and `c.item_slot`; on the head the item is
hidden in first person, as on Java. The offsets that bring Bedrock's hand to where Java holds an
item are the values the open source java2bedrock converter measured in game. `gui`, `ground` and
`fixed` have no Bedrock equivalent and are not used.
