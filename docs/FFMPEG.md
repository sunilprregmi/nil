# FFmpeg audio decoder (step 19)

Uses `org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1` from Maven Central (matches Media3 1.9.0).
The player asks Media3 for extension renderers (`EXTENSION_RENDERER_MODE_ON`), so AC-3, E-AC-3,
DTS and TrueHD are decoded in software when the phone has no decoder for them.

## Licence
- The artifact is GPL-3.0. Decision: Nil Player is released under GPL-3.0.
- Before a release: add a `LICENSE` file (GPL-3.0 text), publish the source, and show the notice in
  About (step 22).
- GPL covers copyright only. Dolby and DTS patents may still need licences for software decoding;
  check before the store release (step 24). Not legal advice.
- If you ever want a non-GPL app, build your own LGPL decoder from Media3's `decoder_ffmpeg`
  and replace this dependency.

## Release builds
If minify is turned on (step 24), keep the reflection-loaded classes:
`-keep class androidx.media3.decoder.ffmpeg.** { *; }`

## Test
Play an AC-3/E-AC-3/DTS channel; the audio picker shows the codec name and there is sound.
