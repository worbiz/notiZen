# notiZen release rules

# Bouncy Castle is used directly instead of the platform provider.
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Delegating provider used to expose the bundled BC under a unique JCA name.
-keep class de.notizen.core.crypto.pgp.PgpSupport$BundledBcProvider { *; }

# SQLDelight generated database code.
-keep class de.notizen.db.** { *; }
-dontwarn app.cash.sqldelight.**

# Kotlin serialization is used for vault payloads.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# commons-compress optional zstandard support is not used.
-dontwarn com.github.luben.zstd.**
