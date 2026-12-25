package com.chesscoach.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.core.chess.FenCodec
import com.chesscoach.core.data.db.GameEntity
import com.chesscoach.core.data.db.GamePositionMatch
import com.chesscoach.core.data.repository.GameRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val searchQuery: String = "",
    val games: List<GameEntity> = emptyList(),
    val activeFenFilter: String? = null,
    val fenMatches: List<GamePositionMatch> = emptyList(),
    val fenError: Boolean = false
)

class HistoryViewModel(
    private val gameRepository: GameRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    private var listJob: Job? = null

    init {
        observeGames("")
    }

    fun updateSearch(query: String) {
        _state.update { it.copy(searchQuery = query, activeFenFilter = null, fenError = false) }
        observeGames(query)
    }

    private fun observeGames(query: String) {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            gameRepository.searchGames(query).collect { rows ->
                _state.update { it.copy(games = rows) }
            }
        }
    }

    fun searchByFen(fen: String) {
        val pos = runCatching { FenCodec.parse(fen) }.getOrNull()
        if (pos == null) {
            _state.update { it.copy(fenError = true) }
            return
        }
        viewModelScope.launch {
            val matches = gameRepository.findGamesByPosition(pos)
            _state.update {
                it.copy(
                    activeFenFilter = fen.trim(),
                    fenMatches = matches,
                    fenError = false
                )
            }
        }
    }

    fun clearFenFilter() {
        _state.update { it.copy(activeFenFilter = null, fenMatches = emptyList(), fenError = false) }
    }

    fun deleteGame(id: Long) {
        viewModelScope.launch {
            gameRepository.deleteGame(id)
        }
    }
}
