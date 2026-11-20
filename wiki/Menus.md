# Menus

On Java a menu's look is a big glyph in its title, pushed into place with space characters. Bedrock
draws titles as plain text, so Kiln does what Geyser itself does for 1 and 2 row chests:

1. `kiln-paper` puts an invisible marker made of colour codes (`§w§y§0§0§r`) in front of the title
   of every menu that opens for a Bedrock player, and takes out the space characters and menu art,
   which mean nothing there. It works on the packet, so menus from any plugin work.
2. The Bedrock pack's `ui/chest_screen.json` draws the menu's background behind the slots whenever
   the title carries that marker.

```yaml
menus:
  shop:
    match: "\uE101"           # text in the Java title that marks this menu, usually its glyph
    # background: assets/myserver/textures/menu/shop.png   # default: the glyph's own art
    # offset: [0, 0]           # from the screen's top left; default where Java draws the glyph
    # hide-title: false        # hide the title text over this menu
    # layer: 0
```

The order of `menus:` decides each menu's marker, so add new menus at the end. Placement is tuned
by eye on a Bedrock client: `kiln build` says where it put each background, and `offset` moves it.
The backgrounds go into `chest_panel`, one level below the keys Geyser's own pack changes, so the
two packs work side by side.
