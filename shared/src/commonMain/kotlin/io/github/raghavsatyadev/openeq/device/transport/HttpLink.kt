package io.github.raghavsatyadev.openeq.device.transport

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** A device that answers HTTP requests on the local network instead of holding a connection. */
class HttpLink(
  private val address: String,
  private val client: HttpClient,
) : DeviceLink() {
  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ): Unit = throw DeviceLinkException("This connection only speaks HTTP")

  suspend fun get(
    scheme: String,
    pathAndQuery: String,
  ): String = call(pathAndQuery) { client.get("$scheme://$address$pathAndQuery") }

  suspend fun postForm(
    scheme: String,
    path: String,
    field: String,
    value: String,
  ): String =
    call(path) {
      client.submitForm("$scheme://$address$path", parameters { append(field, value) })
    }

  override suspend fun close() = markClosed()

  private suspend fun call(
    what: String,
    request: suspend () -> HttpResponse,
  ): String {
    if (isClosed) throw LinkClosedException()
    trace?.invoke(true, 0, what.encodeToByteArray())
    val text =
      try {
        withTimeout(TIMEOUT_MS) {
          val response = request()
          if (!response.status.isSuccess()) {
            throw DeviceLinkException("The device answered with HTTP ${response.status.value}")
          }
          response.bodyAsText()
        }
      } catch (_: TimeoutCancellationException) {
        throw NoReplyException(address)
      } catch (e: CancellationException) {
        throw e
      } catch (e: DeviceLinkException) {
        throw e
      } catch (e: Exception) {
        throw DeviceLinkException("Could not reach the device at $address", e)
      }
    trace?.invoke(false, 0, text.encodeToByteArray())
    return text
  }

  private companion object {
    const val TIMEOUT_MS = 6_000L
  }
}
