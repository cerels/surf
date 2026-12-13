# Room, Hilt and Media3 ship their own consumer rules.
-dontwarn org.xmlpull.v1.**

# DefaultRenderersFactory loads the FFmpeg audio renderer by class name; keep that name as is.
-keep class androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer { <init>(...); }
