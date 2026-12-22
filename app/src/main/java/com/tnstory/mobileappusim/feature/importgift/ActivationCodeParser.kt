package com.tnstory.mobileappusim.feature.importgift

import com.tnstory.mobileappusim.core.security.OneUseActivationSubmission
import com.tnstory.mobileappusim.core.security.SensitiveIngressPolicy
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

enum class ImportSource {
    QR_ENVELOPE,
    MANUAL_BODY,
    HTTPS_LINK,
    SCANNER,
}

enum class ImportRejectionReason {
    LOCAL_FORMAT,
    UNSUPPORTED_VERSION,
    UNSUPPORTED_FORWARD_EXTENSION,
    PAYLOAD_TOO_LARGE,
    ENVELOPE_NOT_ALLOWED,
    INVALID_HTTPS_LINK,
}

sealed interface ActivationParseResult {
    data class Accepted(
        val submission: OneUseActivationSubmission,
        val confirmationRequiredFlag: Boolean,
        val source: ImportSource,
        val hasOid: Boolean,
        val extensionCount: Int,
    ) : ActivationParseResult

    data class Rejected(
        val reason: ImportRejectionReason,
    ) : ActivationParseResult
}

/**
 * Deterministic SGP.22 v2.5 §4.1 representation parser for the declared v1 subset.
 *
 * Separates the QR `LPA:` envelope from the encoded activation-code body passed to
 * [android.telephony.euicc.DownloadableSubscription.forActivationCode].
 * Confirmation codes are never parsed, guessed, or collected from positional fields.
 */
class ActivationCodeParser {
    fun parse(rawInput: String, source: ImportSource): ActivationParseResult {
        if (rawInput.length > SensitiveIngressPolicy.MAX_RAW_INPUT_CHARS) {
            return ActivationParseResult.Rejected(ImportRejectionReason.PAYLOAD_TOO_LARGE)
        }
        val trimmed = stripBomAndOuterAsciiWhitespace(rawInput)
        if (trimmed.isEmpty()) {
            return ActivationParseResult.Rejected(
                if (source == ImportSource.HTTPS_LINK) {
                    ImportRejectionReason.INVALID_HTTPS_LINK
                } else {
                    ImportRejectionReason.LOCAL_FORMAT
                },
            )
        }

        return when (source) {
            ImportSource.QR_ENVELOPE -> parseQrEnvelope(trimmed, source)
            ImportSource.MANUAL_BODY -> parseManualBody(trimmed, source)
            ImportSource.HTTPS_LINK -> parseHttpsLink(trimmed, source)
            ImportSource.SCANNER -> {
                if (trimmed.startsWith("https://")) {
                    parseHttpsLink(trimmed, source)
                } else {
                    parseQrEnvelope(trimmed, source)
                }
            }
        }
    }

    private fun parseQrEnvelope(trimmed: String, source: ImportSource): ActivationParseResult {
        if (!trimmed.startsWith(QR_ENVELOPE_PREFIX)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }
        val body = trimmed.substring(QR_ENVELOPE_PREFIX.length)
        return validateEncodedBody(body, source)
    }

