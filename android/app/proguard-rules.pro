# R8 rules of the app (release builds).
#
# The libraries bring their own rules: JNA and paper's uniffi bindings in core/paper's
# consumer-rules.pro, Room, Tink, DataStore, Compose and AndroidX in their AARs. The app adds no
# reflection of its own except for the navigation keys below; add rules here with a reason.

# Readable stack traces in Play Console's crash reports, with R8's mapping file uploaded
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Navigation 3 saves the back stack with each key's class name and finds the key's serializer by
# reflection (NavKeySerializer: Class.forName, KClass.serializer()), so the keys keep their names,
# members and the serializers the Kotlin serialization plugin generates for them (BtlbNavigation).
-keep class * implements androidx.navigation3.runtime.NavKey { *; }
-keep class dev.neoneon.btlb.**Key$* { *; }
