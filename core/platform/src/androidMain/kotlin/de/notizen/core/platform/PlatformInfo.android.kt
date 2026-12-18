package de.notizen.core.platform

import android.os.Build

actual fun platformDisplayName(): String =
    "Android ${Build.VERSION.RELEASE}"
