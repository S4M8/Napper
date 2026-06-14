# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /sdk/tools/proguard/proguard-android-optimize.txt

# Keep Hilt
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
