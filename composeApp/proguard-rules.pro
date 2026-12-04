# kotlinx.serialization (modelos de domínio, DTOs Firestore e pedidos às Cloud Functions)
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class ao.gfree.criancasaude.**$$serializer { *; }
-keepclassmembers class ao.gfree.criancasaude.** { *** Companion; }
-keepclasseswithmembers class ao.gfree.criancasaude.** { kotlinx.serialization.KSerializer serializer(...); }

# GitLive Firebase SDK usa os SDKs Android oficiais.
-keep class dev.gitlive.firebase.** { *; }
-dontwarn dev.gitlive.firebase.**

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class ao.gfree.criancasaude.data.local.** { *; }

# Remove registos de depuração em release (defesa adicional a AppLog).
-assumenosideeffects class android.util.Log {
  public static int v(...);
  public static int d(...);
  public static int i(...);
  public static int w(...);
}

# Credential Manager / Google ID
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
