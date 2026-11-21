# Velocity plugin

`kiln-velocity` reads the index and hands every player the Java pack of the server they are on.
Which server wears which pack comes from each pack's `publish.servers` in its `kiln.yml`, so a new
server or pack needs a publish, not a proxy config edit.

Put `kiln-velocity.jar` in the proxy's `plugins/`. It runs on Velocity 3.4 (Java 21) and 4.x
(Java 25). Floodgate on the proxy is used when it is there to tell Bedrock players apart. In
`plugins/kiln/config.yml`:

```yaml
index: "https://packs.example.com/kiln/packs.json"
timeout-seconds: 10
required: true           # kick players who decline or cannot download the pack
offer:
  delay-seconds: 3       # after a player lands on a server
  retry-seconds: 15      # an offer with no answer at all is sent again after this
  retries: 3
check-minutes: 5         # look for a new publish this often, 0 = only on /vkiln reload
push-on-change: false    # offer a new build to everyone online as soon as it is found
pack-command: true       # /pack full and /pack compat
debug: false
messages: { ... }        # MiniMessage
```

On the Paper servers behind it, leave `send.enabled` off in `kiln-paper`.

## How packs are handed out

- A server's pack is found by its exact name first, then the longest matching `prefix*`, then `*`.
- Moving between two servers with the same build sends nothing. Moving to a server with another
  pack takes the old one off first; moving to a server with no pack takes it off.
- A pack the client is still downloading counts as on, so passing through a lobby never leaves a
  client with two packs.
- The pack is offered a few seconds after the client finished joining, when its world is up, and
  sent again when the client never answered at all.
- A client that cannot load the full pack gets the `<id>-compat` build for the rest of its session.
  Players can pick with `/pack full` and `/pack compat`.
- Bedrock players are never offered a Java pack.
- The last good index is kept in `index-cache.json`.

## Commands

| Command | What it does |
|---|---|
| `/vkiln` | Every pack, its servers, and the servers no pack covers |
| `/vkiln reload` | Read `config.yml` and the index again |
| `/vkiln push` | Offer the current build to everyone online who is behind |
| `/pack [full\|compat]` | A player picks the full or the compat build |

`/vkiln` needs `kiln.admin`.
