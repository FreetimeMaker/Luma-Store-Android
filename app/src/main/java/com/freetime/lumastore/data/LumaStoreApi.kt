package com.freetime.lumastore.data

import io.github.jan.supabase.auth.auth
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AppRatingSummary(val average: Double, val count: Int)

data class PublicAppReview(
    val rating: Int,
    val reviewText: String,
    val updatedAt: String?,
)

data class MyAppRating(
    val rating: Int?,
    val reviewText: String?,
    val updatedAt: String?,
)

data class AccountRating(
    val appId: String,
    val packageName: String?,
    val appName: String,
    val rating: Int,
    val reviewText: String?,
    val updatedAt: String?,
)

data class FavoriteApp(
    val appId: String,
    val packageName: String?,
    val appName: String,
    val iconUrl: String?,
    val createdAt: String?,
)

data class DeveloperProfileApp(
    val id: String,
    val packageName: String?,
    val name: String,
    val iconUrl: String?,
    val summary: String?,
)

data class DeveloperFunding(
    val donateUrl: String?,
    val liberapay: String?,
    val openCollective: String?,
    val cryptoAddresses: Map<String, String>,
)

data class PublicDeveloperProfile(
    val developerId: String,
    val displayName: String,
    val bio: String?,
    val websiteUrl: String?,
    val githubUrl: String?,
    val gitlabUrl: String?,
    val avatarUrl: String?,
    val verified: Boolean,
    val funding: DeveloperFunding?,
    val apps: List<DeveloperProfileApp>,
)

object LumaStoreApi {
    private const val BASE_URL = "https://api.free-time.me/v2/lumastore"

    suspend fun appDetails(identifier: String): JSONObject =
        request("GET", "/apps/${encode(identifier)}")

    suspend fun developerProfile(identifier: String): PublicDeveloperProfile {
        val json = request("GET", "/developers/" + encode(identifier))
        val rows = json.optJSONArray("apps") ?: JSONArray()
        val apps = buildList {
            for (index in 0 until rows.length()) {
                val app = rows.optJSONObject(index) ?: continue
                add(
                    DeveloperProfileApp(
                        id = app.optString("id"),
                        packageName =
                            app.optString("package_name").takeIf {
                                it.isNotBlank()
                            },
                        name =
                            app.optString("name").ifBlank {
                                app.optString("id")
                            },
                        iconUrl =
                            app.optString("icon_url").takeIf {
                                it.isNotBlank()
                            },
                        summary =
                            app.optString("short_description").takeIf {
                                it.isNotBlank()
                            },
                    ),
                )
            }
        }
        val fundingJson = json.optJSONObject("funding")
        val cryptoJson = fundingJson?.optJSONObject("crypto_addresses")
        val crypto = buildMap {
            cryptoJson?.keys()?.forEach { key ->
                cryptoJson
                    .optString(key)
                    .takeIf { it.isNotBlank() }
                    ?.let { put(key, it) }
            }
        }
        return PublicDeveloperProfile(
            developerId = json.optString("developer_id"),
            displayName =
                json.optString("display_name").ifBlank { "Developer" },
            bio = json.optString("bio").takeIf { it.isNotBlank() },
            websiteUrl =
                json.optString("website_url").takeIf { it.isNotBlank() },
            githubUrl = json.optString("github_url").takeIf { it.isNotBlank() },
            gitlabUrl = json.optString("gitlab_url").takeIf { it.isNotBlank() },
            avatarUrl = json.optString("avatar_url").takeIf { it.isNotBlank() },
            verified = json.optBoolean("verified", false),
            funding =
                fundingJson?.let {
                    DeveloperFunding(
                        donateUrl =
                            it.optString("donate_url").takeIf { value ->
                                value.isNotBlank()
                            },
                        liberapay =
                            it.optString("liberapay").takeIf { value ->
                                value.isNotBlank()
                            },
                        openCollective =
                            it.optString("opencollective").takeIf { value ->
                                value.isNotBlank()
                            },
                        cryptoAddresses = crypto,
                    )
                },
            apps = apps,
        )
    }

    suspend fun ratings(identifier: String): AppRatingSummary {
        val json = request("GET", "/apps/${encode(identifier)}/ratings")
        return AppRatingSummary(
            json.optDouble("average", 0.0),
            json.optInt("count", 0),
        )
    }

