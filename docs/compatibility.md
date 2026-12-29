# Verified versions and limits

## Verified game versions

Each exact target below passed both distribution builds, the shared core tests,
both isolated vanilla client smoke flows and packaged-metadata checks.
Both screenshots per target matched byte-for-byte and were visually inspected.
Captures for 26.2 and older predate the fix that keeps thin strokes in tall
formulas, so they still show missing fraction bars. The
[26.4 record](../assets/26.4/README.md) lists what was rerun after that fix.

| Minecraft | Java | Fabric Loader | Forge | Client capture |
| --- | --- | --- | --- | --- |
| 26.4.1 | 25 | 0.20.1 | 68.0.2 | [Verified](../assets/chat-preview.png) |
| 26.4 | 25 | 0.20.1 | 67.0.8 | [Verified](../assets/26.4/26.4-chat.png) |
| 26.3 | 25 | 0.20.1 | 66.1.2 | [Verified](../assets/26.4/26.3-chat.png) |
| 26.2 | 25 | 0.20.1 | 65.1.5 | [Verified](../assets/backports/26.2-chat.png) |
| 26.1.2 | 25 | 0.20.1 | 64.1.5 | [Verified](../assets/backports/26.1.2-chat.png) |
| 26.1.1 | 25 | 0.20.1 | 63.0.2 | [Verified](../assets/backports/26.1.1-chat.png) |
| 26.1 | 25 | 0.20.1 | 62.0.9 | [Verified](../assets/backports/26.1-chat.png) |

Older verified targets and their client captures are listed in the
[legacy compatibility table](../compat/README.md). A target is added only after its
own build and client verification; sharing source does not establish support.

## Current scope and limits

- **Implemented:** received player, server and local system chat, including chat
  history rewrapping. Original message components and signatures remain intact.
  Builds for 26.3 and later also have bounded inline book/lectern reading and sign math as
  described in [books and signs](books-and-signs.md); older targets retain their existing chat scope.
- **Pending:** broader text surfaces.
  The local PDF reader (26.3 and later) is available from book/lectern screens; it does not
  replace their vanilla text. Editing fields keep source text. Tooltips, item names/lore, scoreboards,
  subtitles, titles and entity labels are later candidates.
- Compatibility is declared only for exact catalog targets. Snapshots,
  NeoForge, Bedrock, shader mods and alternate chat renderers are not claimed.
- Equations fit a 16-pixel text area. Chat uses at least 18-pixel rows once
  equations are present, preserving larger configured spacing; clearing chat
  restores vanilla spacing. Tall matrices can still be small, and there is no
  display-math layout yet. A formula is an indivisible wrapping unit, so very
  narrow chat can overflow.
- Delimiters must occur within one styled text run. A server splitting an
  equation across differently styled components leaves it as source text.
- Rendering is bounded to 512 source characters, 16 brace levels, 64 commands
  and a 1024 × 256 raster. Up to 256 distinct equations / 16 MiB of raster data
  are retained per chat session, with a separate 128-entry / 8 MiB renderer cache.
  At capacity, new equations stay as source; clearing chat with **F3+D** frees
  textures and resets the budget. Resource reloads do not discard chat equations.
