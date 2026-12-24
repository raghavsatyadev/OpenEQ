package io.github.raghavsatyadev.openeq.audio

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** One daemon thread for audio; [prepare] runs on it first. */
internal fun audioThread(prepare: () -> Unit = {}): ExecutorService =
  Executors.newSingleThreadExecutor { work ->
    Thread(
        {
          prepare()
          work.run()
        },
        "openeq-audio",
      )
      .apply { isDaemon = true }
  }
