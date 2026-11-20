# Geyser extension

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