    private fun parseManualBody(trimmed: String, source: ImportSource): ActivationParseResult {
        if (trimmed.startsWith(QR_ENVELOPE_PREFIX, ignoreCase = true)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.ENVELOPE_NOT_ALLOWED)
        }
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }
        return validateEncodedBody(trimmed, source)
    }

    private fun parseHttpsLink(trimmed: String, source: ImportSource): ActivationParseResult {
        if (!trimmed.startsWith("https://")) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        if (trimmed.any { it.code !in 0x21..0x7E }) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        if (trimmed.contains('#')) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val afterScheme = trimmed.substring("https://".length)
        val queryIndex = afterScheme.indexOf('?')
        if (queryIndex < 0) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val authorityAndPath = afterScheme.substring(0, queryIndex)
        if (authorityAndPath.contains('\\')) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        val authorityEnd = authorityAndPath.indexOf('/')
        val authority = if (authorityEnd >= 0) {
            authorityAndPath.substring(0, authorityEnd)
        } else {
            authorityAndPath
        }
        if (authority.isEmpty() || authority.contains('@')) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        val colonIndex = authority.indexOf(':')
        val hostPart: String
        if (colonIndex >= 0) {
            if (authority.indexOf(':', colonIndex + 1) >= 0) {
                return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
            }
            hostPart = authority.substring(0, colonIndex)
            val portPart = authority.substring(colonIndex + 1)
            val portNum = portPart.takeIf { it.length in 1..5 && it.all { ch -> ch in '0'..'9' } }
                ?.toIntOrNull()
            if (portNum == null || portNum !in 1..65535) {
                return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
            }
        } else {
            hostPart = authority
        }
        if (!isValidHostnameSubset(hostPart)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val query = afterScheme.substring(queryIndex + 1)
        if (query.isEmpty()) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val segments = query.split('&')
        if (segments.size != 1 || segments[0].isEmpty()) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val segment = segments[0]
        val eqIndex = segment.indexOf('=')
        if (eqIndex <= 0 || segment.indexOf('=', eqIndex + 1) >= 0) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        val key = segment.substring(0, eqIndex)
        if (key != "activationCode" && key != "lpa") {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }

        val rawValue = segment.substring(eqIndex + 1)
        if (rawValue.contains('+')) {
            return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)
        }
        val decoded = strictPercentDecodeUtf8(rawValue)
            ?: return ActivationParseResult.Rejected(ImportRejectionReason.INVALID_HTTPS_LINK)

        if (decoded.startsWith(QR_ENVELOPE_PREFIX, ignoreCase = true)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.ENVELOPE_NOT_ALLOWED)
        }
        return validateEncodedBody(decoded, source)
    }

    private fun validateEncodedBody(body: String, source: ImportSource): ActivationParseResult {
        if (body.isEmpty()) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }
        if (body.length > SensitiveIngressPolicy.MAX_BODY_ASCII_CHARS) {
            return ActivationParseResult.Rejected(ImportRejectionReason.PAYLOAD_TOO_LARGE)
        }
        if (body.any { it.code !in 0x21..0x7E }) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }

        val fields = body.split('$')
        if (fields.size < 3) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }

        // Position 1: version
        val version = fields[0]
        if (version.isEmpty()) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }
        if (version != SUPPORTED_VERSION) {
            return ActivationParseResult.Rejected(ImportRejectionReason.UNSUPPORTED_VERSION)
        }

        // Position 2: SM-DP+ address (v1 hostname subset)
        val smdpAddress = fields[1]
        if (!isValidHostnameSubset(smdpAddress)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }

        // Position 3: MatchingID (empty allowed; non-empty A-Z, 0-9, '-')
        val matchingId = fields[2]
        if (!isValidMatchingId(matchingId)) {
            return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
        }

        // Position 4: optional SM-DP+ OID (never treated as confirmation code)
        var hasOid = false
        if (fields.size >= 4) {
            val oid = fields[3]
            if (oid.isNotEmpty()) {
                if (!isValidOid(oid)) {
                    return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
                }
                hasOid = true
            }
        }

        // Position 5: optional confirmation-required flag
        var confirmationRequired = false
        if (fields.size >= 5) {
            val flag = fields[4]
            when (flag) {
                "1" -> confirmationRequired = true
                "" -> {
                    // Empty flag slot is only valid when forward extension fields follow.
                    if (fields.size <= 5) {
                        return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
                    }
                }
                else -> return ActivationParseResult.Rejected(ImportRejectionReason.LOCAL_FORMAT)
            }
        }

        // Position 6+: bounded forward extensions (up to 4 fields, 0..64 printable ASCII each)
        val extensions = if (fields.size > 5) fields.subList(5, fields.size) else emptyList()
        if (extensions.size > MAX_FORWARD_EXTENSIONS) {
            return ActivationParseResult.Rejected(ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION)
        }
        for (ext in extensions) {
            if (ext.length > MAX_EXTENSION_LENGTH || ext.any { it.code !in 0x21..0x7E || it == '$' }) {
                return ActivationParseResult.Rejected(ImportRejectionReason.UNSUPPORTED_FORWARD_EXTENSION)
            }
        }

        return ActivationParseResult.Accepted(
            submission = OneUseActivationSubmission(body),
            confirmationRequiredFlag = confirmationRequired,
            source = source,
            hasOid = hasOid,
            extensionCount = extensions.size,
        )
    }

    private fun stripBomAndOuterAsciiWhitespace(input: String): String {
        val withoutBom = if (input.startsWith('\uFEFF')) input.substring(1) else input
        var start = 0
        var end = withoutBom.length
        while (start < end && withoutBom[start].isOuterAsciiWhitespace()) {
            start++
        }
        while (end > start && withoutBom[end - 1].isOuterAsciiWhitespace()) {
            end--
        }
        return withoutBom.substring(start, end)
    }

    private fun Char.isOuterAsciiWhitespace(): Boolean =
        this == ' ' || this == '\t' || this == '\r' || this == '\n'

    private fun isValidHostnameSubset(address: String): Boolean {
        if (address.isEmpty() || address.length > 253 || !address.contains('.')) {
            return false
        }
        val labels = address.split('.')
        return labels.all { label ->
            label.isNotEmpty() && label.length <= 63 && HOSTNAME_LABEL_REGEX.matches(label)
        }
    }

    private fun isValidMatchingId(matchingId: String): Boolean =
        matchingId.all { ch -> ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' }

    private fun isValidOid(oid: String): Boolean {
        val arcs = oid.split('.')
        if (arcs.size < 2) return false
        return arcs.all { arc -> OID_ARC_REGEX.matches(arc) }
    }

    private fun strictPercentDecodeUtf8(encoded: String): String? {
        val bytes = ByteArrayOutputStream(encoded.length)
        var i = 0
        while (i < encoded.length) {
            val ch = encoded[i]
            if (ch == '%') {
                if (i + 2 >= encoded.length) return null
                val hi = hexValue(encoded[i + 1]) ?: return null
                val lo = hexValue(encoded[i + 2]) ?: return null
                bytes.write((hi shl 4) or lo)
                i += 3
            } else {
                if (ch.code !in 0x20..0x7E) return null
                bytes.write(ch.code)
                i += 1
            }
        }
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private fun hexValue(ch: Char): Int? = when (ch) {
        in '0'..'9' -> ch - '0'
        in 'A'..'F' -> (ch - 'A') + 10
        in 'a'..'f' -> (ch - 'a') + 10
        else -> null
    }

    companion object {
        private const val QR_ENVELOPE_PREFIX = "LPA:"
        private const val SUPPORTED_VERSION = "1"
        private const val MAX_FORWARD_EXTENSIONS = 4
        private const val MAX_EXTENSION_LENGTH = 64
        private val HOSTNAME_LABEL_REGEX = Regex("""^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$""")
        private val OID_ARC_REGEX = Regex("""^(?:0|[1-9][0-9]*)$""")
    }
}
