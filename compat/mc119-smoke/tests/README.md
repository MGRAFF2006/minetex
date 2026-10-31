# Native-message bridge probe

Run with an existing Java 17 JDK; no game, Gradle or downloads are used:

```sh
python3 compat/mc119-smoke/tests/test-messages.py --repo . --java-home "$JAVA17_HOME"
```

The probe compiles each actual default, header-signature and Minecraft 1.19
`SmokeMessages` implementation with its actual accessor declaration and small
native-type stubs. It checks original component identity, all trimmed rows and
their order, native raw-list snapshots, exact source strings, metadata mutation
rejection, and copying the supplied signature/tag or integer ID rather than fresh
fixture defaults. The header stub exposes only `headerSignature`; the default
stub exposes only `signature`. The 1.19 stub exposes neither later signature nor
tag attachment APIs. Its ID-bearing native insertion method is private; the
stub implements the actual accessor's invoker declaration by delegating to that
private method. Normal source insertion and arbitrary-ID copying exercise the
bridge's forwarding through that boundary. This does not validate Mixin's
generated invoker or its runtime mapping.

The additional `checkNativeIdRefresh` runtime fixture method is compiled but
never called by this probe. Its constructor, rescale and display API stubs throw
if accidentally exercised; no offline result claims native fresh-ID replacement
or refresh correctness. Those checks run in the actual game clients.

This is an offline helper contract probe. It does not prove generic game types,
Mixin weaving, remapping, startup or client rendering. The exact target clients
and affected-family regressions remain separate acceptance gates.
