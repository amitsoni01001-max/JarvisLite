package com.jarvislite.app.accessibility

import com.jarvislite.app.model.ScreenElementInfo

/**
 * Pure-Kotlin parsed screen action targets shared by SafetyPolicy,
 * JarvisEngine, MyControlAccessibilityService, and unit tests.
 */
sealed class ParsedScreenTarget {
    data class TapXY(val xNorm: Int, val yNorm: Int) : ParsedScreenTarget()
    data class LongPressXY(val xNorm: Int, val yNorm: Int) : ParsedScreenTarget()
    data class TapId(val id: Int) : ParsedScreenTarget()
    data class ClickText(val query: String) : ParsedScreenTarget()
    data class LongPressText(val query: String) : ParsedScreenTarget()
    data class TypeText(val text: String, val pressEnter: Boolean) : ParsedScreenTarget()
    data class TypeInto(
        val xNorm: Int,
        val yNorm: Int,
        val text: String,
        val pressEnter: Boolean
    ) : ParsedScreenTarget()

    data class TypeIntoLabel(
        val fieldQuery: String,
        val text: String,
        val pressEnter: Boolean
    ) : ParsedScreenTarget()

    data class TrainedTap(
        val xNorm: Int,
        val yNorm: Int,
        val labelHint: String,
        val viewId: String,
        val longPress: Boolean
    ) : ParsedScreenTarget()

    data object ScrollDown : ParsedScreenTarget()
    data object ScrollUp : ParsedScreenTarget()
    data object SwipeLeft : ParsedScreenTarget()
    data object SwipeRight : ParsedScreenTarget()
    data object GoBack : ParsedScreenTarget()
    data object GoHome : ParsedScreenTarget()
    data object OpenRecents : ParsedScreenTarget()
    data object OpenNotifications : ParsedScreenTarget()
    data object OpenQuickSettings : ParsedScreenTarget()
    data class ReadScreen(val question: String = "") : ParsedScreenTarget()
    data class Unsupported(val raw: String) : ParsedScreenTarget()
}

object ScreenActionTargetParser {

