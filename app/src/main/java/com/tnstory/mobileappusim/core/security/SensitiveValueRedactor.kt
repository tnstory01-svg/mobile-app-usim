package com.tnstory.mobileappusim.core.security

/** Scrubs activation envelopes, SGP.22 bodies, query values, and content URIs from diagnostic text. */
object SensitiveValueRedactor {
    private val REDACTED = "[REDACTED]"
    private val patterns = listOf(
        Regex("""(?i)LPA:[^\s"'<>]+"""),
        Regex("""1\$[^\s"'<>&]+"""),
        Regex("""(?i)(activationCode|lpa)=[^&\s"'<>]+"""),
        Regex("""(?i)content://[^\s"'<>]+"""),
    )

    fun redact(raw: String): String {
        var result = raw
        for (pattern in patterns) {
            result = pattern.replace(result) { match ->
                if (match.groupValues.size > 1 && match.groupValues[1].isNotEmpty() && match.value.contains('=')) {
                    "${match.groupValues[1]}=$REDACTED"
                } else {
                    REDACTED
                }
            }
        }
        return result
    }
}
