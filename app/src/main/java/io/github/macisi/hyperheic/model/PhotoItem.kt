package io.github.macisi.hyperheic.model

import android.net.Uri
import kotlin.math.max
import kotlin.math.min

data class PhotoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val relativePath: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateTakenMs: Long,
    val dateModifiedSec: Long,
    val mimeType: String,
    val isManualPick: Boolean = false,
    val isMotionPhoto: Boolean = false,
    val alreadyConverted: Boolean = false
) {
    val longEdge: Int
        get() = max(width, height)

    val shortEdge: Int
        get() = min(width, height)

    val isOver4K: Boolean
        get() = longEdge > 4096

    val resolutionLabel: String?
        get() = when {
            longEdge >= 7000 -> "8K"
            longEdge >= 3800 -> "4K"
            width > 0 && height > 0 -> "${width}×${height}"
            else -> null
        }

    val folderName: String
        get() = relativePath.trimEnd('/').substringAfterLast('/').ifBlank { "DCIM" }

    val baseFileName: String
        get() = displayName.substringBeforeLast('.', missingDelimiterValue = displayName)

    val dedupKey: String
        get() = "${relativePath.trim().trimEnd('/').lowercase()}/${baseFileName.lowercase()}"
}
