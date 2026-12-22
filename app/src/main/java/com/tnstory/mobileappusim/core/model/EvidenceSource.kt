package com.tnstory.mobileappusim.core.model

/** Identifies the originating subsystem for every state transition or recovery message. */
enum class EvidenceSource {
    ANDROID_FEATURE,
    EUICC_MANAGER,
    ANDROID_CALLBACK,
    FRAMEWORK_ACTIVITY_RETURN,
    LOCAL_PARSER,
    LOCAL_DECODER,
    LOCAL_COMPONENT,
    USER_REPORT,
    NONE,
}
