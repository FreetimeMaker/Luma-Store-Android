package com.freetime.lumastore.data

import android.content.Context
import com.freetime.lumastore.R
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Github
import io.github.jan.supabase.auth.providers.Gitlab
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

@Serializable
data class DeveloperSession(
    val accessToken: String,
    val refreshToken: String?,
    val userId: String,
    val email: String?,
)

@Serializable
data class DeveloperSubmission(
    val id: String,
    val name: String,
    val status: String,
    @SerialName("review_message") val reviewMessage: String? = null,
    val version: String? = null,
    @SerialName("version_code") val versionCode: Long? = null,
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("short_description") val shortDescription: String? = null,
    val description: String? = null,
    val changelog: String? = null,
    @SerialName("repo_url") val repoUrl: String? = null,
    val link: String? = null,
    @SerialName("store_app_id") val storeAppId: String? = null,
    val platforms: JsonElement? = null,
    @SerialName("separate_platform_repos")
    val separatePlatformRepos: Boolean? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("status_updated_at") val statusUpdatedAt: String? = null,
)

@Serializable
data class DeveloperComment(
    val id: String,
    @SerialName("submission_id") val submissionId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("user_id") val userId: String? = null,
)

@Serializable
data class DeveloperNotification(
    val id: String,
    @SerialName("submission_id") val submissionId: String,
    val type: String,
    val title: String,
    val message: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
)

@Serializable
data class DeveloperPlatformArtifact(
    val id: String,
    @SerialName("app_id") val appId: String,
    val platform: String,
    @SerialName("package_type") val packageType: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("file_size_mb") val fileSizeMb: Double? = null,
    @SerialName("linux_package_base") val linuxPackageBase: String? = null,
    val sha256: String? = null,
    @SerialName("artifact_verified_at") val artifactVerifiedAt: String? = null,
    @SerialName("artifact_size_bytes") val artifactSizeBytes: Long? = null,
    @SerialName("repo_url") val repoUrl: String? = null,
    @SerialName("listing_metadata") val listingMetadata: JsonElement? = null,
)

@Serializable
data class DeveloperSecurityScan(
    val id: String,
    @SerialName("submission_id") val submissionId: String,
    val status: String,
    @SerialName("risk_level") val riskLevel: String,
    val provider: String? = null,
    @SerialName("malicious_count") val maliciousCount: Int? = null,
    @SerialName("suspicious_count") val suspiciousCount: Int? = null,
    @SerialName("harmless_count") val harmlessCount: Int? = null,
    @SerialName("undetected_count") val undetectedCount: Int? = null,
    @SerialName("virus_total_permalink")
    val virusTotalPermalink: String? = null,
    @SerialName("error_message") val errorMessage: String? = null,
    @SerialName("scanned_at") val scannedAt: String? = null,
)

@Serializable
data class DeveloperDownloadStats(
    @SerialName("app_id") val appId: String,
    val total: Long? = null,
    val today: Long? = null,
    @SerialName("this_month") val thisMonth: Long? = null,
    @SerialName("this_year") val thisYear: Long? = null,
)

@Serializable
data class DeveloperPublishedApp(val id: String, val name: String? = null) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: id
}

data class DeveloperAnalytics(
    val apps: List<DeveloperPublishedApp>?,
    val stats: Map<String, DeveloperDownloadStats>?,
) {
    fun totalFor(metric: (DeveloperDownloadStats) -> Long?): Long? {
        val publishedApps = apps?.takeIf { it.isNotEmpty() } ?: return null
        return publishedApps.sumOf { app ->
            stats?.get(app.id)?.let(metric) ?: return null
        }
    }
}

@Serializable
data class DeveloperProfileSettings(
    @SerialName("developer_id") val developerId: String,
    @SerialName("display_name") val displayName: String? = null,
    val bio: String? = null,
    @SerialName("website_url") val websiteUrl: String? = null,
    @SerialName("github_url") val githubUrl: String? = null,
    @SerialName("gitlab_url") val gitlabUrl: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val verified: Boolean = false,
)

