package io.github.raghavsatyadev.openeq.data

import io.github.raghavsatyadev.openeq.dsp.EqFormatCodec
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.ImportedContent
import io.github.raghavsatyadev.openeq.shared.resources.Res
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** One measurement of an earphone in the AutoEq project, made by [credit]. */
data class IemEntry(
  val name: String,
  val credit: String,
  private val folder: String,
) {
  /** Name in the library. It carries the source because several people measured the same model. */
  val curveName: String = "$name ($credit)"
  private val searchText = "$name $credit".searchable()

  /** Every word of the query has to appear, so "blessing2" and "moondrop 2" both find a Blessing 2. */
  fun matches(words: List<String>): Boolean = words.all { it in searchText }

  internal fun path(): String =
    (folder.split('/') + name + "$name.csv").joinToString("/") { it.encodeURLPathPart() }

  companion object {
    fun words(query: String): List<String> = query.split(' ').map { it.searchable() }.filter { it.isNotEmpty() }

    private fun String.searchable() = lowercase().filter { it.isLetterOrDigit() }
  }
}

/**
 * Earphone measurements collected by AutoEq (MIT, github.com/jaakkopasanen/AutoEq). The app ships
 * the list of names, made by `tools/build_iem_index.py`, and downloads a curve when it is picked.
 */
class IemDatabase {
  private data class Index(val commit: String, val entries: List<IemEntry>)

  private val client by lazy { HttpClient(CIO) { engine { requestTimeout = 20_000 } } }
  private var index: Index? = null

  suspend fun entries(): List<IemEntry> = load().entries

  /** Throws when the curve cannot be downloaded or read. */
  suspend fun download(entry: IemEntry): FrCurve = withContext(Dispatchers.IO) {
    val response = client.get("$BASE_URL/${load().commit}/results/${entry.path()}")
    check(response.status.isSuccess()) { "AutoEq answered ${response.status}" }
    val parsed = EqFormatCodec.import(response.bodyAsText(), entry.curveName)
    val curve = (parsed as? ImportedContent.Measurement)?.curve ?: error("Not a measurement: ${entry.path()}")
    curve.copy(name = entry.curveName, brand = "", category = "AutoEq database", isTarget = false)
  }

  private suspend fun load(): Index =
    index ?: withContext(Dispatchers.IO) { parse(Res.readBytes(INDEX_FILE).decodeToString()) }.also { index = it }

  /** First line is the AutoEq commit; `#folder<tab>credit` opens a group of names. */
  private fun parse(text: String): Index {
    val lines = text.lineSequence().filter { it.isNotEmpty() }.iterator()
    val commit = lines.next()
    var folder = ""
    var credit = ""
    val entries = buildList {
      for (line in lines) {
        if (line[0] == '#') {
          folder = line.substring(1).substringBefore('\t')
          credit = line.substringAfter('\t')
        } else {
          add(IemEntry(line, credit, folder))
        }
      }
    }
    return Index(commit, entries.sortedBy { it.name.lowercase() })
  }

  private companion object {
    const val INDEX_FILE = "files/iem_index.txt"
    const val BASE_URL = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq"
  }
}
