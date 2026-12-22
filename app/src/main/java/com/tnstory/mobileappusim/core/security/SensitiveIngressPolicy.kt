package com.tnstory.mobileappusim.core.security

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Enforces bounded resource usage for untrusted QR images and activation-code inputs. */
object SensitiveIngressPolicy {
    const val MAX_SOURCE_BYTES: Long = 10L * 1024L * 1024L
    const val MAX_DIMENSION_PX: Int = 4096
    const val MAX_TOTAL_PIXELS: Long = 16_777_216L
    const val MAX_BODY_ASCII_CHARS: Int = 255
    const val MAX_RAW_INPUT_CHARS: Int = 2048
    private const val READ_BUFFER_SIZE = 8192

    sealed interface BoundedReadResult {
        data class Success(val bytes: ByteArray) : BoundedReadResult {
            override fun equals(other: Any?): Boolean =
                this === other || (other is Success && bytes.contentEquals(other.bytes))

            override fun hashCode(): Int = bytes.contentHashCode()
        }

        data object TooLarge : BoundedReadResult
    }

    sealed interface ImageDimensionCheck {
        data object Valid : ImageDimensionCheck
        data object InvalidDimensions : ImageDimensionCheck
        data object TooLarge : ImageDimensionCheck
    }

    /**
     * Reads at most [maxBytes] + 1 bytes from [inputStream].
     * Aborts immediately upon exceeding [maxBytes] so memory is never uncapped.
     */
    fun readBoundedBytes(
        inputStream: InputStream,
        maxBytes: Long = MAX_SOURCE_BYTES,
    ): BoundedReadResult {
        require(maxBytes >= 0L) { "maxBytes must be non-negative" }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_SIZE)
        var totalRead = 0L

        while (true) {
            val remainingPlusOne = (maxBytes + 1L) - totalRead
            val toRead = minOf(buffer.size.toLong(), remainingPlusOne).toInt()
            if (toRead <= 0) {
                return BoundedReadResult.TooLarge
            }
            val read = inputStream.read(buffer, 0, toRead)
            if (read == -1) {
                break
            }
            totalRead += read
            if (totalRead > maxBytes) {
                return BoundedReadResult.TooLarge
            }
            output.write(buffer, 0, read)
        }
        return BoundedReadResult.Success(output.toByteArray())
    }

    fun validateImageDimensions(width: Int, height: Int): ImageDimensionCheck {
        if (width <= 0 || height <= 0) return ImageDimensionCheck.InvalidDimensions
        if (width > MAX_DIMENSION_PX || height > MAX_DIMENSION_PX) {
            return ImageDimensionCheck.TooLarge
        }
        val totalPixels = width.toLong() * height.toLong()
        return if (totalPixels > MAX_TOTAL_PIXELS) {
            ImageDimensionCheck.TooLarge
        } else {
            ImageDimensionCheck.Valid
        }
    }

    fun validateBodyLength(body: String): Boolean =
        body.length <= MAX_BODY_ASCII_CHARS && body.all { it.code in 0x00..0x7F }
}