@Serializable
data class DeveloperFundingSettings(
    @SerialName("developer_id") val developerId: String,
    @SerialName("donate_url") val donateUrl: String? = null,
    val liberapay: String? = null,
    val opencollective: String? = null,
    @SerialName("crypto_addresses")
    val cryptoAddresses: JsonObject = JsonObject(emptyMap()),
)

@Serializable
internal data class DeveloperProfileUpdate(
    @SerialName("developer_id") val developerId: String,
    @SerialName("display_name") val displayName: String,
    val bio: String? = null,
    @SerialName("website_url") val websiteUrl: String? = null,
    @SerialName("github_url") val githubUrl: String? = null,
    @SerialName("gitlab_url") val gitlabUrl: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
private data class DeveloperFundingUpdate(
    @SerialName("developer_id") val developerId: String,
    @SerialName("donate_url") val donateUrl: String? = null,
    val liberapay: String? = null,
    val opencollective: String? = null,
    val bitcoin: String? = null,
    val litecoin: String? = null,
    @SerialName("crypto_addresses") val cryptoAddresses: JsonObject,
)

@Serializable
private data class DeveloperProfileRef(
    @SerialName("developer_id") val developerId: String,
)

@Serializable
private data class StoreAppSubmissionRef(
    val id: String? = null,
    @SerialName("luma_submission_id") val lumaSubmissionId: String? = null,
)

data class DeveloperDashboard(
    val submissions: List<DeveloperSubmission>,
    val comments: List<DeveloperComment>,
    val notifications: List<DeveloperNotification>,
    val artifacts: Map<String, List<DeveloperPlatformArtifact>> = emptyMap(),
    val scans: Map<String, DeveloperSecurityScan> = emptyMap(),
    val submissionStoreIds: Map<String, String> = emptyMap(),
    val analytics: DeveloperAnalytics,
)

class DeveloperRepository(context: Context) {
    private val appContext = context.applicationContext

    fun sessionFlow(): Flow<DeveloperSession?> =
        supabase.auth.sessionStatus.map { status ->
            when (status) {
                is SessionStatus.Authenticated ->
                    status.session.toDeveloperSession()
                is SessionStatus.NotAuthenticated -> null
                is SessionStatus.RefreshFailure ->
                    supabase.auth.currentSessionOrNull()?.toDeveloperSession()
                SessionStatus.Initializing ->
                    supabase.auth.currentSessionOrNull()?.toDeveloperSession()
            }
        }

    suspend fun savedSession(): DeveloperSession? {
        supabase.auth.awaitInitialization()
        return supabase.auth.currentSessionOrNull()?.toDeveloperSession()
    }

    suspend fun signInWithGoogle() {
        supabase.auth.signInWith(Google, redirectUrl = OAUTH_REDIRECT_URL)
    }

    suspend fun signInWithEmail(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signUpWithEmail(email: String, password: String) {
        supabase.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signInWithGitHub() {
        supabase.auth.signInWith(Github, redirectUrl = OAUTH_REDIRECT_URL)
    }

    suspend fun signInWithGitLab() {
        supabase.auth.signInWith(Gitlab, redirectUrl = OAUTH_REDIRECT_URL)
    }

    suspend fun currentSession(): DeveloperSession? =
        supabase.auth.currentSessionOrNull()?.toDeveloperSession()

    suspend fun signOut() {
        supabase.auth.signOut()
    }

    fun newAvatarUrl(session: DeveloperSession, extension: String): String {
        requireJpegAvatar(extension)
        return versionedAvatarUrl(
            supabase.storage["developer-avatars"].publicUrl(""),
            session.userId,
        )
    }

    suspend fun uploadAvatar(
        session: DeveloperSession,
        bytes: ByteArray,
        extension: String,
        avatarUrl: String = newAvatarUrl(session, extension),
    ): String {
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) {
            "Profile image must be between 1 byte and 5 MB."
        }
        requireJpegAvatar(extension)
        requireCurrentUser(session)
        val bucket = supabase.storage["developer-avatars"]
        val path =
            requireNotNull(
                ownedAvatarPath(
                    bucket.publicUrl(""),
                    session.userId,
                    avatarUrl,
                ),
            ) {
                "Avatar access denied"
            }
        require(path == "${session.userId}/avatar.jpg") {
            "Avatar access denied: upload requires the fixed JPEG object path."
        }
        bucket.upload(path, bytes) {
            contentType = ContentType.Image.JPEG
            upsert = true
            // Storage 3.9 exposes cache control through request overrides, not
            // a cacheControl property.
            httpOverride { headers["Cache-Control"] = "max-age=60" }
        }
        return avatarUrl
    }

    /**
     * Call only after the profile no longer references this avatar. Failures
     * propagate.
     */
    suspend fun removeAvatar(session: DeveloperSession, avatarUrl: String) {
        requireCurrentUser(session)
        val bucket = supabase.storage["developer-avatars"]
        val path =
            ownedAvatarPath(bucket.publicUrl(""), session.userId, avatarUrl)
                ?: return
        bucket.delete(listOf(path))
    }

    suspend fun loadProfile(
        session: DeveloperSession,
    ): DeveloperProfileSettings? {
        requireCurrentUser(session)
        return supabase
            .from("luma_developer_profiles")
            .select {
                filter { eq("developer_id", session.userId) }
                limit(1)
            }
            .decodeList<DeveloperProfileSettings>()
            .firstOrNull()
    }

    suspend fun saveProfile(
        session: DeveloperSession,
        displayName: String,
        bio: String,
        websiteUrl: String,
        githubUrl: String,
        gitlabUrl: String,
        avatarUrl: String,
    ) {
        val existing = loadProfile(session)
        val payload =
            developerProfilePayload(
                DeveloperProfileUpdate(
                    developerId = session.userId,
                    displayName = displayName.trim(),
                    bio = bio.trim().ifBlank { null },
                    websiteUrl = websiteUrl.trim().ifBlank { null },
                    githubUrl = githubUrl.trim().ifBlank { null },
                    gitlabUrl = gitlabUrl.trim().ifBlank { null },
                    avatarUrl = avatarUrl.trim().ifBlank { null },
                ),
                creating = existing == null,
            )
        // Recheck after the profile lookup: the user may have signed out or
        // switched accounts.
        requireCurrentUser(session)
        if (existing == null) {
            supabase.from("luma_developer_profiles").insert(payload)
        } else {
            supabase
                .from("luma_developer_profiles")
                .update(payload) {
                    select()
                    filter { eq("developer_id", session.userId) }
                }
                .decodeSingle<DeveloperProfileSettings>()
        }
    }

    suspend fun loadFunding(
        session: DeveloperSession,
    ): DeveloperFundingSettings? {
        requireCurrentUser(session)
        return supabase
            .from("luma_developer_funding")
            .select {
                filter { eq("developer_id", session.userId) }
                limit(1)
            }
            .decodeList<DeveloperFundingSettings>()
            .firstOrNull()
    }

    suspend fun saveFunding(
        session: DeveloperSession,
        donateUrl: String,
        liberapay: String,
        openCollective: String,
        cryptoAddresses: Map<String, String>,
    ) {
        requireCurrentUser(session)
        val cleaned =
            JsonObject(
                cryptoAddresses
                    .filterValues { it.isNotBlank() }
                    .mapValues { JsonPrimitive(it.value.trim()) },
            )
        supabase.from("luma_developer_funding").upsert(
            DeveloperFundingUpdate(
                developerId = session.userId,
                donateUrl = donateUrl.trim().ifBlank { null },
                liberapay = liberapay.trim().ifBlank { null },
                opencollective = openCollective.trim().ifBlank { null },
                bitcoin =
                    cryptoAddresses["bitcoin::Bitcoin"]?.trim()?.ifBlank {
                        null
                    },
                litecoin =
                    cryptoAddresses["litecoin::Litecoin"]?.trim()?.ifBlank {
                        null
                    },
                cryptoAddresses = cleaned,
            ),
        ) {
            onConflict = "developer_id"
        }
    }

    suspend fun isDeveloper(session: DeveloperSession): Boolean = runCatching {
        supabase
            .from("luma_developer_profiles")
            .select(columns = Columns.list("developer_id")) {
                filter { eq("developer_id", session.userId) }
                limit(1)
            }
            .decodeList<DeveloperProfileRef>()
            .isNotEmpty()
    }
        .getOrDefault(false)

    private suspend fun loadAnalytics(
        session: DeveloperSession,
    ): DeveloperAnalytics {
        requireCurrentUser(session)
        val apps = analyticsQuery {
            buildList {
                var offset = 0L
                while (true) {
                    val page =
                        supabase
                            .from("store_apps")
                            .select(Columns.list("id", "name")) {
                                filter {
                                    eq("developer_id", session.userId)
                                    exact("archived_at", null)
                                }
                                order("id", Order.ASCENDING)
                                range(offset, offset + 99)
                            }
                            .decodeList<DeveloperPublishedApp>()
                    if (page.isEmpty()) break
                    addAll(page)
                    offset += page.size
                }
            }
                .sortedBy { it.displayName.lowercase() }
        }
        requireCurrentUser(session)
        val stats = analyticsQuery {
            supabase.postgrest
                .rpc("get_my_luma_download_stats")
                .decodeList<DeveloperDownloadStats>()
                .associateBy { it.appId }
        }
        requireCurrentUser(session)
        return DeveloperAnalytics(apps, stats)
    }

    private suspend fun <T> analyticsQuery(query: suspend () -> T): T? =
        try {
            query()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    suspend fun loadDashboard(session: DeveloperSession): DeveloperDashboard {
        val submissions = loadSubmissions(session)
        val analytics = loadAnalytics(session)
        if (submissions.isEmpty()) {
            return DeveloperDashboard(
                emptyList(),
                emptyList(),
                loadNotifications(session),
                analytics = analytics,
            )
        }
        val storeRefs = runCatching {
            supabase
                .from("store_apps")
                .select(columns = Columns.list("id", "luma_submission_id")) {
                    filter {
                        isIn("luma_submission_id", submissions.map { it.id })
                    }
                }
                .decodeList<StoreAppSubmissionRef>()
        }
            .getOrDefault(emptyList())
        val submissionStoreIds =
            storeRefs
                .mapNotNull { ref ->
                    val storeId = ref.id ?: return@mapNotNull null
                    ref.lumaSubmissionId?.let { it to storeId }
                }
                .toMap()
        val appIds =
            (submissions.mapNotNull { it.storeAppId } +
                    storeRefs.mapNotNull { it.id })
                .distinct()
        val artifacts: Map<String, List<DeveloperPlatformArtifact>> =
            if (appIds.isEmpty()) {
                emptyMap()
            } else {
                runCatching {
                        supabase
                            .from("store_app_platforms")
                            .select(
                                columns =
                                    Columns.list(
                                        "id",
                                        "app_id",
                                        "platform",
                                        "package_type",
                                        "download_url",
                                        "file_size_mb",
                                        "linux_package_base",
                                        "sha256",
                                        "artifact_verified_at",
                                        "artifact_size_bytes",
                                        "repo_url",
                                        "listing_metadata",
                                    ),
                            ) {
                                filter { isIn("app_id", appIds) }
                            }
                            .decodeList<DeveloperPlatformArtifact>()
                            .groupBy { it.appId }
                    }
                    .getOrDefault(emptyMap())
            }
        val scans: Map<String, DeveloperSecurityScan> = runCatching {
            supabase
                .from("luma_security_scans")
                .select(
                    columns =
                        Columns.list(
                            "id",
                            "submission_id",
                            "status",
                            "risk_level",
                            "provider",
                            "malicious_count",
                            "suspicious_count",
                            "harmless_count",
                            "undetected_count",
                            "virus_total_permalink",
                            "error_message",
                            "scanned_at",
                        ),
                ) {
                    filter { isIn("submission_id", submissions.map { it.id }) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<DeveloperSecurityScan>()
                .groupBy { it.submissionId }
                .mapValues { it.value.first() }
        }
            .getOrDefault(emptyMap())
        return DeveloperDashboard(
            submissions,
            loadComments(submissions.map { it.id }),
            loadNotifications(session),
            artifacts,
            scans,
            submissionStoreIds,
            analytics,
        )
    }

    suspend fun removeSubmission(submission: DeveloperSubmission) {
        val userId =
            supabase.auth.currentUserOrNull()?.id
                ?: error("Authentication required")
        if (submission.status == "Approved") {
            val appId =
                submission.storeAppId
                    ?: error("Published app could not be found.")
            val now =
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }
                    .format(Date())
            supabase.from("store_apps").update(
                {
                    set("archived_at", now)
                    set("updated_at", now)
                },
            ) {
                filter {
                    eq("id", appId)
                    eq("developer_id", userId)
                }
            }
            supabase.from("luma_submissions").update(
                {
                    set("status", "Archived")
                    set("status_updated_at", now)
                },
            ) {
                filter {
                    eq("id", submission.id)
                    eq("user_id", userId)
                }
            }
        } else {
            require(
                submission.status in
                    setOf(
                        "Draft",
                        "Pending",
                        "In Review",
                        "Changes Requested",
                        "Rejected",
                    ),
            ) {
                "This submission cannot be removed."
            }
            supabase.from("luma_submissions").delete {
                filter {
                    eq("id", submission.id)
                    eq("user_id", userId)
                }
            }
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        val now =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date())
        supabase.from("luma_developer_notifications").update(
            {
                set("read_at", now)
            },
        ) {
            filter { eq("id", notificationId) }
        }
    }

    private suspend fun loadSubmissions(
        session: DeveloperSession,
    ): List<DeveloperSubmission> {
        val submissions: List<DeveloperSubmission> =
            supabase
                .from("luma_submissions")
                .select(
                    columns =
                        Columns.list(
                            "id",
                            "name",
                            "status",
                            "review_message",
                            "version",
                            "version_code",
                            "package_name",
                            "short_description",
                            "description",
                            "changelog",
                            "repo_url",
                            "link",
                            "store_app_id",
                            "platforms",
                            "separate_platform_repos",
                            "submitted_at",
                            "status_updated_at",
                        ),
                ) {
                    filter { eq("user_id", session.userId) }
                    order("submitted_at", Order.DESCENDING)
                }
                .decodeList()

        val canonicalSubmissionIds =
            supabase
                .from("store_apps")
                .select(columns = Columns.list("luma_submission_id"))
                .decodeList<StoreAppSubmissionRef>()
                .mapNotNull { it.lumaSubmissionId }
                .toSet()

        val canonicalSubmissions = submissions.filter { submission ->
            submission.status != "Approved" ||
                submission.id in canonicalSubmissionIds
        }

        val seenApprovedApps = mutableSetOf<String>()
        return canonicalSubmissions.filter { submission ->
            if (submission.status != "Approved") return@filter true

            val appKey =
                submission.packageName?.trim()?.lowercase()?.takeIf {
                    it.isNotEmpty()
                } ?: submission.name.trim().lowercase()

            seenApprovedApps.add(appKey)
        }
    }

    private suspend fun loadComments(
        submissionIds: List<String>,
    ): List<DeveloperComment> =
        supabase
            .from("luma_review_comments")
            .select(
                columns =
                    Columns.list(
                        "id",
                        "submission_id",
                        "body",
                        "created_at",
                        "user_id",
                    ),
            ) {
                filter { isIn("submission_id", submissionIds) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList()

    private suspend fun loadNotifications(
        session: DeveloperSession,
    ): List<DeveloperNotification> =
        supabase
            .from("luma_developer_notifications")
            .select(
                columns =
                    Columns.list(
                        "id",
                        "submission_id",
                        "type",
                        "title",
                        "message",
                        "created_at",
                        "read_at",
                    ),
            ) {
                filter {
                    eq("user_id", session.userId)
                    exact("read_at", null)
                }
                order("created_at", Order.DESCENDING)
                limit(100)
            }
            .decodeList()

    private suspend fun requireCurrentUser(expected: DeveloperSession) {
        val auth = supabase.auth
        auth.awaitInitialization()
        fun checkCurrentUser() {
            if (
                !developerIdentityMatches(
                    expected.userId,
                    auth.currentSessionOrNull()?.user?.id,
                )
            ) {
                throw DeveloperSessionRequiredException(
                    appContext.getString(R.string.developer_error_session),
                )
            }
        }
        checkCurrentUser()
        // Never import or send the editor's captured access/refresh tokens.
        val serverUser =
            try {
                auth.retrieveUserForCurrentSession(false)
            } catch (failure: RestException) {
                if (failure.statusCode != 401) throw failure
                checkCurrentUser()
                auth.refreshCurrentSession()
                checkCurrentUser()
                auth.retrieveUserForCurrentSession(false)
            }
        checkCurrentUser()
        if (!developerIdentityMatches(expected.userId, serverUser.id)) {
            throw DeveloperSessionRequiredException(
                appContext.getString(R.string.developer_error_session),
            )
        }
    }

    private fun io.github.jan.supabase.auth.user.UserSession
        .toDeveloperSession(): DeveloperSession {
        val currentUser =
            user
                ?: error(
                    appContext.getString(
                        R.string.supabase_session_missing_user,
                    ),
                )
        return DeveloperSession(
            accessToken,
            refreshToken,
            currentUser.id,
            currentUser.email,
        )
    }

    companion object {
        private const val OAUTH_REDIRECT_URL = "lumastore://auth"
    }
}

internal fun developerIdentityMatches(
    expectedUserId: String,
    actualUserId: String?,
): Boolean = expectedUserId.isNotBlank() && expectedUserId == actualUserId

private val developerProfileJson = Json { encodeDefaults = true }

internal fun developerProfilePayload(
    update: DeveloperProfileUpdate,
    creating: Boolean,
): JsonObject {
    val fields = developerProfileJson.encodeToJsonElement(update).jsonObject
    // An insert racing another create must fail, not upsert and reset a
    // verified row.
    return if (creating)
        JsonObject(fields + ("verified" to JsonPrimitive(false)))
    else fields
}

internal fun requireJpegAvatar(extension: String) {
    require(extension.lowercase(Locale.ROOT) in setOf("jpg", "jpeg")) {
        "Unsupported profile image format. Choose JPEG."
    }
}

internal fun versionedAvatarUrl(
    publicBucketUrl: String,
    userId: String,
): String {
    require(userId.matches(Regex("[A-Za-z0-9_-]+"))) { "Invalid avatar owner." }
    return "${publicBucketUrl.trimEnd('/')}/$userId/avatar.jpg?v=${java.util.UUID.randomUUID()}"
}

/**
 * Accepts fixed and legacy UUID avatar paths for cleanup; uploads enforce the
 * fixed JPEG path separately.
 */
internal fun ownedAvatarPath(
    publicBucketUrl: String,
    userId: String,
    avatarUrl: String,
): String? {
    val base = java.net.URI(publicBucketUrl.trimEnd('/') + "/")
    val url =
        try {
            java.net.URI(avatarUrl)
        } catch (_: java.net.URISyntaxException) {
            return null
        }
    if (url.scheme != base.scheme || url.rawAuthority != base.rawAuthority)
        return null
    val prefix = base.rawPath
    if (!url.rawPath.orEmpty().startsWith(prefix)) return null
    val path = url.rawPath.removePrefix(prefix)
    // No decoding: encoded separators, dot segments and double encoding must
    // never
    // turn an untrusted URL into a different storage key on the server.
    require(userId.matches(Regex("[A-Za-z0-9_-]+"))) { "Invalid avatar owner." }
    require(path.substringBefore('/') == userId) {
        "Avatar access denied: different owner."
    }
    val filename = path.removePrefix("$userId/")
    require(
        Regex(
                "avatar(?:-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})?\\.(jpg|png|webp)",
            )
            .matches(filename) &&
            url.rawFragment == null &&
            url.rawUserInfo == null,
    ) {
        "Avatar access denied: non-canonical object path."
    }
    return path
}
