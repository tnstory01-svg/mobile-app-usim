package com.tnstory.mobileappusim.core.model

/** Non-secret checklist tracking physical USIM continuity expectations. */
data class PhysicalUsimContext(
    val physicalUsimInUse: Boolean = true,
    val beforeServiceChecked: Boolean = false,
    val afterServiceChecked: Boolean = false,
    val keepPhysicalUsimPrimary: Boolean = true,
)
