package com.angel.gg.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.angel.gg.domain.model.Categoria
import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.repository.CategoriaRepository
import com.angel.gg.domain.repository.GastoRepository
import com.angel.gg.presentation.i18n.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GastosCategoriaUiState(
    val categoria   : Categoria? = null,
    val gastos      : List<Gasto> = emptyList(),
    val cargando    : Boolean    = true,
    val mensajeError: String?    = null
)

class GastosCategoriaViewModel(
    private val gastoRepository    : GastoRepository,
    private val categoriaRepository: CategoriaRepository
) : ViewModel() {

    private val _state = MutableStateFlow(GastosCategoriaUiState())
    val state: StateFlow<GastosCategoriaUiState> = _state

    private var trabajo: Job? = null

    fun cargar(categoriaId: String, anio: Int, mes: Int) {
        trabajo?.cancel()
        _state.value = GastosCategoriaUiState(cargando = true)
        trabajo = viewModelScope.launch {
            try {
                val categoria = categoriaRepository.obtenerPorId(categoriaId)
                _state.update { it.copy(categoria = categoria) }

                gastoRepository.obtenerPorMes(anio, mes).collect { gastos ->
                    _state.update {
                        it.copy(
                            gastos   = gastos.filter { gasto -> gasto.categoriaId == categoriaId },
                            cargando = false
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(cargando = false, mensajeError = Strings.t("vm.errResumen"))
                }
            }
        }
    }
}
