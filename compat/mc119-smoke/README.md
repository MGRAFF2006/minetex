# Minecraft 1.19 native-message fixture

The fixture uses the shared harness, native vertex collector, bounds and viewport guard. The late bridge reads original native components and every trimmed record in order, retains actual raw record objects and forwards integer message IDs when copying. The source fixture uses a real nonzero ID and independent source string.

Minecraft 1.19 GUI records do not store signature/tag attachments. This fixture does not prove GUI-attached signature preservation; Minecraft 1.19 network signatures are a separate capability. Newer default/header bridges retain the original signature identity/byte checks and forward actual tags. Target observers additionally check that rendering leaves the saved spacing option unchanged.

The focused fixture is a native ChatScreen subclass with custom rendering; it omits the server-backed editor/preview init, tick and resize lifecycle. Native instanceof focus and style lookup remain untouched. Hit testing queries the measured displayed equation center and checks native font/color/click/hover metadata, without executing clicks. Case-based actual native page queries cover saved spacing 0/0.5/1.0 before formulas, with formulas and after clear; setup writes are restored before drawing.

All three 1.19 modes passed these assertions, including native same-ID fresh
replacement and raw record/component/ID/time identity through rescale. Fresh
1.19.1 three-mode and 1.19.3 Fabric regressions exercised the header and default
signature bridges; all four captures match their frozen baselines. See the
[verification report](../evidence/1.19-verification.json).
