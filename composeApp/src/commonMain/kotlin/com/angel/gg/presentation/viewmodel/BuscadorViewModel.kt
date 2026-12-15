package com.angel.gg.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.usecase.BuscarGastosPorFechaUseCase
import com.angel.gg.domain.usecase.BuscarGastosUseCase
import com.angel.gg.presentation.i18n.Strings
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

enum class TipoFecha { DESDE, HASTA, ENTRE }

data class BuscadorUiState(
    val query            : String      = "",
    val resultados       : List<Gasto> = emptyList(),
    val buscando         : Boolean     = false,
    val sinResultados    : Boolean     = false,
    val mensajeError     : String?     = null,
    val filtroFechaActivo: Boolean     = false,
    val tipoFecha        : TipoFecha   = TipoFecha.DESDE,
    val fechaDesde       : String      = "",
    val fechaHasta       : String      = ""
)

@OptIn(FlowPreview::class)
class BuscadorViewModel(
    private val buscarGastosUseCase: BuscarGastosUseCase,
    private val buscarPorFechaUseCase: BuscarGastosPorFechaUseCase
) : ViewModel() {

    private val _state    = MutableStateFlow(BuscadorUiState())
    val state: StateFlow<BuscadorUiState> = _state

    // Flow interno del texto ingresado para el debounce
    private val _queryFlow = MutableStateFlow("")

    init {
        viewModelScope.launch {
            _queryFlow
                // Espera 400ms después del último caracter antes de buscar
                .debounce(400)
                .distinctUntilChanged()
                .collect { ejecutarBusqueda() }
        }
    }

    fun onQueryChange(query: String) {
        _state.value = _state.value.copy(
            query        = query,
            sinResultados = false,
            mensajeError  = null
        )
        _queryFlow.value = query
        // Si no hay debounce necesario (vacío o combinado con fecha), buscar ya.
        if (query.isBlank() || _state.value.filtroFechaActivo) {
            ejecutarBusqueda()
        }
    }

    fun onFiltroFechaActivoChange(activo: Boolean) {
        _state.value = _state.value.copy(
            filtroFechaActivo = activo,
            resultados        = emptyList(),
            sinResultados     = false,
            mensajeError      = null,
            fechaDesde        = if (activo) _state.value.fechaDesde else "",
            fechaHasta        = if (activo) _state.value.fechaHasta else ""
        )
        ejecutarBusqueda()
    }

    fun onTipoFechaChange(tipo: TipoFecha) {
        _state.value = _state.value.copy(
            tipoFecha     = tipo,
            resultados    = emptyList(),
            sinResultados = false,
            mensajeError  = null
        )
        ejecutarBusqueda()
    }

    fun onFechaDesdeChange(valor: String) {
        _state.value = _state.value.copy(fechaDesde = valor, sinResultados = false, mensajeError = null)
        ejecutarBusqueda()
    }

    fun onFechaHastaChange(valor: String) {
        _state.value = _state.value.copy(fechaHasta = valor, sinResultados = false, mensajeError = null)
        ejecutarBusqueda()
    }

    private fun fechaLista(s: BuscadorUiState = _state.value): Boolean {
        if (!s.filtroFechaActivo) return false
        return when (s.tipoFecha) {
            TipoFecha.DESDE -> s.fechaDesde.isNotBlank()
            TipoFecha.HASTA -> s.fechaHasta.isNotBlank()
            TipoFecha.ENTRE -> s.fechaDesde.isNotBlank() && s.fechaHasta.isNotBlank()
        }
    }

    private fun ejecutarBusqueda() {
        val actual = _state.value
        val usarFecha = fechaLista(actual)
        val usarTexto = actual.query.trim().length >= 2

        if (!usarFecha && !usarTexto) {
            _state.value = actual.copy(resultados = emptyList(), buscando = false, sinResultados = false)
            return
        }

        viewModelScope.launch {
            _state.value = _state.value.copy(buscando = true, mensajeError = null)

            val resultados: List<Gasto>? = if (usarFecha) {
                val tipo = when (actual.tipoFecha) {
                    TipoFecha.DESDE -> BuscarGastosPorFechaUseCase.Tipo.DESDE
                    TipoFecha.HASTA -> BuscarGastosPorFechaUseCase.Tipo.HASTA
                    TipoFecha.ENTRE -> BuscarGastosPorFechaUseCase.Tipo.ENTRE
                }
                when (val r = buscarPorFechaUseCase(tipo = tipo, desde = actual.fechaDesde, hasta = actual.fechaHasta)) {
                    is BuscarGastosPorFechaUseCase.Resultado.Exito -> r.resultados
                    is BuscarGastosPorFechaUseCase.Resultado.SinResultados -> emptyList()
                    is BuscarGastosPorFechaUseCase.Resultado.Fallo -> {
                        _state.value = _state.value.copy(
                            resultados = emptyList(),
                            buscando = false,
                            sinResultados = false,
                            mensajeError = when (r.error) {
                                BuscarGastosPorFechaUseCase.Error.FechaInvalida -> Strings.t("vm.errFecha")
                                BuscarGastosPorFechaUseCase.Error.RangoInvalido -> Strings.t("buscador.rangoInvalido")
                            }
                        )
                        return@launch
                    }
                }
            } else {
                when (val r = buscarGastosUseCase(actual.query)) {
                    is BuscarGastosUseCase.Resultado.Exito -> r.resultados
                    is BuscarGastosUseCase.Resultado.SinResultados -> emptyList()
                    is BuscarGastosUseCase.Resultado.Fallo -> {
                        _state.value = _state.value.copy(
                            resultados = emptyList(),
                            buscando = false,
                            sinResultados = false,
                            mensajeError = Strings.t("vm.busquedaMinima")
                        )
                        return@launch
                    }
                }
            }

            val filtrados = if (usarFecha && usarTexto) {
                val q = actual.query.trim().lowercase()
                resultados.orEmpty().filter { it.descripcion.lowercase().contains(q) }
            } else {
                resultados.orEmpty()
            }

            _state.value = _state.value.copy(
                resultados = filtrados,
                buscando = false,
                sinResultados = filtrados.isEmpty()
            )
        }
    }

    fun limpiar() {
        _state.value = BuscadorUiState()
        _queryFlow.value = ""
    }
}
