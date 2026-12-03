# JNA finds classes and fields by name and has optional desktop parts (java.awt) Android lacks.
-dontwarn java.awt.**
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }

# The uniffi bindings pass structures and callbacks to JNA by name.
-keep class dev.neoneon.paper.** { *; }