    fun parse(rawTarget: String): ParsedScreenTarget {
        val raw = rawTarget.trim()
        if (raw.isEmpty()) return ParsedScreenTarget.Unsupported(rawTarget)
        val lower = raw.lowercase()

        when (lower) {
            "scroll_down" -> return ParsedScreenTarget.ScrollDown
            "scroll_up" -> return ParsedScreenTarget.ScrollUp
            "swipe_left" -> return ParsedScreenTarget.SwipeLeft
            "swipe_right" -> return ParsedScreenTarget.SwipeRight
            "go_back", "back" -> return ParsedScreenTarget.GoBack
            "go_home", "home" -> return ParsedScreenTarget.GoHome
            "open_recents", "recents" -> return ParsedScreenTarget.OpenRecents
            "open_notifications", "notifications" -> return ParsedScreenTarget.OpenNotifications
            "open_quick_settings", "quick_settings" -> return ParsedScreenTarget.OpenQuickSettings
            "read_screen" -> return ParsedScreenTarget.ReadScreen("")
        }

        if (lower.startsWith("read_screen:")) {
            return ParsedScreenTarget.ReadScreen(raw.substringAfter(':').trim())
        }

        if (lower.startsWith("trained_tap:") || lower.startsWith("trained_long_press:")) {
            val isLong = lower.startsWith("trained_long_press:")
            val payload = raw.substringAfter(':')
            val parts = payload.split('|')
            val coords = parseNormalizedPair(parts.getOrNull(0).orEmpty())
                ?: return ParsedScreenTarget.Unsupported(raw)
            val labelHint = parts.getOrNull(1)?.trim().orEmpty()
            val viewId = parts.getOrNull(2)?.trim().orEmpty()
            return ParsedScreenTarget.TrainedTap(coords.first, coords.second, labelHint, viewId, isLong)
        }

        if (lower.startsWith("tap_xy:")) {
            val coords = parseNormalizedPair(raw.substringAfter(':'))
            return if (coords != null) {
                ParsedScreenTarget.TapXY(coords.first, coords.second)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("long_press_xy:")) {
            val coords = parseNormalizedPair(raw.substringAfter(':'))
            return if (coords != null) {
                ParsedScreenTarget.LongPressXY(coords.first, coords.second)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("long_press_text:")) {
            val query = raw.substringAfter(':').trim()
            return if (query.isNotEmpty()) {
                ParsedScreenTarget.LongPressText(query)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("tap_id:")) {
            val id = raw.substringAfter(':').trim().removePrefix("#").toIntOrNull()
            return if (id != null && id > 0) {
                ParsedScreenTarget.TapId(id)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("click_text:")) {
            val query = raw.substringAfter(':').trim()
            return if (query.isNotEmpty()) {
                ParsedScreenTarget.ClickText(query)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("click_text ")) {
            val query = raw.substringAfter(' ').trim()
            return if (query.isNotEmpty()) {
                ParsedScreenTarget.ClickText(query)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("type_text:")) {
            val payload = raw.substringAfter(':').trim()
            val (text, pressEnter) = splitOptionalEnter(payload)
            return if (text.isNotEmpty()) {
                ParsedScreenTarget.TypeText(text, pressEnter)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("type_into_label:")) {
            val payload = raw.substringAfter(':').trim()
            val pipeIdx = payload.indexOf('|')
            if (pipeIdx <= 0) return ParsedScreenTarget.Unsupported(raw)
            val fieldQuery = payload.substring(0, pipeIdx).trim()
            val (text, pressEnter) = splitOptionalEnter(payload.substring(pipeIdx + 1).trim())
            return if (fieldQuery.isNotEmpty() && text.isNotEmpty()) {
                ParsedScreenTarget.TypeIntoLabel(fieldQuery, text, pressEnter)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        if (lower.startsWith("type_into:")) {
            val payload = raw.substringAfter(':').trim()
            val pipeIdx = payload.indexOf('|')
            if (pipeIdx <= 0) return ParsedScreenTarget.Unsupported(raw)
            val coords = parseNormalizedPair(payload.substring(0, pipeIdx))
                ?: return ParsedScreenTarget.Unsupported(raw)
            val (text, pressEnter) = splitOptionalEnter(payload.substring(pipeIdx + 1).trim())
            return if (text.isNotEmpty()) {
                ParsedScreenTarget.TypeInto(coords.first, coords.second, text, pressEnter)
            } else {
                ParsedScreenTarget.Unsupported(raw)
            }
        }

        return ParsedScreenTarget.Unsupported(raw)
    }

    fun isSafeNavigation(parsed: ParsedScreenTarget): Boolean {
        return when (parsed) {
            ParsedScreenTarget.ScrollDown,
            ParsedScreenTarget.ScrollUp,
            ParsedScreenTarget.SwipeLeft,
            ParsedScreenTarget.SwipeRight,
            ParsedScreenTarget.GoBack,
            ParsedScreenTarget.GoHome,
            ParsedScreenTarget.OpenRecents,
            ParsedScreenTarget.OpenNotifications,
            ParsedScreenTarget.OpenQuickSettings,
            is ParsedScreenTarget.ReadScreen -> true
            else -> false
        }
    }

    fun findNearestElementLabel(
        elements: List<ScreenElementInfo>,
        parsed: ParsedScreenTarget
    ): String? {
        return when (parsed) {
            is ParsedScreenTarget.TapId -> {
                elements.firstOrNull { it.id == parsed.id }?.label?.takeIf { it.isNotBlank() }
            }
            is ParsedScreenTarget.ClickText -> parsed.query
            is ParsedScreenTarget.LongPressText -> parsed.query
            is ParsedScreenTarget.TypeIntoLabel -> parsed.fieldQuery
            is ParsedScreenTarget.TrainedTap -> parsed.labelHint.ifBlank { nearestLabelAt(elements, parsed.xNorm, parsed.yNorm) }
            is ParsedScreenTarget.TapXY -> nearestLabelAt(elements, parsed.xNorm, parsed.yNorm)
            is ParsedScreenTarget.LongPressXY -> nearestLabelAt(elements, parsed.xNorm, parsed.yNorm)
            is ParsedScreenTarget.TypeInto -> nearestLabelAt(elements, parsed.xNorm, parsed.yNorm)
            else -> null
        }
    }

    private fun nearestLabelAt(
        elements: List<ScreenElementInfo>,
        xNorm: Int,
        yNorm: Int
    ): String? {
        val maxDistSq = 85 * 85
        var bestLabel: String? = null
        var bestDistSq = maxDistSq + 1
        for (elem in elements) {
            val dx = elem.centerXNorm - xNorm
            val dy = elem.centerYNorm - yNorm
            val distSq = dx * dx + dy * dy
            if (distSq <= maxDistSq && distSq < bestDistSq && elem.label.isNotBlank()) {
                bestDistSq = distSq
                bestLabel = elem.label
            }
        }
        return bestLabel
    }

    private fun parseNormalizedPair(rawCoords: String): Pair<Int, Int>? {
        val parts = rawCoords.trim().split(',')
        if (parts.size != 2) return null
        val x = parts[0].trim().toFloatOrNull()?.toInt() ?: return null
        val y = parts[1].trim().toFloatOrNull()?.toInt() ?: return null
        return x.coerceIn(0, 1000) to y.coerceIn(0, 1000)
    }

    private fun splitOptionalEnter(raw: String): Pair<String, Boolean> {
        val trimmed = raw.trim()
        return if (trimmed.endsWith("|enter", ignoreCase = true)) {
            trimmed.dropLast(6).trim() to true
        } else {
            trimmed to false
        }
    }
}
