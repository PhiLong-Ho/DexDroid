# DexDroid 0.21.0 hardware verification

The Child blocker passed on the repaired APK on a Black Shark 4 running Android 11
with a 1920 × 1200 USB-C monitor and Shizuku. The remaining app received one
complete native tap at the expected coordinates. The original phone task stayed visible.
The same run checked expiry, cancellation before and during native readiness,
independent queued taps, and CANCEL delivery for an admitted contact with
UP queued or already in transit to the helper.

- Final hidden launch app SHA-256 `5be2346b63c03992a334216cc804d2e9b378d833a080e1d69681e8db1c2b91e3`
  and companion SHA-256 `9ef9c56ee03143f0705ecd976f970d77630cda59647a7218f65d93d9bee55df1`.
- Scrolling owner app SHA-256 `e2f2277c3a64e512aeae2fc58adc19ee95fa09321bcf2badf87333c668b87fb1`
  and companion SHA-256 `a3867783d83539901a32bfe414be40ef68e0b43e414c507ba2b7e55f7fbd86d4`.
- Single and Split UI app SHA-256 `fde60bfd50847b9841734b7a2c6f476a4064d589869d2ab2e4625ce534b74793`
  and companion SHA-256 `3d413f1cc1eded5d761f81d110b9bc6a06498e8a079e067160a7efd61353e8e0`.
- Continuation repair app SHA-256 `0e055cb44362b6a5863ba7ba9467b97f04d31d36af63b83832104926b37b75ba`
  and companion SHA-256 `903a803df82a79c5933f37792aed3fb16f94f08c7f668fac1d0d1ab280fc0a60`.
- Exact-window first build app SHA-256 `5fd42b9b3ae935e4406fc6133c8426f29453ab60c7ad181a8473c8f6efb737b2`
  and companion SHA-256 `3ce1f8015db3331333918a06c097d7764313685b4dd191e494fadf25c3da90ad`.
- First repair app SHA-256 `60bbebfbfd322c73106b8ef0c98a77b7c274224eca5027f7c7c9305536d95210`
  and companion SHA-256 `7bcca1ca858f1fd9311cd91227934297668fbcb2ee07f526ef829651e4ef0848`.
- Earlier APKs app SHA-256 `6b38922e64be766c2aea2f416d87302333f66728ce696334d0e38dacacc01fd2`
  and companion SHA-256 `ba5df9875455a187116c3320258e6cac4806ab011b310e91e04f598cc5393ee6`.

| Suite | APK pair | Run ID (UTC) | Assertions | Duration (s) |
| --- | --- | --- | ---: | ---: |
| input | Continuation repair | `20261209T125639.927638Z` | 308 | 64.8 |
| ui | Single and Split UI | `20261209T140547.098125Z` | 559 | 46.8 |
| monitor | Single and Split UI | `20261209T140635.853264Z` | 3234 | 156.3 |
| keyboard | First repair | `20261209T115713.296188Z` | 2405 | 88.6 |
| idle | First repair | `20261209T115843.606174Z` | 709 | 49.4 |
| icon | Earlier APKs | `20261208T180018.801074Z` | 29 | 2.4 |
| profiles | Earlier APKs | `20261208T180022.451908Z` | 208 | 35.5 |
| child | Single and Split UI | `20261209T140914.020211Z` | 374 | 31.6 |
| catalog | Earlier APKs | `20261208T180309.648783Z` | 134 | 13.5 |
| protected | First repair | `20261209T115934.680547Z` | 177 | 51.1 |
| split | Final hidden launch | `20261209T144014.649151Z` | 3203 | 320.2 |
| workspace | Earlier APKs | `20261208T180933.569915Z` | 558 | 85.4 |
| debugging | Earlier APKs | `20261208T181100.436222Z` | 222 | 27.7 |

## Scope and remaining gaps

- Native Chrome Stop passed on the continuation build outside instrumentation in `20261209T125746.041586Z-chrome-stop`.
- Split passed on the final pair with the hidden reveal owner rejection and Scrolling
  selection round trip. The hidden launch issued no native start after owner departure.
  Returning to the original pane kept the old Scrolling editor retired, and reopening
  restored its own profile edits.
- Phone UI, Monitor and Child passed on the preceding UI pair. The later changes are
  scoped to Split Scrolling editor ownership and Split hidden launch ownership. Single
  mode, shared menu styling, and the native touch admission and dispatch paths are unchanged.
  Other rows retain separately scoped earlier APK identities.
- Final host quality, release Kotlin compilation, tooling, documentation and coverage passed. The
  Windows tooling suite skipped one symlink case because its test account lacks that privilege.
- Android 16 emulator delayed Stop was unverified on the earlier smoke after a Settings
  swipe timeout. Android 11 touch admission has a platform-specific test scope.
- The [change record](../../../docs/changes/release-0.21.0.md) records old Child failures,
  the controlled comparisons, the repair and the measured touch samples.
- The [archive descriptor](archive.json) identifies the verified private ZIP for these runs.
- The Gradle 8.14.8 follow-up rebuilt identical debug app and companion payloads.
  The complete default-signed APK hashes match the files from before device-test
  signing. The new host checks and comparison are retained separately.
  No new hardware check was run for the build-tool patch. [Wrapper host archive](gradle/archive.json)
