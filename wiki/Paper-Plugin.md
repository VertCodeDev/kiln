# Paper plugin

`kiln-paper` does three things on a Paper, Folia or Canvas server:

- **Sends the Java pack** from the index to every player, for a server without a proxy. Behind
  Velocity, leave this off and let [`kiln-velocity`](Velocity-Plugin.md) send it.
- **Marks menu titles** for Bedrock players, so the Bedrock pack draws menu backgrounds (see
  [Menus](Menus.md)).
- **Offers the pack's icons** as `%kiln_icon_<id>%` through PlaceholderAPI, when it is installed.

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
  push:
    players: 5           # a new build goes out to this many players at a time
    every-seconds: 1     # this far apart; 0 sends it to everyone at once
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
- A new build, from a timed check, `/kiln reload` or `/kiln push`, goes out a few players at a
  time (`send.push`), so the clients do not all reload their resources in the same moment.
- `/kiln reload` and the timed check run off the server's threads. The index is downloaded once
  per read; the menus and icons only when their entry in the index changed. A check that finds
  the same index does nothing else and logs nothing.
- With `required` on, a player who declines the pack or cannot download it is kicked with the
  `declined` or `failed` message.
- The last good index is kept in `index-cache.json`, so the server still sends a pack when it
  starts while the storage is down.

## Icons

Every build writes `icons.json`: each bitmap glyph of the default font, named after its texture
(`font/icons/coin.png` is `coin`; a texture with several glyphs gives `name_1`, `name_2`...).
With PlaceholderAPI installed, `%kiln_icon_coin%` is that glyph in any plugin that reads
placeholders: a scoreboard, a tab list, chat formats, holograms.

```yaml
icons:
  placeholder: kiln     # %kiln_icon_<id>%
  fallback: ""          # what a player who cannot see the icon gets
```

A Bedrock player gets the fallback for an icon only Java draws (menu art, banners). When this
server sends the pack, a player whose client has not loaded it gets the fallback too.
`/kiln reload` reads the icons again.

## Commands

| Command | What it does |
|---|---|
| `/kiln` | List the commands |
| `/kiln info` | The pack this server sends: its version and hash, where it is downloaded from, whether it is required, when the index was last read, and how many menus and icons were loaded |
| `/kiln players` | Everybody online, sorted: has the pack, on an older build, still loading, without the pack, Bedrock |
| `/kiln player <player>` | One player's pack: what their client last said (looking at the prompt, downloading, has it, declined it, could not download or load it), which build, since when, and how to fix it |
| `/kiln push` | Offer the current build to everyone online who is behind |
| `/kiln push <player>` | Offer the pack to one player again from the start, whatever their client said before |
| `/kiln reload` | Read `config.yml`, the index and the menus again |

All of them need `kiln.admin`. `/kiln list` and `/kiln check <player>` are other names for
`/kiln players` and `/kiln player`.

What a player's client said is remembered for their session only, so a player who just joined
reads as "not offered yet" until the prompt goes out.

The commands are built on [Cloud](https://github.com/Incendo/cloud), which ships inside the jar
under Kiln's own package, so it never meets another plugin's copy. The plugin needs Java 21 or later. The plugin needs Java 21 or later.
