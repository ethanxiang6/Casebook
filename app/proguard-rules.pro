-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.tidetracker.**$$serializer { *; }
-keepclassmembers class com.tidetracker.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }

# Room entities and DAOs are kept by Room's own rules; keep serialized DTOs by name.
-keep class com.tidetracker.data.remote.** { *; }
-keep class com.tidetracker.data.prefs.PlannerInputs { *; }
-keep class com.tidetracker.data.local.StoredPhase { *; }
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
