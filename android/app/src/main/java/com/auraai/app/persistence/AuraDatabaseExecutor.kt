package com.auraai.app.persistence

import java.util.concurrent.Executor
import java.util.concurrent.Executors

object AuraDatabaseExecutor {
    private val executor: Executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "AuraLocalDatabase").apply { isDaemon = true }
    }

    fun execute(operation: () -> Unit) {
        executor.execute(operation)
    }
}
