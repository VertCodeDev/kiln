# The index

```json
{
  "schema": 2,
  "packs": {
    "myserver": {
      "servers": ["lobby", "survival*"],
      "version": "1.0.14",
      "java":    { "file": "myserver/myserver-1.0.14-a1b2c3d.zip", "sha1": "..." },
      "bedrock": { "file": "myserver/myserver-1.0.14-a1b2c3d.mcpack", "sha1": "...", "uuid": "..." },
      "geyser":  { "file": "myserver/myserver-1.0.14-a1b2c3d.geyser.json", "sha1": "..." },
      "menus":   { "file": "myserver/myserver-1.0.14-a1b2c3d.menus.json", "sha1": "..." },
      "icons":   { "file": "myserver/myserver-1.0.14-a1b2c3d.icons.json", "sha1": "..." }
    }
  }
}
```

Files are relative to the index. A publish replaces only its own entries, so several projects can
share one index, and old files are never deleted, so a proxy that read the old index still finds
its pack. A schema 1 index (one `file` and `sha1` per pack) is read and rewritten as schema 2.
