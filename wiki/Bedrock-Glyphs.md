# How Bedrock glyphs are placed

A Bedrock glyph page is a 16 by 16 grid; a glyph is drawn at the pixel size of its cell, and its
width on the line comes from its opaque pixels. So each page gets the smallest cell that fits its
largest glyph at Java's size, and a wide rank tag stays one character, as on Java. Small cells are
drawn from the bottom and large ones around the middle of the line; the two nudges correct the rest
and were tuned in game on Bedrock 26.40. Pages E0 and E1 hold Bedrock's own button icons, so a glyph
there is a warning.
