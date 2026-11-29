package com.mpcs.audit.core.model.glossary

import kotlinx.serialization.Serializable

@Serializable
data class GlossaryTerm(
    val key: String,
    val category: String,
    val textEn: String,
    val textTa: String,
    val reviewed: Boolean,
)

