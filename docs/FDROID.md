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
1. **Screenshots.** Both stores want them. Put 2 to 8 PNG or JPG files in `fastlane/metadata/android/en-US/images/phoneScreenshots/` (1.png, 2.png, ...). Use the Samples page or your own test stream. Do not use screenshots of real broadcasters' channels or logos.
2. **Publish the source**, push a tag `v2.2.3`, and keep `versionCode` and `versionName` in step with the tag.
3. **Contact email.** `contact_email` in `res/values/info.xml` is empty, so the About page shows none. Add one if you want it shown.
4. **APK size.** IzzyOnDroid uses about 30 MB per APK as a rule of thumb. The bundled FFmpeg decoder adds native code for every CPU type. If `app-release.apk` is larger, turn on R8 (`isMinifyEnabled = true`, keep rule in `docs/FFMPEG.md`) and test, or build per-ABI APKs.
5. **Check the FFmpeg and RTMP licences.** The decoder is GPL-3.0 and the app is GPL-3.0, which is compatible. Dolby and DTS patents are a separate question (see `docs/FFMPEG.md`). Not legal advice.

## IzzyOnDroid
- Request inclusion by opening an issue at https://gitlab.com/IzzyOnDroid/repo/-/issues with the repository link. Releases should be on GitHub Releases with a tag; IzzyOnDroid then picks up the signed APK.
- Their policy says apps containing LLM-generated code are rejected. Parts of this project were written with an AI assistant, so be open about that and check how they treat it before you apply.

## F-Droid
- Merge request to https://gitlab.com/fdroid/fdroiddata using `docs/fdroid/np.com.sunilpr.nil.yml` as the start.
- F-Droid builds from source on its own servers and signs with its own key unless reproducible builds are set up. People cannot update an F-Droid build over a Github build, or the reverse.
- The build uses Android Gradle Plugin 9.1 and compileSdk 37; check that their build servers have these, or the build will fail there.
- Anti-features: none known. The app connects only to addresses the user adds.

## Libraries that ship in the APK
| Library | Licence |
|---|---|
| Media3 (ExoPlayer, HLS, DASH, SmoothStreaming, RTSP, RTMP, UI) | Apache-2.0 |
| rtmp-client (Ant Media, pulled in by Media3 RTMP) | Apache-2.0, wraps librtmp (LGPL-2.1+) |
| Jellyfin Media3 FFmpeg decoder, with FFmpeg | GPL-3.0, FFmpeg LGPL-2.1+ / GPL-2.0+ |
| Jetpack Compose, Material 3, Navigation 3, Lifecycle, Activity, Core, Room, Paging, DataStore, WorkManager, CameraX | Apache-2.0 |
| Coil, OkHttp, Okio, ZXing, Kotlin, kotlinx.coroutines, kotlinx.serialization | Apache-2.0 |
