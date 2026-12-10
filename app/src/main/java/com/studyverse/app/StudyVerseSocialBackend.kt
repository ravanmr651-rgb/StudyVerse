package com.studyverse.app

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class StudyFeedPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val username: String,
    val body: String,
    val imagePath: String?,
    val imageUrl: String?,
    val createdAt: String,
    val likes: Int,
    val comments: Int,
    val views: Int,
    val likedByMe: Boolean
)

data class StudyPostComment(
    val id: String,
    val userId: String,
    val authorName: String,
    val username: String,
    val body: String,
    val createdAt: String
)

/**
 * Notes feed backend. Files are stored in a private bucket and delivered with short-lived
 * signed URLs. Table and object policies are defined in backend/supabase/schema.sql.
 */
object StudyVerseSocialBackend {
    private const val BUCKET = "studyverse-notes"
    private val baseUrl get() = StudyVerseBackend.projectUrl
    private val apiKey get() = StudyVerseBackend.publicKey

    private fun request(
        method: String,
        path: String,
        token: String,
        json: JSONObject? = null,
        raw: ByteArray? = null,
        contentType: String = "application/json",
        prefer: String? = null
    ): String {
        check(baseUrl.startsWith("https://") && apiKey.isNotBlank()) {
            "Cloud sharing is not connected. Configure the StudyVerse Supabase project first."
        }
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", contentType)
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (!prefer.isNullOrBlank()) setRequestProperty("Prefer", prefer)
            if (json != null || raw != null) doOutput = true
        }
        try {
            if (json != null) connection.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
            if (raw != null) connection.outputStream.use { it.write(raw) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val reason = runCatching { JSONObject(response).optString("message").ifBlank { JSONObject(response).optString("error_description") } }.getOrDefault("")
                throw IllegalStateException("Cloud error $code: ${reason.ifBlank { response }.take(220)}")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    fun uploadImage(userId: String, bytes: ByteArray, mimeType: String, token: String): String {
        require(bytes.isNotEmpty()) { "Choose a photo first." }
        require(bytes.size <= 5 * 1024 * 1024) { "The compressed photo must be under 5 MB." }
        require(mimeType == "image/jpeg" || mimeType == "image/png" || mimeType == "image/webp") { "Only JPG, PNG or WebP images are supported." }
        val extension = when (mimeType) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val path = "$userId/${UUID.randomUUID()}.$extension"
        val encodedPath = path.split("/").joinToString("/") { Uri.encode(it) }
        request(
            "POST", "/storage/v1/object/$BUCKET/$encodedPath", token,
            raw = bytes, contentType = mimeType
        )
        return path
    }

    private fun signedImageUrl(path: String, token: String): String {
        val encodedPath = path.split("/").joinToString("/") { Uri.encode(it) }
        val response = JSONObject(
            request(
                "POST", "/storage/v1/object/sign/$BUCKET/$encodedPath", token,
                JSONObject().put("expiresIn", 3600)
            )
        )
        val signed = response.optString("signedURL").ifBlank { response.optString("signedUrl") }
        check(signed.isNotBlank()) { "Storage did not return a signed image URL." }
        return if (signed.startsWith("https://")) signed else "$baseUrl/storage/v1${if (signed.startsWith("/")) signed else "/$signed"}"
    }

    fun createPost(userId: String, body: String, imagePath: String?, token: String) {
        require(body.isNotBlank() || !imagePath.isNullOrBlank()) { "Write a note or attach a photo." }
        val payload = JSONObject()
            .put("author_id", userId)
            .put("body", body.trim())
            .put("image_path", imagePath ?: JSONObject.NULL)
        request("POST", "/rest/v1/study_posts", token, payload, prefer = "return=minimal")
    }

    fun getFeed(userId: String, token: String): List<StudyFeedPost> {
        val select = "id,author_id,body,image_path,created_at,profiles(display_name,username),post_likes(user_id),post_views(user_id),post_comments(id)"
        val raw = request("GET", "/rest/v1/study_posts?select=$select&order=created_at.desc&limit=40", token)
        val rows = JSONArray(raw)
        val result = ArrayList<StudyFeedPost>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val profile = row.optJSONObject("profiles")
            val authorId = row.optString("author_id")
            val likes = row.optJSONArray("post_likes") ?: JSONArray()
            val views = row.optJSONArray("post_views") ?: JSONArray()
            val comments = row.optJSONArray("post_comments") ?: JSONArray()
            var liked = false
            for (j in 0 until likes.length()) {
                if (likes.optJSONObject(j)?.optString("user_id") == userId) { liked = true; break }
            }
            val imagePath = row.optString("image_path").takeIf { it.isNotBlank() && it != "null" }
            val imageUrl = imagePath?.let { runCatching { signedImageUrl(it, token) }.getOrNull() }
            result += StudyFeedPost(
                id = row.optString("id"),
                authorId = authorId,
                authorName = profile?.optString("display_name")?.takeIf { it.isNotBlank() } ?: "Student",
                username = profile?.optString("username")?.takeIf { it.isNotBlank() } ?: "student",
                body = row.optString("body"),
                imagePath = imagePath,
                imageUrl = imageUrl,
                createdAt = row.optString("created_at"),
                likes = likes.length(),
                comments = comments.length(),
                views = views.length(),
                likedByMe = liked
            )
        }
        return result
    }

    fun toggleLike(postId: String, userId: String, liked: Boolean, token: String) {
        val post = Uri.encode(postId)
        val user = Uri.encode(userId)
        if (liked) {
            request("DELETE", "/rest/v1/post_likes?post_id=eq.$post&user_id=eq.$user", token)
        } else {
            request(
                "POST", "/rest/v1/post_likes", token,
                JSONObject().put("post_id", postId).put("user_id", userId),
                prefer = "resolution=ignore-duplicates,return=minimal"
            )
        }
    }

    fun recordView(postId: String, userId: String, token: String) {
        request(
            "POST", "/rest/v1/post_views", token,
            JSONObject().put("post_id", postId).put("user_id", userId),
            prefer = "resolution=ignore-duplicates,return=minimal"
        )
    }

    fun getComments(postId: String, token: String): List<StudyPostComment> {
        val encoded = Uri.encode(postId)
        val raw = request(
            "GET",
            "/rest/v1/post_comments?select=id,user_id,body,created_at,profiles(display_name,username)&post_id=eq.$encoded&order=created_at.asc&limit=100",
            token
        )
        val rows = JSONArray(raw)
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val profile = row.optJSONObject("profiles")
            StudyPostComment(
                row.optString("id"), row.optString("user_id"),
                profile?.optString("display_name")?.takeIf { it.isNotBlank() } ?: "Student",
                profile?.optString("username")?.takeIf { it.isNotBlank() } ?: "student",
                row.optString("body"), row.optString("created_at")
            )
        }
    }

    fun addComment(postId: String, userId: String, body: String, token: String) {
        require(body.isNotBlank()) { "Comment cannot be empty." }
        request(
            "POST", "/rest/v1/post_comments", token,
            JSONObject().put("post_id", postId).put("user_id", userId).put("body", body.trim()),
            prefer = "return=minimal"
        )
    }
}
