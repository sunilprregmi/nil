# F-Droid and IzzyOnDroid checklist

Rules checked against https://f-droid.org/en/docs/Inclusion_Policy/ and https://izzyondroid.org/docs/general/AppInclusionPolicy/ (December 2026). Re-read them before you apply; they change.

## Done in the project
| Requirement | Where |
|---|---|
| Free software licence, full text in the repo | `LICENSE` (GPL-3.0), in-app Licence page, `app/src/main/assets/gpl-3.0.txt` |
| Public source, README with a description | `README.md`; repo https://github.com/sunilprregmi/nil |
| Fastlane metadata: title, short and full description, icon, feature graphic, changelog per versionCode | `fastlane/metadata/android/en-US/` |
| No Google dependency-info blob in the APK | `dependenciesInfo { includeInApk = false }` in `app/build.gradle.kts` |
| Cleartext http declared in a network security config, not with `usesCleartextTraffic` | `res/xml/network_security_config.xml` |
| No ads, analytics, tracker or Play Services libraries | see the list below |
| Privacy policy in the app and in the repo | Welcome page, Settings, About, `docs/PRIVACY.md` |
| Usage policy accepted on first run | `ui/onboarding/OnboardingScreen.kt` |
| Licences and source links for every library | Settings, About, Open source libraries (`ui/settings/Credits.kt`, checked by `CreditsTest`) |
| Release signed with your own key, not debuggable | `docs/RELEASE.md` |
| Libraries from Maven Central or Google Maven only | `gradle/libs.versions.toml` |

## Still yours to do
1. **Screenshots.** Done: `fastlane/metadata/android/en-US/images/phoneScreenshots/` (made with public test streams).
2. **Publish the source**, push a tag, and keep `versionCode` and `versionName` in step with the tag. Done for v2.2.4.
3. **Contact email.** `contact_email` in `res/values/info.xml` is empty, so the About page shows none. Add one if you want it shown.
4. **APK size.** IzzyOnDroid uses about 30 MB per APK as a rule of thumb. The bundled FFmpeg decoder adds native code for every CPU type. If `app-release.apk` is larger, turn on R8 (`isMinifyEnabled = true`, keep rule in `docs/FFMPEG.md`) and test, or build per-ABI APKs.
5. **Check the FFmpeg and RTMP licences.** The decoder is GPL-3.0 and the app is GPL-3.0, which is compatible. Dolby and DTS patents are a separate question (see `docs/FFMPEG.md`). Not legal advice.

## IzzyOnDroid
- Request inclusion by opening an issue at https://gitlab.com/IzzyOnDroid/repo/-/issues with the repository link. Releases should be on GitHub Releases with a tag; IzzyOnDroid then picks up the signed APK.
- Their policy says apps containing LLM-generated code are rejected. Parts of this project were written with an AI assistant, so be open about that and check how they treat it before you apply.

## F-Droid
- Merge request: https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60747, metadata in `docs/fdroid/np.com.sunilpr.nil.yml`. The pipeline passes.
- F-Droid builds from source on its own servers (Debian, JDK 21, Gradle from `gradle-wrapper.properties`) and signs with its own key. People cannot update an F-Droid build over a GitHub build, or the reverse.
- Build rules learned from the pipeline:
  - The scanner rejects the Gradle foojay toolchain resolver, so `settings.gradle.kts` must not use it.
  - Do not set `jvmToolchain(...)`: the server has only JDK 21 and cannot download another one. Java and Kotlin output stays at 17 through `compileOptions`.
  - `commit:` must be the full hash, and `output:` is relative to `subdir`.
  - `rewritemeta` wants the keys in a fixed order and a newline at the end of the file (LF, no BOM).
- Anti-features: none known. The app connects only to addresses the user adds.
- Parts of this project were written with an AI assistant. F-Droid's interim generative AI policy allows this if a human reviews and tests the result.
- For a new release: bump `versionCode` and `versionName`, add `changelogs/<versionCode>.txt`, push the tag. `AutoUpdateMode: Version` picks up new tags by itself.

## Libraries that ship in the APK
| Library | Licence |
|---|---|
| Media3 (ExoPlayer, HLS, DASH, SmoothStreaming, RTSP, RTMP, UI) | Apache-2.0 |
| rtmp-client (Ant Media, pulled in by Media3 RTMP) | Apache-2.0, wraps librtmp (LGPL-2.1+) |
| Jellyfin Media3 FFmpeg decoder, with FFmpeg | GPL-3.0, FFmpeg LGPL-2.1+ / GPL-2.0+ |
| Jetpack Compose, Material 3, Navigation 3, Lifecycle, Activity, Core, Room, Paging, DataStore, WorkManager, CameraX | Apache-2.0 |
| Coil, OkHttp, Okio, ZXing, Kotlin, kotlinx.coroutines, kotlinx.serialization | Apache-2.0 |
