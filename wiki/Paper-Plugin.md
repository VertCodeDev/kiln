# Paper plugin

`kiln-paper` does two things on a Paper, Folia or Canvas server:

- **Sends the Java pack** from the index to every player, for a server without a proxy. Behind
  Velocity, leave this off and let [`kiln-velocity`](Velocity-Plugin.md) send it.
- **Marks menu titles** for Bedrock players, so the Bedrock pack draws menu backgrounds (see
  [Menus](Menus.md)).

Put `kiln-paper.jar` in `plugins/` next to PacketEvents (Floodgate is used when it is there to tell
Bedrock players apart). In `plugins/Kiln/config.yml`:

```yaml
index: "https://packs.example.com/kiln/packs.json"   # or a file path
pack: myserver
timeout-seconds: 15

send:
  enabled: true          # false behind a proxy that sends packs
  required: false        # kick players who decline or cannot download it
  delay-seconds: 3       # after a join, so the screen is not lost under "Loading terrain"
  check-minutes: 5       # look for a new publish this often, 0 = only on /kiln reload
  push-on-change: true   # offer a new build to everyone online as soon as it is found
  messages:              # MiniMessage
    prompt: "..."
    declined: "..."
    failed: "..."
```

## Sending the pack

- The pack goes out a few seconds after a join, under an id that follows its hash, next to any
  other plugin's pack and never in place of it.
- A client that already has this build is not sent it again. A new build replaces the old one.
- A client that downloads the pack but cannot load it gets the `<id>-compat` build instead, when
  the index has one (`publish.compat: true` in `kiln.yml`).
- Bedrock players are never offered the Java pack.
- With `required` on, a player who declines the pack or cannot download it is kicked with the
  `declined` or `failed` message.
- The last good index is kept in `index-cache.json`, so the server still sends a pack when it
  starts while the storage is down.

## Commands

| Command | What it does |
|---|---|
| `/kiln reload` | Read `config.yml`, the index and the menus again |
| `/kiln push` | Offer the current build to everyone online who is behind |

Both need `kiln.admin`. The plugin needs Java 21 or later.
