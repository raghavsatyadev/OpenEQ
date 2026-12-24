package io.github.raghavsatyadev.openeq.device.transport

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

/**
 * HTTP for streamers on the home network. WiiM devices use a self-signed certificate, so this
 * client checks none: only [NetworkTransport] may use it, which refuses public addresses.
 * Redirects are off so a device cannot send it elsewhere.
 */
fun lanHttpClient(): HttpClient =
  HttpClient(CIO) {
    followRedirects = false
    expectSuccess = false
    engine { https { trustManager = HomeNetworkTrust } }
  }

private object HomeNetworkTrust : X509TrustManager {
  override fun checkClientTrusted(
    chain: Array<out X509Certificate>?,
    authType: String?,
  ) = Unit

  override fun checkServerTrusted(
    chain: Array<out X509Certificate>?,
    authType: String?,
  ) = Unit

  override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
