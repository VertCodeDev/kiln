# HUD, scoreboard and boss bars

Most of the HUD reaches Bedrock by itself: Geyser carries titles, the action bar, boss bar names and
the sidebar, and glyphs in them are drawn from Kiln's glyph pages. Two things need the Bedrock pack:

```yaml
bedrock:
  hud:
    hide-sidebar-numbers: true     # Geyser shows the red score numbers even when Java hides them
    bossbars:
      - match: "\uE600"           # a boss bar whose name contains this text
        hide-bar: true             # show the name (a glyph) without the bar under it
        hide-name: false
```

- **Sidebar numbers.** Java servers hide the score numbers with a blank number format, which Geyser
  does not carry over. `hide-sidebar-numbers` hides them in the Bedrock sidebar.
- **Glyph boss bars.** A Java server often draws a HUD element as a glyph in a boss bar's name and
  hides the bar with its pack. On Bedrock, each `bossbars` entry hides the bar (and, if asked, the
  name) of every boss bar whose name contains `match`. Geyser passes the name through as it is, so no
  server plugin is needed.

The changes add to Bedrock's own HUD and scoreboard files instead of replacing them, and do not
touch what Geyser's own pack changes.
