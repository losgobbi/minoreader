package org.dev.minoreader.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

/**
 * Sync backend over the GitHub Contents API (works identically on Android and desktop JVM).
 * GET returns the file's base64 content + blob sha; PUT sends the new content plus the last-seen
 * sha, so a stale write is rejected (409/422) instead of clobbering a change we didn't see.
 */
class GitHubSyncBackend(
    private val config: SyncConfig,
    private val client: OkHttpClient = OkHttpClient(),
) : SyncBackend {

    override suspend fun load(): RemoteDoc? = withContext(Dispatchers.IO) {
        val request = base().get().build()
        exec(request) { code, body ->
            when (code) {
                200 -> {
                    val parsed = json.decodeFromString(ContentsResponse.serializer(), body)
                    val content = parsed.content ?: error("GitHub returned no content")
                    RemoteDoc(text = decodeBase64(content), sha = parsed.sha)
                }
                404 -> null
                else -> throw httpError(code, body)
            }
        }
    }

    override suspend fun save(text: String, prevSha: String?): SaveResult = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(
            PutRequest.serializer(),
            PutRequest(message = "minoreader sync", content = encodeBase64(text), sha = prevSha),
        )
        val request = base().put(payload.toRequestBody(JSON_MEDIA)).build()
        exec(request) { code, body ->
            when (code) {
                200, 201 -> SaveResult.Ok(json.decodeFromString(PutResponse.serializer(), body).content.sha)
                409, 422 -> SaveResult.Conflict // stale/mismatched sha
                else -> throw httpError(code, body)
            }
        }
    }

    private fun base(): Request.Builder = Request.Builder()
        .url("https://api.github.com/repos/${config.owner}/${config.repo}/contents/${config.path}")
        .header("Authorization", "Bearer ${config.token}")
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")

    private inline fun <R> exec(request: Request, handle: (code: Int, body: String) -> R): R =
        try {
            client.newCall(request).execute().use { resp ->
                handle(resp.code, resp.body?.string().orEmpty())
            }
        } catch (e: IOException) {
            throw SyncException("Network error reaching GitHub: ${e.message}", e)
        }

    private fun httpError(code: Int, body: String): SyncException = when (code) {
        401, 403 -> SyncException("GitHub rejected the token ($code) — check its scope/permissions")
        else -> SyncException("GitHub request failed: HTTP $code ${body.take(200)}")
    }

    private fun decodeBase64(s: String): String =
        String(Base64.getMimeDecoder().decode(s), Charsets.UTF_8) // GitHub wraps base64 in newlines

    private fun encodeBase64(s: String): String =
        Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    }

    @Serializable
    private data class ContentsResponse(val content: String? = null, val sha: String)

    @Serializable
    private data class PutRequest(val message: String, val content: String, val sha: String? = null)

    @Serializable
    private data class PutResponse(val content: ContentRef)

    @Serializable
    private data class ContentRef(val sha: String)
}
