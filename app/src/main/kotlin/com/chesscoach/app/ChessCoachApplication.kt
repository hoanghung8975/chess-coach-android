package com.chesscoach.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.chesscoach.app.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ChessCoachApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Seed starter opening & trap FSRS cards on first launch.
        appScope.launch {
            runCatching { container.contentRepository.seedStarterFsrsIfEmpty() }
        }

        // Stop Stockfish engines whenever the app moves to background to protect battery.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                appScope.launch {
                    container.enginePool.stopAll()
                    container.enginePool.releaseSecondary()
                }
            }
        })
    }
}
