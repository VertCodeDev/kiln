<div align="center">

# Kiln
*One pack for Java and Bedrock: build it, check it, publish it*

[![](https://img.shields.io/badge/license-MPL--2.0-blue?style=flat-square)](LICENSE)
[![](https://img.shields.io/badge/minecraft-1.21%20to%2026.3-8FCA5C?style=flat-square)](https://www.minecraft.net/en-us/download/server)
[![](https://img.shields.io/badge/java-21%2B-ED8B00?style=flat-square)](https://adoptium.net/)
[![](https://img.shields.io/badge/geyser-2.11%2B-1F8CEB?style=flat-square)](https://geysermc.org/)
[![](https://img.shields.io/badge/folia%20%26%20canvas-ready-5865F2?style=flat-square)](https://github.com/VertCodeDev/kiln#readme)

</div>

* * *

# ✨ Introduction

**Kiln** turns one folder of resource pack files and one `kiln.yml` into everything a server with
Java and Bedrock players needs: a Java resource pack, a Bedrock resource pack, the item mappings
Geyser needs, and an index that tells your proxy and Geyser which server wears which pack. One
command builds it, one command publishes it, and Kiln's own plugins send it to players: nothing
is ever copied into Geyser or a server by hand.

It does six things:

| | |
|---|---|
| 📦 **Packs** | A Java pack and a Bedrock pack from the same sources, built the same way every time |
| 🔤 **Glyphs** | Every icon and rank tag in your font drawn on Bedrock too, at the size Java draws it |
| 🗡️ **Items** | Custom items and 3D models on Bedrock, with the Geyser mappings written for you |
| 🖼️ **Menus** | Java menus with glyph backgrounds look the same on Bedrock |
| 🔊 **Sounds and HUD** | Custom sounds play on Bedrock, and glyph boss bars and the sidebar look like Java's |
| 🚚 **Sending** | The Java pack to every player from Velocity or Paper, the Bedrock pack through Geyser |

## 🚀 Why Kiln

**Bedrock players should see the server Java players see, without anyone keeping two packs.**
Everything is designed around that:

- **One source of truth.** You only ever edit the Java pack. The Bedrock pack, the glyph pages, the
  item icons and the Geyser mappings are worked out from it on every build.
- **The same build, the same bytes.** Zips are sorted and stamped with one fixed time, so the same
  files always give the same SHA-1 and players never download a pack that did not change.
- **Publish, not copy.** `kiln publish` uploads both packs and points the index at them; the
  Velocity plugin, the Paper plugin and the Geyser extension pick them up from there.
- **Never stuck.** Every plugin keeps the last good copy of the index (and Geyser of every file),
  so packs still go out when the storage is down.
- **Storage is a choice.** A folder or any S3-compatible bucket (AWS, Cloudflare R2, MinIO) today,
  and a new kind is one class.
- **Plays well with others.** Kiln's Bedrock menus sit next to Geyser's own pack, and with
  Hyperion installed its models and Kiln's pack share one Java pack and load in the right order.
- **Checks before players do.** A missing texture, a glyph on one of Bedrock's own pages or a glyph
  too wide for a Bedrock cell is caught at build time, and a broken build is never published.

# 📦 Features

### 📦 Packs

- Sources are folders or zips, layered: a later source wins a file both have.
- Generate steps run your own scripts (rank tags, menu art) before every build.
- Versions count your git commits: every commit to main is a newer pack.
- A compat build without overlays, for clients that fail to load the full pack.
- One index for every project: a publish only changes its own entry and never deletes old files.

### 🔤 Glyphs

- Every bitmap glyph of the default font becomes a Bedrock glyph page (`font/glyph_E5.png`).
- Each page gets the smallest cell that fits its widest glyph, so a rank tag stays one character.
- Vertical placement tuned in game, with two settings to correct it after a Bedrock update.
- `kiln preview` draws every glyph as Java draws it next to its Bedrock cell.
- Every icon by name as `%kiln_icon_<id>%` through PlaceholderAPI, from `kiln-paper`.

### 🗡️ Items

- Item models (1.21.4 and later) and legacy `custom_model_data` overrides.
- Flat items get their icon; 3D models get Bedrock geometry, an attachable and an icon drawn the
  way Java's inventory draws a block.
- Held where the Java model's `display` block says: both hands, first and third person, the head.
- Geyser item mappings (format 2) written for you and registered by the Geyser extension.

### 🖼️ Menus

- A menu's Java background glyph is drawn behind the slots on Bedrock.
- Works with menus from any plugin: the Paper plugin marks titles on the way out, only for Bedrock
  players.
- One line per menu in `kiln.yml`; position, layer and title can be tuned without code.
- Placed on Bedrock's real slot positions, and `kiln preview` draws every menu over Bedrock's chest
  screen before anyone joins.

### 🔊 Sounds and HUD

- Custom sounds from `sounds.json` play on Bedrock under the same name.
- The sidebar's score numbers hidden on Bedrock when Java hides them.
- Glyph boss bars without the bar under them.

### 🚚 Sending

- `kiln-velocity` hands every player the pack of the server they are on, by each pack's `servers`.
- `kiln-paper` sends the pack on a server without a proxy.
- The same build is never sent twice; a new build replaces the old one, and a timed check finds a
  publish by itself.
- A client that cannot load the full pack gets the compat build.
- Bedrock players get the Bedrock pack from `kiln-geyser`, never the Java one.

### 🧊 Hyperion

- Optional: Hyperion's exported pack becomes the bottom layer of the Java pack.
- On Bedrock, Kiln's packs sit below Hyperion's model pack.
- A server without Hyperion leaves the setting out and nothing changes.

# 🗺️ Roadmap

- [x] Repository, build and CI
- [x] `kiln.yml`, sources and stable zips
- [x] Bedrock glyph pages
- [x] Publishing through storage providers, and the index
- [x] Geyser extension: Bedrock packs
- [x] Custom items and 3D models, Geyser item mappings
- [x] Menus on Bedrock and the Paper plugin
- [x] Java display transforms for 3D items
- [x] Scoreboard and boss bar styling
- [x] Sounds
- [x] Menu preview on Bedrock's real chest layout
- [x] Sending the Java pack from Velocity and from Paper
- [x] Running on live servers with Java and Bedrock players
- [x] Public release
- [ ] More Bedrock polish: 3D items in the hand, glyph boss bars

# 🚀 Getting started

```
java -jar kiln.jar init --id myserver     # a kiln.yml and an empty pack folder
java -jar kiln.jar build                  # both packs into build/kiln/
java -jar kiln.jar preview                # every glyph, Java next to Bedrock
java -jar kiln.jar publish                # upload, then update the index
```

To try it without a server's art, build the demo in [`examples/demo`](examples/demo): placeholder
art in the "missing texture" style with a flat item, a 3D item, a legacy item, a tag glyph, a sound
and a menu (`java -jar kiln.jar build -p examples/demo`).

Then point Kiln's plugins at the index: `kiln-velocity.jar` on the proxy sends the Java pack (or
`kiln-paper.jar` with `send.enabled` on a server without a proxy), `kiln-geyser.jar` in Geyser's
`extensions/` sends the Bedrock pack, and `kiln-paper.jar` on each server draws menus on Bedrock. The [wiki](wiki/Home.md) covers every command,
every `kiln.yml` key and each part in detail.

# 🖥️ Platforms

| Platform | Supported |
|---|---|
| [Paper](https://papermc.io/downloads/paper) | ✅ `kiln-paper` |
| [Folia](https://papermc.io/downloads/folia) | ✅ `kiln-paper` |
| [Canvas](https://canvasmc.io/) | ✅ `kiln-paper` |
| [Geyser](https://geysermc.org/) (standalone, Velocity, Paper) | ✅ `kiln-geyser` |
| [Velocity](https://papermc.io/downloads/velocity) 3.4 and 4.x | ✅ `kiln-velocity` |
| Spigot | ❌ `kiln-paper` uses Paper APIs |

# 🛠️ Building

[![](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/built-with/gradle_vector.svg)](https://gradle.org/)

Building needs Java 25; the Gradle toolchain downloads it when it is missing. The command line runs
on Java 25, the Geyser extension, the Paper plugin and the Velocity plugin on Java 21 and later.

```
./gradlew build
```

A tag `v*` attaches all four jars to a GitHub release.

| Module | What it is | Jar |
|---|---|---|
| `modules/core` | The engine: config, sources, both packs, items, menus, checks, storage, the index | |
| `modules/cli` | The `kiln` command | `modules/cli/build/libs/kiln.jar` |
| `modules/geyser` | The Geyser extension: Bedrock packs and custom items | `modules/geyser/build/libs/kiln-geyser.jar` |
| `modules/common` | What the server plugins share: the index, the pack cache | |
| `modules/paper` | The Paper plugin: sends the Java pack, marks menu titles for Bedrock players | `modules/paper/build/libs/kiln-paper.jar` |
| `modules/velocity` | The Velocity plugin: sends each player the pack of their server | `modules/velocity/build/libs/kiln-velocity.jar` |

# 🤝 Contributing

Issues and pull requests are welcome. For anything bigger than a small fix, open an issue first so
we can talk about the approach before you spend time on it. Code follows the same rules as the other
VertCode projects: `@NullMarked` on every type, `final` parameters, `this.` on members, real Javadoc
on public types, no `var`.

# 🙏 Credits

Kiln builds on [GeyserMC](https://geysermc.org/), whose own pack showed how a marker in a container
title can switch a Bedrock screen, and on the
[Bedrock Wiki](https://wiki.bedrock.dev/) and Mojang's
[bedrock-samples](https://github.com/Mojang/bedrock-samples) for how JSON UI and glyph pages work.
The offsets that hold 3D items in a Bedrock hand where Java holds them are the values the
[java2bedrock](https://github.com/Kas-tle/java2bedrock.sh) converter measured in game.

# 📄 License

Kiln is released under the [Mozilla Public License 2.0](LICENSE): use it on any server, inside open
or closed plugins, but changes to Kiln's own files are shared under the same license.

# 🤝 Contributing

Bug reports, ideas and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first,
and report security problems as described in [SECURITY.md](SECURITY.md).
