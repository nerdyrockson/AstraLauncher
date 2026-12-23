# Shrink and optimise, but keep class and method names: the size win comes from dropping unused
# AndroidX code, not from renaming, and readable stack traces matter more in a sideloaded app
# where crash reports arrive as screenshots.
-dontobfuscate

# Android instantiates the glass drawables by name from XML.
-keep class com.gathin.tvhome.** extends android.graphics.drawable.Drawable { public <init>(); }
