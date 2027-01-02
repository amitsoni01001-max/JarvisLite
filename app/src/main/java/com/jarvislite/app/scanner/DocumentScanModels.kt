package com.jarvislite.app.scanner

import java.util.Locale

enum class ScanMode(
    val id: String,
    val label: String,
    val subtitle: String,
    val defaultUseSearch: Boolean
) {
    DOCUMENT("document", "Document", "Apple-style clean scan & PDF", false),
    LIDAR_3D("lidar", "3D LiDAR", "Apple 3D Depth Mesh & Spatial Scan", true),
    LENS_SEARCH("lens", "Scan & Search", "Identify anything + Google Search", true),
    OCR_TEXT("ocr", "Extract Text", "Read & copy printed/handwritten text", false),
    SMART_SOLVE("solve", "Smart Solve", "Solve math, study & questions", true);

    companion object {
        fun fromId(id: String?): ScanMode {
            val clean = id?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: when {
                clean.contains("lidar") || clean.contains("3d") || clean.contains("depth") || clean.contains("spatial") -> LIDAR_3D
                clean.contains("ocr") || clean.contains("text") -> OCR_TEXT
                clean.contains("solve") || clean.contains("math") -> SMART_SOLVE
                clean.contains("lens") || clean.contains("search") || clean.contains("identify") -> LENS_SEARCH
                else -> DOCUMENT
            }
        }
    }
}

enum class DocumentFilterStyle(val id: String, val label: String) {
    COLOR("color", "Color"),
    APPLE_ENHANCED("enhanced", "Apple Scan"),
    GRAYSCALE("grayscale", "Grayscale"),
    BLACK_WHITE("bw", "B&W")
}

data class GroundingSource(
    val title: String,
    val url: String
)

data class VisualAnalysisResult(
    val answerText: String,
    val sources: List<GroundingSource> = emptyList(),
    val searchQueries: List<String> = emptyList(),
    val usedModel: String = "",
    val latencyMs: Long = 0L,
    val usedWebGrounding: Boolean = false
)

data class ScreenInsightResult(
    val id: Long,
    val question: String,
    val answer: String,
    val appLabel: String,
    val sources: List<GroundingSource> = emptyList(),
    val usedWebGrounding: Boolean = false,
    val timestampMs: Long = 0L,
    val isCameraScan: Boolean = false
)

object VisualPromptBuilder {

    fun buildScannerPrompt(
        mode: ScanMode,
        userQuestion: String,
        localeTag: String,
        honorific: String = "Sir"
    ): String {
        val isHindi = localeTag.trim().lowercase(Locale.US).startsWith("hi")
        val langInstruction = if (isHindi) {
            "Respond in clear, polished Hindi/Hinglish using feminine J.A.R.V.I.S. grammar (e.g., 'देख रही हूँ', 'समझा रही हूँ'). Address the user respectfully as '$honorific'."
        } else {
            "Respond in crisp, refined English like Iron Man's J.A.R.V.I.S., addressing the user as '$honorific'."
        }
        val cleanQuestion = userQuestion.trim()

        val modeInstruction = when (mode) {
            ScanMode.DOCUMENT ->
                if (cleanQuestion.isNotEmpty()) {
                    "Analyze this scanned document carefully and answer the user's question: $cleanQuestion"
                } else {
                    "Summarize this scanned document clearly: document type, key points, important dates/numbers (never repeat sensitive card numbers, CVVs, passwords, or OTPs), and actionable takeaways."
                }
            ScanMode.LIDAR_3D ->
                if (cleanQuestion.isNotEmpty()) {
                    "Perform an Apple 3D LiDAR-style spatial scan analysis of this photo and answer: $cleanQuestion. Include object identification, approximate estimated proportions/materials (clearly labeled as visual estimates), spatial depth layout (foreground/midground/background), and helpful web-grounded facts."
                } else {
                    "Perform an Apple 3D LiDAR-style spatial scan of this object or scene:\n1. Object / Scene Identity (brand/model/type if visible).\n2. Visual Spatial Estimate: approximate relative proportions, shape/geometry, and visible surface materials (clearly note these are camera-based visual estimates, not hardware depth sensor measurements).\n3. 3D Scene Layout: Foreground, Midground, and Background elements.\n4. Key specs, usage, or helpful Google-grounded details."
                }
            ScanMode.LENS_SEARCH ->
                if (cleanQuestion.isNotEmpty()) {
                    "Identify what is shown in this camera photo and answer thoroughly using live web search if helpful: $cleanQuestion"
                } else {
                    "Identify the object, product, medicine label, plant, gadget, food, place, or text shown in this photo. Give its exact name, purpose/key details, estimated typical usage/info (for medicines remind the user to verify with a doctor/pharmacist), and helpful facts."
                }
            ScanMode.OCR_TEXT ->
                if (cleanQuestion.isNotEmpty()) {
                    "Extract the visible text accurately from this image and also address: $cleanQuestion"
                } else {
                    "Extract ALL printed and handwritten text from this image verbatim, preserving clean line breaks, headings, and lists. Do not invent missing words."
                }
            ScanMode.SMART_SOLVE ->
                if (cleanQuestion.isNotEmpty()) {
                    "Read the problem/question in this image and solve it step-by-step clearly. User request: $cleanQuestion"
                } else {
                    "Read the math problem, study question, chart, or worksheet in this image and provide a clear, step-by-step solution with the final answer highlighted."
                }
        }

        return "$modeInstruction\n\nSafety: If the image shows bank cards, CVV, OTP, UPI PIN, or passwords, warn the user and do NOT read or transcribe those secrets.\nStyle: $langInstruction"
    }

    fun buildLiveScreenPrompt(
        question: String,
        appLabel: String,
        localeTag: String,
        honorific: String = "Sir",
        recentScreenHistory: List<Pair<String, String>> = emptyList()
    ): String {
        val isHindi = localeTag.trim().lowercase(Locale.US).startsWith("hi")
        val langInstruction = if (isHindi) {
            "Reply clearly in natural Hindi/Hinglish (Devanagari preferred, feminine J.A.R.V.I.S. tone), addressing the user as '$honorific'."
        } else {
            "Reply in clear, poised English, addressing the user as '$honorific'."
        }
        val cleanQ = question.trim().ifBlank {
            "Is screen par kya dikh raha hai? Mukhya jankari aur helpful explanation batao."
        }
        val historyBlock = if (recentScreenHistory.isNotEmpty()) {
            buildString {
                append("\nRecent Screen Conversation Context (for follow-ups only):\n")
                recentScreenHistory.takeLast(3).forEachIndexed { idx, (q, a) ->
                    append("${idx + 1}. User: ${q.replace("\n", " ").take(120)}\n")
                    append("   Jarvis: ${a.replace("\n", " ").take(220)}\n")
                }
            }
        } else {
            ""
        }
        return "You are J.A.R.V.I.S. Live Screen Cast Vision (like Gemini Live). The user is currently viewing '$appLabel'. " +
            "Ignore the tiny floating J.A.R.V.I.S. orb overlay on the screen edge. " +
            "Answer the user's request accurately using the HD screenshot, reading-order UI map, and Google Search when helpful for facts/definitions/news/product info.$historyBlock\n\n" +
            "User Request: $cleanQ\n\n" +
            "Safety: Never expose, read, or process passwords, OTPs, bank account numbers, CVVs, or UPI PINs.\n" +
            "Format: Give a direct, well-structured, easy-to-read answer (concise enough to scan in a floating card, thorough enough to be genuinely useful).\n" +
            "Style: $langInstruction"
    }
}
