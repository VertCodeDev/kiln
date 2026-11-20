# Sounds

Every custom sound event in a Java pack's `assets/<namespace>/sounds.json` (outside `minecraft`)
becomes a Bedrock sound under the same name, such as `myserver:ui.pop`. Geyser plays a sound it has
no mapping for under its Java name, with only `minecraft:` taken off, so the server keeps playing
`myserver:ui.pop` and Bedrock players hear it too.

- The `.ogg` files are copied to `sounds/kiln/<namespace>/`; Bedrock plays Ogg Vorbis like Java.
- `volume`, `pitch`, `weight` and `stream` carry over.
- A sound entry of `"type": "event"` (one event playing another) has no Bedrock equivalent and is
  left out, with a note.
- Vanilla events a pack replaces (`minecraft:...`) are left to Geyser, which maps them onto
  Bedrock's own sounds.

Switch it off with `bedrock.sounds: false`.
