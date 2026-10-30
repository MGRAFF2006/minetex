# Pre-1.16 chat adapter prototype

This source family is prepared for Minecraft 1.15.2 and, with the `compat/mc1144`
overlay, 1.14.4. It has not been compiled or client-tested and is not a support
declaration. Build metadata must not advertise these targets until their actual
loader builds and client checks pass.

Unlike newer versions, these clients have one font per `Font` and no font field
in `Style`. The adapter redirects only `ChatComponent`'s font reads to a private
font that delegates ordinary glyphs to vanilla. Other interfaces retain the
native font. The argument passed to chat wrapping is a display copy; the raw
component retained in message history and chat logging is unchanged. Resolved
styles are copied before changing formula flags or hover text.

Formula glyphs use at most 256 BMP private-use characters and 16 MiB of raster
images. Every private-use character present in incoming raw text is reserved
before parsing. A later literal character that collides with an allocated
formula invalidates the allocation and triggers one guarded reflow after the
message has entered raw history. Reflow reserves all raw history first, then
allocates around its literal characters. If no safe character or capacity
remains, the original formula source is displayed. Reservations use a fixed
6,400-bit set and survive message deletion until chat is cleared.

Native font reloads release owned formula textures while retaining glyph codes.
Before drawing or mouse hit testing, chat reflows translated raw history and
refreshes the native font fallback. Textures are uploaded again only when drawn.
Clearing chat releases textures, reservations and both raster caches.

The official 1.15.2 and 1.14.4 mappings and extracted class bytecode confirm the
font constructors, char-based glyph API, component flattening, private message
insertion and raw-history reflow. Both chat renderers contain three integer
9-pixel row constants, mouse hit testing contains integer and double 9-pixel
constants, and pagination divides by 9. The adapter changes those to 18 while
formula entries exist and shifts the text baseline up by four pixels. No Mojang
classes, bytecode or decompiled sources are stored in this repository.

Required client checks include literal PUA before and after equation allocation,
all 6,400 PUA characters reserved, raw component/style identity, translated text,
font reloads, colours/click/hover metadata, narrow wrapping, scrolling, hit
testing, and clearing back to ordinary spacing. Forge 1.15.2 and 1.14.4 Mixin
bootstrapping also needs an actual loader check.
