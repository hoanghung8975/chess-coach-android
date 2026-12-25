package com.chesscoach.core.engine

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.Closeable

/**
 * Manages a primary Stockfish 19 engine for Play/Analyze/Review and an optional
 * lazily-created secondary engine strictly for Engine vs Engine matches.
 */
class EnginePool(
    private val executablePathProvider: () -> String,
    private val factory: (String) -> UciEngine = { ProcessUciEngine(it) }
) : Closeable {
    private val mutex = Mutex()

    @Volatile
    private var primary: UciEngine? = null

    @Volatile
    private var secondary: UciEngine? = null

    suspend fun primaryEngine(): UciEngine = mutex.withLock {
        primary ?: factory(executablePathProvider()).also {
            it.start()
            primary = it
        }
    }

    suspend fun secondaryEngine(): UciEngine = mutex.withLock {
        secondary ?: factory(executablePathProvider()).also {
            it.start()
            secondary = it
        }
    }

    suspend fun releaseSecondary() {
        val sec = mutex.withLock {
            val s = secondary
            secondary = null
            s
        }
        sec?.let {
            runCatching { it.stop() }
            runCatching { it.close() }
        }
    }

    suspend fun stopAll() {
        primary?.let { runCatching { it.stop() } }
        secondary?.let { runCatching { it.stop() } }
    }

    override fun close() {
        val p = primary
        val s = secondary
        primary = null
        secondary = null
        p?.let { runCatching { it.close() } }
        s?.let { runCatching { it.close() } }
    }
}
