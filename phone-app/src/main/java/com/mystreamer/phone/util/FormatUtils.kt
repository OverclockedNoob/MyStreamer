package com.mystreamer.phone.util

import java.util.Locale

object FormatUtils {
    fun duration(ms: Long): String {
        val seconds = (ms.coerceAtLeast(0) / 1000)
        return String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
    }
    fun size(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
        else -> String.format(Locale.US, "%.1f MB", bytes.coerceAtLeast(0) / 1_048_576.0)
    }
}
