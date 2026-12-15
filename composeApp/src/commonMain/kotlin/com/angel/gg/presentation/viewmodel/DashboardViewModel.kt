package com.angel.gg.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.angel.gg.domain.model.ResumenMes
import com.angel.gg.domain.usecase.ObtenerResumenMesUseCase
import com.angel.gg.presentation.i18n.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class DashboardUiState(
    val resumen    : ResumenMes? = null,
    val cargando   : Boolean     = true,
    val mensajeError: String?    = null
)

class DashboardViewModel(
    private val obtenerResumenMesUseCase: ObtenerResumenMesUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state

    private var trabajo: Job? = null

    fun cargarResumen(anio: Int, mes: Int) {
        // Cancela la carga anterior para que no mezcle meses distintos.
        trabajo?.cancel()
        trabajo = viewModelScope.launch {
            _state.value = _state.value.copy(cargando = true)
            try {
                // Flow reactivo — se actualiza automáticamente (Tarjeta 7)
                obtenerResumenMesUseCase(anio, mes).collect { resumen ->
                    _state.value = _state.value.copy(
                        resumen  = resumen,
                        cargando = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    cargando     = false,
                    mensajeError = Strings.t("vm.errResumen")
                )
            }
        }
    }
}