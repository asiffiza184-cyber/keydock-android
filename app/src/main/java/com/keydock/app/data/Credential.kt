package com.keydock.app.data

enum class Provider(val displayName: String) {
    GITHUB("GitHub"),
    RENDER("Render")
}

data class Credential(
    val id: String,
    val provider: Provider,
    val label: String,
    val secret: String,
    val createdAt: Long,
    val verificationStatus: String = "NOT_VERIFIED",
    val accountName: String? = null,
    val accountLogin: String? = null,
    val accountId: String? = null,
    val accountDetails: String? = null,
    val lastVerifiedAt: Long? = null,
    val primaryCount: Int? = null,
    val secondaryCount: Int? = null,
    val tertiaryCount: Int? = null,
    val primaryLabel: String? = null,
    val secondaryLabel: String? = null,
    val tertiaryLabel: String? = null,
    val permissions: String? = null,
    val rateLimitRemaining: Int? = null,
    val rateLimitReset: Long? = null,
    val lastMessage: String? = null
)
