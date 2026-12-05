# Release

## Before the first release
1. Fill `source_url` and `contact_email` in `app/src/main/res/values/info.xml`.
2. Publish the source at that address (required by GPL-3.0).
3. Host `docs/PRIVACY.md` at a public web address (add your email) for Play Console.
4. Check the Dolby/DTS patent question in `docs/FFMPEG.md`.

## Signing key (once)
```powershell
keytool -genkeypair -v -keystore $HOME\nilplayer-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```
Create `keystore.properties` in the project root (use `/` in the path). Never share or commit it:
```
storeFile=C:/Users/YOUR_NAME/nilplayer-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```
Back up the `.jks` file and passwords.

## GitHub release
Repository secrets (Settings, Secrets and variables, Actions): `KEYSTORE_BASE64` (the `.jks` file as base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

Set `versionName` and `versionCode`, add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, commit, then push the tag:
```powershell
git tag v2.2.4
git push origin v2.2.4
```
`.github/workflows/release.yml` tests, builds, signs and publishes one APK per CPU type plus a universal APK.

## Play bundle
```powershell
.\gradlew.bat bundleRelease
```
Output: `app\build\outputs\bundle\release\app-release.aab`. Without `keystore.properties` it is not signed.
Raise `versionCode` for every upload.

## Play Console
1. Create the app, upload the bundle to a testing track.
2. Add the store listing (`docs/STORE.md`, images in `store/`, plus your own phone screenshots).
3. Fill in privacy policy, data safety, content rating and target audience forms.
4. New personal accounts need a closed test before production; check the current rule in Play Console Help.
