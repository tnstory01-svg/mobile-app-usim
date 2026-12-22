package com.tnstory.mobileappusim.core.model

/** Explicitly classifies how strongly each displayed fact is backed. */
enum class EvidenceLevel {
    CONFIRMED_PLATFORM,
    CONFIRMED_LOCAL,
    USER_REPORTED,
    INFERRED,
    UNVERIFIED,
}
