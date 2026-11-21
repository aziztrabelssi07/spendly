package com.spendly.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.StatisticsResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatsPeriod { WEEK, MONTH, YEAR }

data class StatisticsUiState(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val offset: Int = 0,                      // 0 = this period, -1 = the one before...
    val currency: String? = null,             // null = let the server choose (default currency)
    val loading: Boolean = true,
    val failed: Boolean = false,
    val stats: StatisticsResponse? = null
)

/** ST-01 (total per period), ST-02 (by category). The server counts validated expenses only (ST-04). */
class StatisticsViewModel : ViewModel() {

    private val _state = MutableStateFlow(StatisticsUiState())
    val state: StateFlow<StatisticsUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun selectPeriod(period: StatsPeriod) {
        if (period == _state.value.period) return
        _state.update { it.copy(period = period, offset = 0, currency = null) }
        load()
    }

    fun previous() {
        _state.update { it.copy(offset = it.offset - 1, currency = null) }
        load()
    }

    fun next() {
        if (_state.value.offset >= 0) return
        _state.update { it.copy(offset = it.offset + 1, currency = null) }
        load()
    }

    fun selectCurrency(code: String) {
        if (code == _state.value.currency || code == _state.value.stats?.currencyCode) return
        _state.update { it.copy(currency = code) }
        load()
    }

    /** Also called when the screen comes back, so a new, edited or deleted expense is counted. */
    fun load() {
        job?.cancel()                                  // a quick tap on "previous" must not be overtaken by an older answer
        val s = _state.value
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val stats = ApiClient.expenseApi.statistics(s.period.name, s.offset, s.currency)
                _state.update { it.copy(loading = false, stats = stats) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, failed = true) }
            }
        }
    }
}
