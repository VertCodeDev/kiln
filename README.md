# Kiln

One `kiln.yml` in, a Java resource pack, a Bedrock resource pack and the files Geyser needs out.
Kiln builds both packs from the same sources, checks them, and publishes them to whatever storage
you use, with one index file that proxies and Geyser read to find which server wears which pack.

Private for now. Nothing in this repository is about one server: every server keeps its own art,
`kiln.yml` and keys in its own repository.

## What it does today

| | |
|---|---|
| **Java pack** | Merges the sources (a later one wins a path both have), fills `{{VERSION}}` into `pack.mcmeta`, and zips it so the same files always give the same SHA-1. |
| **Compat pack** | Optionally the same pack without overlays, for clients that fail to load the full one. |
| **Bedrock pack** | A manifest with ids that stay the same for every build, the pack icon, and every glyph of the default font turned into Bedrock glyph pages (`font/glyph_E5.png`). |
| **Checks** | Missing textures, a glyph drawn twice, glyphs on the pages Bedrock uses for its own icons, art too wide for a Bedrock cell, providers that only work on Java. |
| **Publish** | Uploads both packs, then updates the index. Storage is a provider: a folder or any S3-compatible bucket today, more by adding one class. |
| **Geyser** | The `kiln-geyser` extension reads the index, downloads the Bedrock packs, checks them and hands them to Geyser. No pack is copied into Geyser by hand. |
| **Hyperion** | Optional. Its exported pack becomes the bottom layer of the Java pack, and on Bedrock Kiln's packs sit below Hyperion's model pack. A server without Hyperion leaves it out. |

Coming next: custom items and models on Bedrock (Geyser item mappings), and Bedrock menus that look
like the Java ones.

## Geyser

Put `kiln-geyser.jar` in Geyser's `extensions/` folder and start Geyser once. Then set the index in
`extensions/kiln/config.yml` and run `/geyser reload`:

```yaml
index: "https://packs.example.com/kiln/packs.json"   # or a file path
packs: [myserver]          # empty: every pack in the index with a Bedrock pack
priority: auto             # low when Hyperion's extension is installed, otherwise normal
timeout-seconds: 15
```

Each Bedrock pack is downloaded once, checked against the SHA-1 in the index and kept in
`extensions/kiln/cache/`. If the storage cannot be reached, Geyser starts with the copy from the last
start. Geyser hands Bedrock players their packs when they join, so list every pack the servers
behind that Geyser use; a new publish reaches Bedrock players after `/geyser reload`.

## Commands

```
kiln init --id <id>        a kiln.yml and an empty pack folder
kiln build                 the generate steps, then both packs into build/kiln/
kiln check                 build without generating and list every problem, notes included
kiln preview               every glyph as Java draws it next to its Bedrock cell, in build/kiln/preview.png
kiln publish [--dry-run]   build, upload both packs, update the index
```

Every command takes `-p <folder>` for a project that is not the current folder.

Run it with `java -jar kiln.jar <command>` (Java 25). Build the jar with `./gradlew :kiln-cli:jar`;
it lands in `kiln-cli/build/libs/kiln.jar`. A tag `v*` attaches it to a GitHub release.

## kiln.yml

```yaml
pack:
  id: myserver               # lower case, used in file names and the index
  name: My Server            # what Bedrock shows as the pack's name
  description: "My Server"
  version: auto              # 1.0.<commits> from git, or a fixed 1.4.0

sources:                     # folders or zips; a later one wins a path both have
  - ../shared/pack
  - pack

generate:                    # commands that write pack files before a build
  - name: rank tags
    run: [python3, scripts/generate_rank_tags.py]
    in: .                    # the folder it runs in, default the project

java:
  pack-format: 75            # only used when no source has its own pack.mcmeta
  min-format: 34
  max-format: 99

bedrock:
  enabled: true
  min-engine-version: [1, 21, 80]
  glyphs:
    small-nudge: -3          # pixels down (negative: up) for icon pages, tuned in game
    large-nudge: 1           # the same for pages of wide art such as rank tags
    max-cell: 128

integrations:
  hyperion:                  # leave out on a server without Hyperion
    from: ../server/plugins/Hyperion/hyperion-pack.zip

publish:
  index: packs/packs.json    # every pack file goes in this folder, under <id>/
  servers: ["lobby", "survival*"]
  compat: false
  storage:
    type: s3                 # or local
    endpoint: https://<account>.r2.cloudflarestorage.com
    bucket: my-packs         # or endpoint-env / bucket-env to read them from the environment
    region: auto
    access-key-env: KILN_S3_ACCESS_KEY
    secret-key-env: KILN_S3_SECRET_KEY
```

### Storage providers

| `type` | Options | For |
|---|---|---|
| `local` | `folder` | A folder: a server's plugin folder, a web server's root, a test |
| `s3` | `endpoint` or `endpoint-env`, `bucket` or `bucket-env`, `region`, `access-key-env`, `secret-key-env` | AWS S3, Cloudflare R2, MinIO, Backblaze B2 |

A new kind is one class implementing `StorageProvider`: add it to `StorageProviders`, or ship it in
a jar with `META-INF/services/dev.vertcode.kiln.storage.StorageProvider`.

## The index

```json
{
  "schema": 2,
  "packs": {
    "myserver": {
      "servers": ["lobby", "survival*"],
      "version": "1.0.14",
      "java":    { "file": "myserver/myserver-1.0.14-a1b2c3d.zip", "sha1": "..." },
      "bedrock": { "file": "myserver/myserver-1.0.14-a1b2c3d.mcpack", "sha1": "...", "uuid": "..." }
    }
  }
}
```

Files are relative to the index. A publish replaces only its own entries, so several projects can
share one index, and old files are never deleted, so a proxy that read the old index still finds
its pack. A schema 1 index (one `file` and `sha1` per pack) is read and rewritten as schema 2.

## How Bedrock glyphs are placed

A Bedrock glyph page is a 16 by 16 grid; a glyph is drawn at the pixel size of its cell, and its
width on the line comes from its opaque pixels. So each page gets the smallest cell that fits its
largest glyph at Java's size, and a wide rank tag stays one character, as on Java. Small cells are
drawn from the bottom and large ones around the middle of the line; the two nudges correct the rest
and were tuned in game on Bedrock 26.40. Pages E0 and E1 hold Bedrock's own button icons, so a glyph
there is a warning.

## Layout

| Module | |
|---|---|
| `kiln-core` | The engine: config, sources, both pack builders, checks, storage providers, the index. No command line, so a Gradle plugin or a server plugin can use it. |
| `kiln-cli` | The `kiln` command. |
| `kiln-geyser` | The Geyser extension. |

Code follows the same rules as the other VertCode projects: Java 25, `@NullMarked` on every type,
`final` parameters, `this.` on members, real Javadoc on public types, no `var`.
