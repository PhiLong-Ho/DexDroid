# Android 16 rotation recheck

On the Xiaomi 14 with HDMI connected, the installed debug APK matched the
[previous physical Split verification](../0.21.0-rotation-hold/summary.md),
SHA-256 `7bef7f068a8029e85ea2cdfc3aeebc10fce1af1afbb01eebddc8d0c26f0bce94`.
The original DexDroid process was still running and the crash buffer contained
the same three entries from before the fix. The phone had an occupied Single
workspace. The phone Apps picker was dismissed after the check.

The Android 16/API 36 emulator ran the corresponding debug-signed APK,
SHA-256 `0317d75bd0fc4e174b57d90a5b1d8a37b8d42e7c373b10e14ff516738823f49b`.
A native touchscreen hold on the synthetic app row opened the Single launch
orientation chooser. The four radio choices appeared, with Landscape 0°
selected. The controller PID was 4325 before and after the hold, and there
were no DexDroid entries in the emulator crash buffer.

A fresh physical hold and the emulator Shizuku startup were blocked by WezTerm
Agent Dashboard gates D38 and D39. This recheck supplies no new Split or native
app rotation result. The emulator started for the recheck has the debug app and
companion installed. The [private archive descriptor](archive.json) identifies
the local evidence and hash.

A subsequent [physical Split retest](physical-retest/summary.md) exercised
independent live rotation on both Xiaomi panes with the same fixed build.
