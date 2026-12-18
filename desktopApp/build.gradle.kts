import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":composeApp"))
    implementation(project(":core:archive"))
    implementation(project(":core:crypto"))
    implementation(project(":core:data"))
    implementation(project(":core:export"))
    implementation(project(":core:platform"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.core)
}

compose.desktop {
    application {
        mainClass = "de.notizen.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "notiZen"
            packageVersion = "0.1.0"
            vendor = "notiZen"
            description = "Lokale Notizen, OpenPGP und sichere Dateiverarbeitung"
            copyright = "Copyright (c) 2026 notiZen contributors"

            // SQLDelight uses JDBC; jlink only keeps modules that are detected.
            modules("java.sql", "java.naming")

            val licenseFile = rootProject.file("LICENSE")
            if (licenseFile.exists()) {
                this.licenseFile.set(licenseFile)
            }

            windows {
                menu = true
                shortcut = true
                perUserInstall = true
                upgradeUuid = "a4c34e3e-3a55-4f4c-8e9b-7c1f9a6d2b10"
            }

            linux {
                menuGroup = "Utility"
                shortcut = true
                appCategory = "Utility"
            }
        }
    }
}