    suspend fun publicReviews(
        identifier: String,
        sort: String = "newest",
    ): List<PublicAppReview> {
        val array =
            requestArray(
                "GET",
                "/apps/${encode(identifier)}/reviews?sort=${encode(sort)}",
            )
        return buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                val text = row.optString("review_text").trim()
                if (text.isBlank()) continue
                add(
                    PublicAppReview(
                        rating = row.optInt("rating").coerceIn(1, 5),
                        reviewText = text,
                        updatedAt =
                            row.optString("updated_at").takeIf {
                                it.isNotBlank()
                            },
                    ),
                )
            }
        }
    }

    suspend fun myRating(identifier: String): MyAppRating {
        val json =
            request(
                "GET",
                "/apps/${encode(identifier)}/rating/me",
                authenticated = true,
            )
        return MyAppRating(
            if (json.isNull("rating")) null else json.optInt("rating"),
            json.optString("review_text").takeIf { it.isNotBlank() },
            json.optString("updated_at").takeIf { it.isNotBlank() },
        )
    }

    suspend fun setMyRating(
        identifier: String,
        rating: Int,
        reviewText: String? = null,
    ): MyAppRating {
        val review = normalizedStoreReview(rating, reviewText)
        val body =
            JSONObject()
                .put("rating", rating)
                .put("review_text", review)
                .toString()
        val json =
            request(
                "PUT",
                "/apps/${encode(identifier)}/rating/me",
                body,
                authenticated = true,
            )
        return MyAppRating(
            json.optInt("rating"),
            json.optString("review_text").takeIf { it.isNotBlank() },
            json.optString("updated_at").takeIf { it.isNotBlank() },
        )
    }

    suspend fun myRatings(): List<AccountRating> {
        val array = requestArray("GET", "/ratings/me", authenticated = true)
        return buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                val app = row.optJSONObject("app")
                add(
                    AccountRating(
                        row.optString("app_id"),
                        app?.optString("package_name")?.takeIf {
                            it.isNotBlank()
                        },
                        app?.optString("name")?.takeIf { it.isNotBlank() }
                            ?: row.optString("app_id"),
                        row.optInt("rating"),
                        row.optString("review_text").takeIf { it.isNotBlank() },
                        row.optString("updated_at").takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
    }

    suspend fun isFavorite(identifier: String): Boolean =
        request(
                "GET",
                "/apps/${encode(identifier)}/favorite/me",
                authenticated = true,
            )
            .optBoolean("favorite", false)

    suspend fun addFavorite(identifier: String) {
        request(
            "PUT",
            "/apps/${encode(identifier)}/favorite/me",
            authenticated = true,
        )
    }

    suspend fun removeFavorite(identifier: String) {
        request(
            "DELETE",
            "/apps/${encode(identifier)}/favorite/me",
            authenticated = true,
            allowEmpty = true,
        )
    }

    suspend fun myFavorites(): List<FavoriteApp> {
        val array = requestArray("GET", "/favorites/me", authenticated = true)
        return buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                val app = row.optJSONObject("app")
                add(
                    FavoriteApp(
                        appId = row.optString("app_id"),
                        packageName =
                            app?.optString("package_name")?.takeIf {
                                it.isNotBlank()
                            },
                        appName =
                            app?.optString("name")?.takeIf { it.isNotBlank() }
                                ?: row.optString("app_id"),
                        iconUrl =
                            app?.optString("icon_url")?.takeIf {
                                it.isNotBlank()
                            },
                        createdAt =
                            row.optString("created_at").takeIf {
                                it.isNotBlank()
                            },
                    ),
                )
            }
        }
    }

    suspend fun deleteMyRating(identifier: String) {
        request(
            "DELETE",
            "/apps/${encode(identifier)}/rating/me",
            authenticated = true,
            allowEmpty = true,
        )
    }

    private suspend fun requestArray(
        method: String,
        path: String,
        authenticated: Boolean = false,
    ): JSONArray =
        withContext(Dispatchers.IO) {
            val connection =
                URL(BASE_URL + path).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.setRequestProperty("Accept", "application/json")
                if (authenticated) {
                    supabase.auth.awaitInitialization()
                    val session =
                        supabase.auth.currentSessionOrNull()
                            ?: error("Authentication required")
                    connection.setRequestProperty(
                        "Authorization",
                        "Bearer ${session.accessToken.trim()}",
                    )
                }
                val code = connection.responseCode
                val text =
                    (if (code in 200..299) connection.inputStream
                        else connection.errorStream)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                if (code !in 200..299) throw apiFailure(code, text)
                JSONArray(text)
            } finally {
                connection.disconnect()
            }
        }

    private suspend fun request(
        method: String,
        path: String,
        body: String? = null,
        authenticated: Boolean = false,
        allowEmpty: Boolean = false,
    ): JSONObject =
        withContext(Dispatchers.IO) {
            val connection =
                URL(BASE_URL + path).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.setRequestProperty("Accept", "application/json")
                if (authenticated) {
                    supabase.auth.awaitInitialization()
                    val session =
                        supabase.auth.currentSessionOrNull()
                            ?: error("Authentication required")
                    val accessToken = session.accessToken.trim()
                    check(accessToken.isNotBlank()) {
                        "Authentication required"
                    }
                    connection.setRequestProperty(
                        "Authorization",
                        "Bearer $accessToken",
                    )
                }
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty(
                        "Content-Type",
                        "application/json",
                    )
                    connection.outputStream.bufferedWriter().use {
                        it.write(body)
                    }
                }
                val code = connection.responseCode
                val text =
                    (if (code in 200..299) connection.inputStream
                        else connection.errorStream)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                if (code !in 200..299) throw apiFailure(code, text)
                if (text.isBlank() && allowEmpty) JSONObject()
                else JSONObject(text)
            } finally {
                connection.disconnect()
            }
        }

    private fun apiFailure(code: Int, text: String): IllegalStateException {
        val message = runCatching {
            JSONObject(text).optString("message")
        }
            .getOrNull()
        return IllegalStateException(
            message?.takeIf { it.isNotBlank() }
                ?: "Luma Store API request failed ($code)",
        )
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
            .replace("+", "%20")
}

internal fun normalizedStoreReview(rating: Int, review: String?): String {
    require(rating in 1..5) { "rating must be an integer from 1 to 5" }
    return review
        .orEmpty()
        .trim { it.isWhitespace() || it == '\uFEFF' }
        .also {
            require(it.length <= 2000) {
                "review_text must be 2000 characters or fewer"
            }
        }
}
