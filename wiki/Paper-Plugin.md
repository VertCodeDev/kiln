# Paper plugin

Put `kiln-paper.jar` in `plugins/` next to PacketEvents (Floodgate is used when it is there to tell
Bedrock players apart). In `plugins/Kiln/config.yml`:

```yaml
index: "https://packs.example.com/kiln/packs.json"   # or a file path
pack: myserver
timeout-seconds: 15
```

`/kiln reload` reads the menus again after a publish. The plugin runs on Paper, Folia and Canvas and
needs Java 21 or later.
