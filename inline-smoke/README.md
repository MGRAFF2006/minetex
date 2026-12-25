# Inline book client fixture

This development fixture targets Minecraft 26.3, 26.4 and 26.4.1. It is excluded from
normal artifacts and uses isolated `run/inline-smoke-<minecraft>` directories and a
disposable X server with installed llvmpipe software rendering. The actual game
backend and driver are recorded for each loader; a Vulkan fallback is not an
OpenGL verification claim.

Run `scripts/verify-inline-books.sh 26.3` in an authorized build environment
with the existing JDK, Gradle/game caches, Xvfb, and Mesa installed. It does not
install tooling. `MINETEX_INLINE_LOADERS=fabric` or `forge` selects one serial
client instead of the default Fabric then Forge pair.

The fixture waits for the natural title screen, creates an integrated test
world, and records the real `BookViewScreen` text visitor. Assertions check
prepared glyph bounds, wrapping, plain 9 px rows, formula ink, source retention,
styles and actual clicks/page buttons, GUI scale, alternate fonts, language and
resource reload, chat clearing, book registry exhaustion and close/reopen, raw
editor selection/copy/edit/save/sign, actual server source/title roundtrips,
actual hover tooltip extraction and capture, and the existing PDF library entry
and Back route.
It rejects a blank formula rectangle as a negative control for the ink check.
Oversized, malformed, unsupported and overwide math, and pages whose converted
layout would overflow, must retain vanilla raw layout. An explicit font-overhang
case has a 113 px advance but 115 px actual ink bounds; it must also fall back.
The fitting save/sign case separately requires positive formula conversion.

The lectern is an actual integrated-server block entity. Vanilla client world
interaction opens its synchronized menu; actual page buttons and a formula's
ChangePage action reach the server. The fixture changes server content while
the menu is open, takes the book into the server inventory, installs another
book, and reopens the lectern. Server work uses asynchronous bounded stages;
the render thread never waits synchronously for a server tick.

The empty lectern after Take Book gets a world capture before another book is
installed. A final disconnect checks the registry and retired resources are
empty before capturing the title screen. The high GUI-scale capture documents
vanilla controls below the viewport; it verifies bounded page content, not
navigation at every scale. Tutorial toasts can obscure the library's Refresh
button in integrated-world captures; this does not remove the widget.

Each distinct state gets a PNG in `build/inline-smoke/26.3`. Fresh PASS markers
and log entries are required, and normal production jars are checked for fixture
leakage. A successful run verifies these development clients; it does not
establish sign support, older-game support, or a separate installed-production
launcher path. Source readiness alone is not a passing client run.

`bash scripts/verify-book-texture-cache.sh` runs a separate title-screen stress
flow on both loaders. It opens and actually renders a book 128 times, closes it
between sessions, and traces the real texture-manager registrations. Vanilla's
render-type caches must see at most 64 book texture keys while all 128 font
identities remain distinct. It also fills the budget with unbaked entries,
requires them to retain their slots until frame retirement, and checks that
the slots become reusable afterward. Reports and fresh PASS markers go to
`build/book-texture-cache/26.3`. The ordinary integrated-world fixture remains
selected unless `MINETEX_INLINE_TEXTURE_STRESS=1` is explicitly set.
