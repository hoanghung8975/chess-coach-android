package com.chesscoach.core.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class ProcessUciEngine(
    private val executablePath: String
) : UciEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cmdMutex = Mutex()
    private val searchMutex = Mutex()
    private val started = AtomicBoolean(false)
    private val generation = AtomicLong(0L)

    @Volatile
    override var engineName: String? = null
        private set

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var lastConfig: EngineConfig? = null

    private var uciOkDeferred: CompletableDeferred<Unit>? = null
    private var readyOkDeferred: CompletableDeferred<Unit>? = null

    @Volatile
    private var activeSearch: SearchSession? = null

    private class SearchSession(
        val genId: Long,
        val fen: String,
        val linesMap: ConcurrentHashMap<Int, EngineLine> = ConcurrentHashMap(),
        val updates: MutableSharedFlow<EngineAnalysis> = MutableSharedFlow(
            replay = 0,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        ),
        val finished: CompletableDeferred<EngineAnalysis> = CompletableDeferred()
    ) {
        @Volatile
        var maxDepth: Int = 0

        fun snapshot(bestMove: String? = null, ponder: String? = null, isFinished: Boolean = false): EngineAnalysis {
            val sortedLines = linesMap.values.sortedBy { it.multiPv }
            return EngineAnalysis(
                generationId = genId,
                fen = fen,
                depth = maxDepth,
                lines = sortedLines,
                bestMoveUci = bestMove,
                ponderUci = ponder,
                isFinished = isFinished
            )
        }
    }

    override suspend fun start() {
        if (started.get()) return
        cmdMutex.withLock {
            if (started.get()) return
            val file = File(executablePath)
            require(file.exists() && file.canExecute()) {
                "Stockfish executable not found or not executable: $executablePath"
            }
            val proc = ProcessBuilder(executablePath)
                .redirectErrorStream(true)
                .start()
            process = proc
            writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))

            val ok = CompletableDeferred<Unit>()
            uciOkDeferred = ok
            scope.launch { readLoop(proc) }

            writeRaw("uci")
            withTimeout(15_000L) { ok.await() }
            waitReadyLocked()
            started.set(true)
        }
    }

    private suspend fun readLoop(proc: Process) {
        try {
            BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).useLines { seq ->
                for (raw in seq) {
                    when (val ev = UciParser.parseLine(raw)) {
                        is UciEvent.IdName -> engineName = ev.name
                        UciEvent.UciOk -> uciOkDeferred?.complete(Unit)
                        UciEvent.ReadyOk -> readyOkDeferred?.complete(Unit)
                        is UciEvent.Info -> {
                            val session = activeSearch ?: continue
                            if (session.genId != generation.get()) continue
                            if (ev.line.isBound && session.linesMap.containsKey(ev.line.multiPv)) continue
                            session.linesMap[ev.line.multiPv] = ev.line
                            if (ev.line.depth > session.maxDepth) session.maxDepth = ev.line.depth
                            session.updates.tryEmit(session.snapshot(isFinished = false))
                        }
                        is UciEvent.BestMove -> {
                            val session = activeSearch ?: continue
                            if (session.genId != generation.get()) continue
                            val finalAnalysis = session.snapshot(
                                bestMove = ev.moveUci.ifEmpty { null },
                                ponder = ev.ponderUci,
                                isFinished = true
                            )
                            session.updates.tryEmit(finalAnalysis)
                            session.finished.complete(finalAnalysis)
                        }
                        null -> Unit
                    }
                }
            }
        } catch (_: Throwable) {
            // Stream closed during shutdown
        } finally {
            activeSearch?.finished?.cancel()
            uciOkDeferred?.cancel()
            readyOkDeferred?.cancel()
        }
    }

    override suspend fun configure(config: EngineConfig) {
        start()
        cmdMutex.withLock {
            applyOptionsLocked(config)
        }
    }

    private suspend fun applyOptionsLocked(config: EngineConfig) {
        val prev = lastConfig
        if (prev == null || prev.threads != config.threads) {
            writeRaw("setoption name Threads value ${config.threads.coerceIn(1, 8)}")
        }
        if (prev == null || prev.hashMb != config.hashMb) {
            writeRaw("setoption name Hash value ${config.hashMb.coerceIn(16, 256)}")
        }
        if (prev == null || prev.multiPv != config.multiPv) {
            writeRaw("setoption name MultiPV value ${config.multiPv.coerceIn(1, 6)}")
        }
        if (prev == null || prev.chess960 != config.chess960) {
            writeRaw("setoption name UCI_Chess960 value ${if (config.chess960) "true" else "false"}")
        }
        if (prev == null || prev.limitStrength != config.limitStrength) {
            writeRaw("setoption name UCI_LimitStrength value ${if (config.limitStrength) "true" else "false"}")
        }
        if (config.limitStrength && (prev == null || prev.elo != config.elo || !prev.limitStrength)) {
            writeRaw("setoption name UCI_Elo value ${config.elo.coerceIn(1320, 3190)}")
        }
        if (config.skillLevel != null && prev?.skillLevel != config.skillLevel) {
            writeRaw("setoption name Skill Level value ${config.skillLevel.coerceIn(0, 20)}")
        }
        lastConfig = config
        waitReadyLocked()
    }

    override fun analyze(fen: String, config: EngineConfig): Flow<EngineAnalysis> = channelFlow {
        val genId = generation.incrementAndGet()
        val session = searchMutex.withLock {
            start()
            val prev = activeSearch
            if (prev != null && !prev.finished.isCompleted) {
                activeSearch = null
                cmdMutex.withLock {
                    writeRaw("stop")
                    waitReadyLocked()
                }
                prev.finished.cancel()
            }
            // If another caller superseded us while waiting, bail cleanly.
            if (genId != generation.get()) return@channelFlow
            val newSession = SearchSession(genId = genId, fen = fen)
            activeSearch = newSession
            cmdMutex.withLock {
                applyOptionsLocked(config)
                writeRaw("position fen $fen")
                writeRaw("go depth ${config.depth.coerceIn(1, 30)}")
            }
            newSession
        }

        val collector = launch {
            session.updates.collect { analysis ->
                if (analysis.generationId == generation.get()) {
                    send(analysis)
                }
            }
        }
        try {
            val done = session.finished.await()
            if (done.generationId == generation.get()) {
                send(done)
            }
        } finally {
            collector.cancel()
            if (activeSearch === session && !session.finished.isCompleted) {
                generation.incrementAndGet()
                activeSearch = null
                scope.launch {
                    runCatching {
                        cmdMutex.withLock {
                            writeRaw("stop")
                            waitReadyLocked()
                        }
                    }
                }
            }
        }
    }

    override suspend fun evaluatePosition(
        fen: String,
        depth: Int,
        multiPv: Int,
        chess960: Boolean,
        threads: Int,
        hashMb: Int
    ): EngineAnalysis {
        val cfg = EngineConfig(
            depth = depth,
            multiPv = multiPv,
            threads = threads,
            hashMb = hashMb,
            chess960 = chess960,
            limitStrength = false
        )
        return bestMove(fen, cfg, moveTimeMs = null)
    }

    override suspend fun bestMove(
        fen: String,
        config: EngineConfig,
        moveTimeMs: Long?
    ): EngineAnalysis = searchMutex.withLock {
        start()
        val prev = activeSearch
        if (prev != null && !prev.finished.isCompleted) {
            activeSearch = null
            cmdMutex.withLock {
                writeRaw("stop")
                waitReadyLocked()
            }
            prev.finished.cancel()
        }
        val genId = generation.incrementAndGet()
        val session = SearchSession(genId = genId, fen = fen)
        activeSearch = session
        cmdMutex.withLock {
            applyOptionsLocked(config)
            writeRaw("position fen $fen")
            if (moveTimeMs != null && moveTimeMs > 0) {
                writeRaw("go movetime $moveTimeMs")
            } else {
                writeRaw("go depth ${config.depth.coerceIn(1, 30)}")
            }
        }
        try {
            val timeoutMs = ((moveTimeMs ?: 30_000L) + 30_000L).coerceAtLeast(35_000L)
            withTimeout(timeoutMs) { session.finished.await() }
        } finally {
            if (activeSearch === session) {
                activeSearch = null
            }
        }
    }

    override suspend fun stop() {
        if (!started.get()) return
        generation.incrementAndGet()
        val prev = activeSearch
        activeSearch = null
        prev?.finished?.cancel()
        runCatching {
            cmdMutex.withLock {
                writeRaw("stop")
                waitReadyLocked()
            }
        }
    }

    override fun close() {
        generation.incrementAndGet()
        activeSearch?.finished?.cancel()
        activeSearch = null
        started.set(false)
        val p = process
        process = null
        runCatching {
            writer?.apply {
                write("stop\n")
                write("quit\n")
                flush()
            }
        }
        runCatching { writer?.close() }
        writer = null
        p?.let {
            runCatching {
                if (!it.waitFor(500, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    it.destroyForcibly()
                }
            }
        }
        scope.cancel()
    }

    private suspend fun waitReady() {
        cmdMutex.withLock { waitReadyLocked() }
    }

    private suspend fun waitReadyLocked() {
        val deferred = CompletableDeferred<Unit>()
        readyOkDeferred = deferred
        writeRaw("isready")
        withTimeout(15_000L) { deferred.await() }
    }

    private suspend fun writeRaw(command: String) = withContext(Dispatchers.IO) {
        val w = writer ?: throw IllegalStateException("Engine process not started")
        w.write(command)
        w.write("\n")
        w.flush()
    }
}
