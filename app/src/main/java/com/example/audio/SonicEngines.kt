package com.example.audio

import com.example.data.local.TrackEntity
import kotlin.math.sqrt

data class LrcLine(
    val timestampMs: Long,
    val text: String
)

object LrcParser {
    private val lineRegex = Regex("""\[(\d{2}):(\d{2})(?:\.(\d{2,3}))?]\s*(.*)""")

    fun parse(rawLrc: String): List<LrcLine> {
        return rawLrc.lines().mapNotNull { line ->
            val match = lineRegex.find(line.trim()) ?: return@mapNotNull null
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val ms = when (fracStr.length) {
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isEmpty()) null else LrcLine(min * 60_000L + sec * 1_000L + ms, text)
        }.sortedBy { it.timestampMs }
    }

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timestampMs <= positionMs) active = i else break
        }
        return active
    }
}

object SonicGravityEngine {
    /**
     * Dynamically re-ranks the live Auto-DJ queue by Euclidean distance
     * on the 11x11 2D Sonic Gravity Field (CALM<->INTENSE on X, DARK<->BRIGHT on Y).
     */
    fun rankTracksByGravity(
        tracks: List<TrackEntity>,
        targetX: Float,
        targetY: Float,
        strideTargetBpm: Int? = null
    ): List<TrackEntity> {
        return tracks.sortedBy { track ->
            val dx = track.energyX - targetX
            val dy = track.brightnessY - targetY
            val euclidean = sqrt(dx * dx + dy * dy)
            val stridePenalty = if (strideTargetBpm != null && strideTargetBpm > 60) {
                val bpmDiff = kotlin.math.abs(track.bpm - strideTargetBpm)
                if (bpmDiff <= 6) -0.18f else (bpmDiff / 120f)
            } else {
                0f
            }
            euclidean + stridePenalty
        }
    }
}

object FormatUtils {
    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return "%02d:%02d".format(m, s)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
            bytes >= 1024L -> "%d KB".format(bytes / 1024L)
            else -> "$bytes B"
        }
    }
}
