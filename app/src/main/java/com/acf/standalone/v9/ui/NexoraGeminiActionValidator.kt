package com.acf.standalone.v9.ui

/**
 * Strict, versioned, typed allowlist validator for Gemini AI editor actions (TASK-0009 §9.3).
 *
 * Guarantees:
 * - No arbitrary shell, SQL, URL, intent, or file-deletion actions are ever accepted.
 * - AI responses produce a reviewable [GeminiActionPlan] requiring explicit user approval.
 * - Prompt-injection payloads inside tags or arguments are rejected safely.
 */
enum class NexoraAiActionType(val label: String, val modifiesTimeline: Boolean = true) {
    ENHANCE("Auto Enhance", true),
    REVERSE("Toggle Reverse", true),
    NOISE("Toggle Reduce Noise", true),
    VOICE("Toggle Enhance Voice", true),
    FREEZE("Toggle Freeze Frame", true),
    SPEED_SLOW("Set Speed 0.5x", true),
    SPEED_FAST("Set Speed 1.5x", true),
    SPEED_NORMAL("Set Speed 1.0x", true),
    DUPLICATE("Duplicate Selected Clip", true),
    ADD_TEXT("Add Text Layer", true)
}

data class ValidatedAiAction(
    val type: NexoraAiActionType,
    val argument: String = ""
) {
    fun toCommandString(): String =
        if (argument.isNotBlank()) "${type.name}:$argument" else type.name
}

data class GeminiActionPlan(
    val schemaVersion: Int = 1,
    val explanationText: String,
    val approvedActions: List<ValidatedAiAction>,
    val rejectedTags: List<String>
) {
    val hasPendingActions: Boolean get() = approvedActions.isNotEmpty()
}

object NexoraGeminiActionValidator {
    private const val MAX_ACTIONS_PER_REPLY = 5
    private const val MAX_ARG_LENGTH = 80
    private val cmdRegex = Regex("""\[CMD:([A-Z0-9_]+)(?::([^\]\n]*))?\]""")
    private val forbiddenPayloadRegex = Regex(
        """(rm\s+-|chmod|curl\s+|wget\s+|http://|https://|javascript:|file://|content://|select\s+.*\s+from|drop\s+table|<script|\$\(|`|\|\||&&)""",
        RegexOption.IGNORE_CASE
    )

    fun parseActionPlan(rawReply: String): GeminiActionPlan {
        val matches = cmdRegex.findAll(rawReply).toList()
        val valid = mutableListOf<ValidatedAiAction>()
        val rejected = mutableListOf<String>()

        for (m in matches) {
            val rawTag = m.value
            val cmdName = m.groupValues[1].trim().uppercase()
            val rawArg = m.groupValues[2].trim()

            if (valid.size >= MAX_ACTIONS_PER_REPLY) {
                rejected.add("$rawTag (exceeds max $MAX_ACTIONS_PER_REPLY actions)")
                continue
            }
            val type = runCatching { NexoraAiActionType.valueOf(cmdName) }.getOrNull()
            if (type == null) {
                rejected.add("$rawTag (not in allowlist)")
                continue
            }
            if (rawArg.length > MAX_ARG_LENGTH || forbiddenPayloadRegex.containsMatchIn(rawArg)) {
                rejected.add("$rawTag (unsafe or oversized argument)")
                continue
            }
            val sanitizedArg = if (type == NexoraAiActionType.ADD_TEXT) {
                rawArg.replace(Regex("""[\r\n\t]"""), " ").trim()
            } else {
                "" // Non-text commands ignore free-form arguments for safety
            }
            valid.add(ValidatedAiAction(type, sanitizedArg))
        }

        val cleanExplanation = cmdRegex.replace(rawReply, "").trim()
        return GeminiActionPlan(
            explanationText = cleanExplanation,
            approvedActions = valid,
            rejectedTags = rejected
        )
    }
}
