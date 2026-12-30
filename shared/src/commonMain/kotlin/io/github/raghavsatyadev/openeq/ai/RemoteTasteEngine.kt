package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Optional BYOK / local Ollama backend over Ktor CIO (zero extra vendor SDKs).
 * Only called when explicitly configured by the user.
 */
class RemoteTasteEngine(
  private val client: HttpClient = HttpClient(CIO) { engine { requestTimeout = 25_000 } },
) {
  private val json = Json { ignoreUnknownKeys = true }

  /** Lightweight test call to verify API key / endpoint before saving. Returns null on success or an error message. */
  suspend fun verify(config: AiConfig): String? {
    if (!isEndpointSafe(config)) {
      return "Endpoint must use HTTPS (or localhost for Ollama)."
    }
    val key = cleanKey(config.apiKey)
    if (config.remoteProvider.requiresKey && key.isEmpty()) {
      return "Enter an API key for ${config.remoteProvider.label}."
    }
    return try {
      val response =
        when (config.remoteProvider) {
          RemoteAiProvider.GEMINI ->
            client.get("${config.effectiveBaseUrl}/v1beta/models") { header("x-goog-api-key", key) }
          RemoteAiProvider.OPENAI ->
            client.get("${config.effectiveBaseUrl}/models") { header("Authorization", "Bearer $key") }
          RemoteAiProvider.ANTHROPIC ->
            client.get("${config.effectiveBaseUrl}/v1/models") {
              header("x-api-key", key)
              header("anthropic-version", "2023-06-01")
            }
          RemoteAiProvider.OLLAMA -> client.get("${config.effectiveBaseUrl}/api/tags")
        }
      when {
        response.status.isSuccess() -> null
        response.status.value == 401 || response.status.value == 403 ->
          "${config.remoteProvider.label} rejected this API key. Check that it is valid and active."
        else -> "${config.remoteProvider.label} returned HTTP ${response.status.value}."
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Throwable) {
      "Could not reach ${config.remoteProvider.label} to verify the connection."
    }
  }

  suspend fun generate(
    prompt: String,
    iemName: String?,
    config: AiConfig,
    constraints: DeviceConstraints?,
    experimentalDevice: Boolean,
    sendsPreamp: Boolean,
  ): TasteGenerationResult? {
    if (!config.isRemoteConfigured) return null
    if (!isEndpointSafe(config)) {
      DiagnosticsManager.log(LogLevel.WARN, TAG, "Blocked cleartext HTTP endpoint for remote API key")
      return null
    }
    val system = TastePromptCodec.buildSystemPrompt(iemName)
    return try {
      val text =
        when (config.remoteProvider) {
          RemoteAiProvider.GEMINI -> callGemini(config, system, prompt)
          RemoteAiProvider.OPENAI -> callOpenAi(config, system, prompt)
          RemoteAiProvider.ANTHROPIC -> callAnthropic(config, system, prompt)
          RemoteAiProvider.OLLAMA -> callOllama(config, system, prompt)
        } ?: return null
      val parsed = TastePromptCodec.parseResponse(text) ?: return null
      TasteGenerationResult(
        presets = PerceptualCompiler.compile(parsed, constraints, experimentalDevice, sendsPreamp),
        engineLabel = "${config.remoteProvider.label} (${config.effectiveModel})",
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      DiagnosticsManager.log(LogLevel.WARN, TAG, "Remote AI call failed", e)
      null
    }
  }

  private suspend fun callGemini(config: AiConfig, system: String, prompt: String): String? {
    val url = "${config.effectiveBaseUrl}/v1beta/models/${config.effectiveModel}:generateContent"
    val body =
      buildJsonObject {
        put("systemInstruction", buildJsonObject {
          put("parts", buildJsonArray { add(buildJsonObject { put("text", system) }) })
        })
        put("contents", buildJsonArray {
          add(buildJsonObject {
            put("role", "user")
            put("parts", buildJsonArray { add(buildJsonObject { put("text", "User taste: $prompt") }) })
          })
        })
        put("generationConfig", buildJsonObject {
          put("temperature", 0.2)
          put("responseMimeType", "application/json")
        })
      }
    val response =
      client.post(url) {
        header("x-goog-api-key", cleanKey(config.apiKey))
        contentType(ContentType.Application.Json)
        setBody(body.toString())
      }
    if (!response.status.isSuccess()) return null
    val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
    return root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
      ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
      ?.get("text")?.jsonPrimitive?.contentOrNull
  }

  private suspend fun callOpenAi(config: AiConfig, system: String, prompt: String): String? {
    val url = "${config.effectiveBaseUrl}/chat/completions"
    val body =
      buildJsonObject {
        put("model", config.effectiveModel)
        put("temperature", 0.2)
        put("messages", buildJsonArray {
          add(buildJsonObject { put("role", "system"); put("content", system) })
          add(buildJsonObject { put("role", "user"); put("content", "User taste: $prompt") })
        })
      }
    val response =
      client.post(url) {
        val key = cleanKey(config.apiKey)
        if (key.isNotBlank()) header("Authorization", "Bearer $key")
        contentType(ContentType.Application.Json)
        setBody(body.toString())
      }
    if (!response.status.isSuccess()) return null
    val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
    return root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
      ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
  }

  private suspend fun callAnthropic(config: AiConfig, system: String, prompt: String): String? {
    val url = "${config.effectiveBaseUrl}/v1/messages"
    val body =
      buildJsonObject {
        put("model", config.effectiveModel)
        put("max_tokens", 700)
        put("system", system)
        put("messages", buildJsonArray {
          add(buildJsonObject { put("role", "user"); put("content", "User taste: $prompt") })
        })
      }
    val response =
      client.post(url) {
        header("x-api-key", cleanKey(config.apiKey))
        header("anthropic-version", "2023-06-01")
        contentType(ContentType.Application.Json)
        setBody(body.toString())
      }
    if (!response.status.isSuccess()) return null
    val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
    val content: JsonArray = root["content"]?.jsonArray ?: return null
    return content.firstNotNullOfOrNull { (it as? JsonObject)?.get("text")?.let { t -> (t as? JsonPrimitive)?.contentOrNull } }
  }

  private suspend fun callOllama(config: AiConfig, system: String, prompt: String): String? {
    val url = "${config.effectiveBaseUrl}/api/chat"
    val body =
      buildJsonObject {
        put("model", config.effectiveModel)
        put("stream", false)
        put("format", "json")
        put("messages", buildJsonArray {
          add(buildJsonObject { put("role", "system"); put("content", system) })
          add(buildJsonObject { put("role", "user"); put("content", "User taste: $prompt") })
        })
      }
    val response =
      client.post(url) {
        contentType(ContentType.Application.Json)
        setBody(body.toString())
      }
    if (!response.status.isSuccess()) return null
    val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
    return root["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
  }

  fun close() = client.close()

  private fun cleanKey(raw: String): String =
    raw.replace("\r", "").replace("\n", "").trim().removePrefix("Bearer ").removePrefix("bearer ").trim()

  private fun isEndpointSafe(config: AiConfig): Boolean {
    val parsed = runCatching { io.ktor.http.Url(config.effectiveBaseUrl) }.getOrNull() ?: return false
    val scheme = parsed.protocol.name.lowercase()
    if (scheme == "https") return true
    if (scheme == "http" && config.remoteProvider == RemoteAiProvider.OLLAMA) {
      val host = parsed.host.lowercase().trim('[', ']')
      return host == "127.0.0.1" || host == "localhost" || host == "::1"
    }
    return false
  }

  private companion object {
    const val TAG = "RemoteTaste"
  }
}
