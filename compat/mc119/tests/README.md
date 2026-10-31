# Minecraft 1.19 spacing handler probe

```sh
python3 compat/mc119/tests/test-spacing.py --repo . --java-home "$JAVA17_HOME"
```

This small offline probe compiles the actual production mixin with Java 17
stubs, then reflectively invokes its private option-read, pagination and clear
handlers. Reflection belongs only to the probe; the production adapter uses
ordinary Mixin injection.

The page expectations come from independently audited native budgets: saved
spacing `0`, `0.5` and `1` have original page/height pairs `20/180`, `14/126` and
`11/100`. Equation pages must become `10`, `10` and `11` respectively. The last
case already has 18 px rows and must not have its native budget reduced again.
Plain chat and clearing retain the original budgets and option identity/value;
render/style reads use an alternate value only when required. Runtime annotation
checks restrict that redirect to the explicit draw and style-hit-test methods,
leaving the native height getter untouched.

The stubs do not prove Mixin weaving, mapped invocation counts, actual game
pagination, hit testing or rendered geometry. Those remain separate exact-target
bytecode and client gates.

The production ID-preservation redirect and its private native shadow are
compiled as part of the actual mixin but not invoked here. This probe makes no
claim about native same-ID replacement or rescale behavior.
