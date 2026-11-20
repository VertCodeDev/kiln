# Configuration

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

## Storage providers

| `type` | Options | For |
|---|---|---|
| `local` | `folder` | A folder: a server's plugin folder, a web server's root, a test |
| `s3` | `endpoint` or `endpoint-env`, `bucket` or `bucket-env`, `region`, `access-key-env`, `secret-key-env` | AWS S3, Cloudflare R2, MinIO, Backblaze B2 |

A new kind is one class implementing `StorageProvider`: add it to `StorageProviders`, or ship it in
a jar with `META-INF/services/dev.vertcode.kiln.storage.StorageProvider`.

## Items and menus

`bedrock.items` (which Java item custom models ride on) is on [Custom items](Custom-Items.md), and
`menus:` is on [Menus](Menus.md).
