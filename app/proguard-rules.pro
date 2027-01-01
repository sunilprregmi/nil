-keep class androidx.media3.decoder.ffmpeg.** { *; }
-keep class androidx.media3.decoder.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class ** { kotlinx.serialization.KSerializer serializer(...); }

-keep class np.com.sunilpr.nil.player.Mpeg2Decoder { *; }
-keep class androidx.media3.decoder.VideoDecoderOutputBuffer { *; }
