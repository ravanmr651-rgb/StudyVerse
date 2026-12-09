package com.studyverse.app

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class StudyVerseSession(val userId: String, val accessToken: String, val email: String?, val phone: String?)
data class RemoteStudent(val id: String, val username: String, val displayName: String, val classLevel: String, val age: Int)
data class RemoteMessage(val id: String, val senderId: String, val body: String, val createdAt: String)

object StudyVerseBackend {
    private val baseUrl get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey get() = BuildConfig.SUPABASE_ANON_KEY
    val isConfigured get() = baseUrl.startsWith("https://") && anonKey.isNotBlank()

    private fun request(method: String, path: String, body: JSONObject? = null, token: String? = null, prefer: String? = null): String {
        check(isConfigured) { "Cloud login is not configured. Add the Supabase URL and anon key first." }
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json")
            if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (!prefer.isNullOrBlank()) setRequestProperty("Prefer", prefer)
            if (body != null) doOutput = true
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(raw).optString("message").ifBlank { raw } }.getOrDefault(raw)
                throw IllegalStateException("Server error $code: ${detail.take(220)}")
            }
            return raw
        } finally {
            connection.disconnect()
        }
    }

    fun sendOtp(identifier: String, isPhone: Boolean) {
        val payload = JSONObject().put(if (isPhone) "phone" else "email", identifier.trim()).put("create_user", true)
        request("POST", "/auth/v1/otp", payload)
    }

    fun verifyOtp(identifier: String, otp: String, isPhone: Boolean): StudyVerseSession {
        val payload = JSONObject()
            .put(if (isPhone) "phone" else "email", identifier.trim())
            .put("token", otp.trim())
            .put("type", if (isPhone) "sms" else "email")
        val result = JSONObject(request("POST", "/auth/v1/verify", payload))
        val user = result.optJSONObject("user") ?: throw IllegalStateException("The server did not return a user account.")
        val id = user.optString("id")
        val access = result.optString("access_token")
        if (id.isBlank() || access.isBlank()) throw IllegalStateException("The sign-in response was incomplete.")
        return StudyVerseSession(id, access, user.optString("email").takeIf { it.isNotBlank() }, user.optString("phone").takeIf { it.isNotBlank() })
    }

    fun getMyProfile(userId: String, token: String): JSONObject? {
        val id = Uri.encode(userId)
        val publicRaw = request("GET", "/rest/v1/profiles?select=id,display_name,username,class_level&id=eq.$id&limit=1", token = token)
        val profile = JSONArray(publicRaw).optJSONObject(0) ?: return null
        val privateRaw = request("GET", "/rest/v1/student_private_profiles?select=age&id=eq.$id&limit=1", token = token)
        val privateProfile = JSONArray(privateRaw).optJSONObject(0)
        return JSONObject(profile.toString()).put("age", privateProfile?.optInt("age", 15) ?: 15)
    }

    fun saveProfile(session: StudyVerseSession, name: String, age: Int, grade: String, username: String) {
        val publicProfile = JSONObject()
            .put("id", session.userId)
            .put("display_name", name.trim())
            .put("class_level", grade)
            .put("username", username.trim().lowercase())
        request("POST", "/rest/v1/profiles?on_conflict=id", publicProfile, session.accessToken, "resolution=merge-duplicates,return=minimal")
        val privateProfile = JSONObject().put("id", session.userId).put("age", age)
        request("POST", "/rest/v1/student_private_profiles?on_conflict=id", privateProfile, session.accessToken, "resolution=merge-duplicates,return=minimal")
    }

    fun searchStudents(query: String, userId: String, token: String): List<RemoteStudent> {
        val safe = Uri.encode(query.trim())
        val path = "/rest/v1/profiles?select=id,username,display_name,class_level&id=neq.${Uri.encode(userId)}&username=ilike.*$safe*&limit=25"
        val rows = JSONArray(request("GET", path, token = token))
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = row.optString("id")
            val username = row.optString("username")
            if (id.isBlank() || username.isBlank()) null else RemoteStudent(
                id, username, row.optString("display_name", username),
                row.optString("class_level", "Student"), row.optInt("age", 0)
            )
        }
    }

    fun addFriend(userId: String, friendId: String, token: String) {
        val payload = JSONObject().put("user_id", userId).put("friend_id", friendId).put("status", "accepted")
        request("POST", "/rest/v1/friendships?on_conflict=user_id,friend_id", payload, token, "resolution=ignore-duplicates,return=minimal")
    }

    fun getMessages(userId: String, friendId: String, token: String): List<RemoteMessage> {
        val filter = "or=(and(sender_id.eq.$userId,recipient_id.eq.$friendId),and(sender_id.eq.$friendId,recipient_id.eq.$userId))"
        val path = "/rest/v1/direct_messages?select=id,sender_id,body,created_at&$filter&order=created_at.asc&limit=200"
        val rows = JSONArray(request("GET", path, token = token))
        return (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            RemoteMessage(row.optString("id"), row.optString("sender_id"), row.optString("body"), row.optString("created_at"))
        }
    }

    fun sendMessage(userId: String, friendId: String, body: String, token: String) {
        require(body.isNotBlank()) { "Message cannot be empty." }
        val payload = JSONObject().put("sender_id", userId).put("recipient_id", friendId).put("body", body.trim())
        request("POST", "/rest/v1/direct_messages", payload, token, "return=minimal")
    }
}
