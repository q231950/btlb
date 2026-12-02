# R8 rules of the app (release builds).
#
# The libraries bring their own rules: JNA and paper's uniffi bindings in core/paper's
# consumer-rules.pro, Room, Tink, DataStore, Compose and AndroidX in their AARs. The app adds no
# reflection of its own, so it needs no keep rules; add them here with a reason when it does.

# Readable stack traces in Play Console's crash reports, with R8's mapping file uploaded
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
