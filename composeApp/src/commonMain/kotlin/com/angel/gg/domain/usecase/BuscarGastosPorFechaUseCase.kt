package com.angel.gg.domain.usecase

import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.repository.GastoRepository
import java.time.LocalDate

class BuscarGastosPorFechaUseCase(
    private val gastoRepository: GastoRepository
) {
    enum class Tipo { DESDE, HASTA, ENTRE }

    sealed class Error {
        data object FechaInvalida : Error()
        data object RangoInvalido : Error()
    }

    sealed class Resultado {
        data class Exito(val resultados: List<Gasto>) : Resultado()
        data object SinResultados : Resultado()
        data class Fallo(val error: Error) : Resultado()
    }

    suspend operator fun invoke(
        tipo: Tipo,
        desde: String?,
        hasta: String?
    ): Resultado {
        val fechaDesde = when (tipo) {
            Tipo.DESDE, Tipo.ENTRE -> parsear(desde) ?: return Resultado.Fallo(Error.FechaInvalida)
            Tipo.HASTA -> LocalDate.parse("0001-01-01")
        }
        val fechaHasta = when (tipo) {
            Tipo.HASTA, Tipo.ENTRE -> parsear(hasta) ?: return Resultado.Fallo(Error.FechaInvalida)
            Tipo.DESDE -> LocalDate.parse("9999-12-31")
        }

        if (fechaDesde.isAfter(fechaHasta)) {
            return Resultado.Fallo(Error.RangoInvalido)
        }

        val resultados = gastoRepository.obtenerPorRango(
            desde = fechaDesde.toString(),
            hasta = fechaHasta.toString()
        ).sortedByDescending { it.fecha }

        return if (resultados.isEmpty()) Resultado.SinResultados
        else Resultado.Exito(resultados)
    }

    private fun parsear(valor: String?): LocalDate? {
        if (valor.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(valor) }.getOrNull()
    }
}
