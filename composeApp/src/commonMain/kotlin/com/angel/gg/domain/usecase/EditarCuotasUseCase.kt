package com.angel.gg.domain.usecase

import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.repository.CategoriaRepository
import com.angel.gg.domain.repository.GastoRepository
import java.time.LocalDate

class EditarCuotasUseCase(
    private val gastoRepository    : GastoRepository,
    private val categoriaRepository: CategoriaRepository
) {
    // Los tres alcances posibles de edición (Tarjeta 5, CA2)
    enum class AlcanceEdicion {
        SOLO_ESTA,       // Solo modifica la cuota seleccionada
        FUTURAS,         // Modifica esta cuota y todas las siguientes de la serie
        TODA_LA_SERIE    // Modifica todas las cuotas sin importar cuál está seleccionada
    }

    sealed class Error {
        data object MontoInvalido        : Error()
        data object DescripcionVacia     : Error()
        data object CategoriaInexistente : Error()
        data object GastoNoEncontrado    : Error()
        data object NoEsUnaCuota         : Error()
        data object FechaInvalida        : Error()
    }

    sealed class Resultado {
        data object Exito                : Resultado()
        data class Fallo(val error: Error) : Resultado()
    }

    suspend operator fun invoke(
        gastoId    : String,
        monto      : Double,
        descripcion: String,
        categoriaId: String,
        // Si es null, las fechas de la serie no se modifican.
        fecha      : String? = null,
        alcance    : AlcanceEdicion
    ): Resultado {

        // ── Validaciones ────────────────────────────────────────────────
        if (monto <= 0.0)
            return Resultado.Fallo(Error.MontoInvalido)

        if (descripcion.isBlank())
            return Resultado.Fallo(Error.DescripcionVacia)

        categoriaRepository.obtenerPorId(categoriaId)
            ?: return Resultado.Fallo(Error.CategoriaInexistente)

        val nuevaFecha = fecha?.let { valor ->
            runCatching { LocalDate.parse(valor) }
                .getOrElse { return Resultado.Fallo(Error.FechaInvalida) }
        }

        val gastoActual = gastoRepository.obtenerPorId(gastoId)
            ?: return Resultado.Fallo(Error.GastoNoEncontrado)

        // Solo se puede editar con alcance si el gasto pertenece a una serie
        val idPadre = gastoActual.idPadre
            ?: return Resultado.Fallo(Error.NoEsUnaCuota)
        val cuotaActual = gastoActual.cuotaActual
            ?: return Resultado.Fallo(Error.NoEsUnaCuota)

        // Si la fecha elegida es la misma que ya tenía la cuota, no se toca la
        // cadencia de la serie (evita normalizar series con días irregulares).
        val fechaCambiada = nuevaFecha != null && nuevaFecha.toString() != gastoActual.fecha

        // Conserva la fecha de cada cuota si no se pidió cambiarla.
        fun Gasto.conFecha(nueva: LocalDate?) = copy(
            monto       = monto,
            descripcion = descripcion.trim(),
            categoriaId = categoriaId,
            fecha       = if (nueva != null) nueva.toString() else this.fecha,
            anio        = if (nueva != null) nueva.year else this.anio,
            mes         = if (nueva != null) nueva.monthValue else this.mes
        )

        // ── Aplicar edición según alcance ────────────────────────────────
        when (alcance) {

            AlcanceEdicion.SOLO_ESTA -> {
                // Modifica únicamente el registro seleccionado
                gastoRepository.actualizarUno(gastoActual.conFecha(nuevaFecha))
            }

            AlcanceEdicion.FUTURAS -> {
                // Modifica esta cuota y todas las que vienen después. Si se eligió
                // una fecha, desplaza las demás mes a mes desde ella.
                gastoRepository.obtenerPorIdPadre(idPadre)
                    .filter { (it.cuotaActual ?: 0) >= cuotaActual }
                    .forEach { cuota ->
                        val fechaCuota = if (fechaCambiada) {
                            nuevaFecha.plusMonths((cuota.cuotaActual!! - cuotaActual).toLong())
                        } else {
                            null
                        }
                        gastoRepository.actualizarUno(cuota.conFecha(fechaCuota))
                    }
            }

            AlcanceEdicion.TODA_LA_SERIE -> {
                // Recalcula la serie completa tomando la fecha elegida como la de
                // esta cuota, para que todas mantengan la cadencia mensual.
                val inicio = if (fechaCambiada) {
                    nuevaFecha.minusMonths((cuotaActual - 1).toLong())
                } else {
                    null
                }
                gastoRepository.obtenerPorIdPadre(idPadre).forEach { cuota ->
                    val fechaCuota = inicio?.plusMonths(((cuota.cuotaActual ?: 1) - 1).toLong())
                    gastoRepository.actualizarUno(cuota.conFecha(fechaCuota))
                }
            }
        }

        return Resultado.Exito
    }
}