# Menus

On Java a menu's look is a big glyph in its title, pushed into place with space characters. Bedrock
draws titles as plain text, so Kiln does what Geyser itself does for 1 and 2 row chests:

1. `kiln-paper` puts an invisible marker made of colour codes (`§w§y` and eight `§w`/`§y` codes
   for the menu's number, then `§r`) in front of the title
   of every menu that opens for a Bedrock player, and takes out the space characters and menu art,
   which mean nothing there. It works on the packet, so menus from any plugin work.
2. The Bedrock pack's `ui/chest_screen.json` draws the menu's background behind the slots whenever
   the title carries that marker. The marker uses only codes neither game knows: Geyser puts a reset
   before a colour code that follows another, which cut the old hex-digit markers in two.

```yaml
menus:
  shop:
    match: "\uE101"           # text in the Java title that marks this menu, usually its glyph
    # background: assets/myserver/textures/menu/shop.png   # default: the glyph's own art
    # offset: [0, 0]           # from the screen's top left; default where Java draws the glyph
    # hide-title: false        # hide the title text over this menu
    # layer: 0
```

The order of `menus:` decides each menu's marker, so add new menus at the end.

## Placement

Without an `offset`, the background starts at the screen's left edge, at the height Java draws the
glyph, moved down 3 pixels: Bedrock's chest grid sits 4 pixels lower than Java's, its inventory 3
and its hotbar 2 (read from Bedrock's own `chest_screen.json` and `ui_common.json`), so 3 lines every
slot up within a pixel.

`kiln preview` draws each menu's background over Bedrock's chest screen at its real size, with the
slots where Bedrock puts them, into `build/kiln/menus/<id>.png`. Check it there, set `offset` if the
art is drawn for different slots, and confirm on a Bedrock client.
The backgrounds go into `chest_panel`, one level below the keys Geyser's own pack changes, so the
two packs work side by side.
