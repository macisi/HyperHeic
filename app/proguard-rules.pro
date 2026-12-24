# Keep Jetpack HeifWriter and ExifInterface classes used via MediaCodec / reflection.
-keep class androidx.heifwriter.** { *; }
-keep class androidx.exifinterface.** { *; }

# Keep Miuix runtime shader / glass classes safely under R8.
-keep class top.yukonga.miuix.kmp.material.** { *; }
-keep class top.yukonga.miuix.kmp.blur.** { *; }
-keep class top.yukonga.miuix.kmp.glass.** { *; }
