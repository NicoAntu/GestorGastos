package com.angel.gg.domain.usecase

import com.angel.gg.domain.model.Categoria
import com.angel.gg.domain.model.FilaImportada
import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.model.IngresoMensual
import com.angel.gg.domain.model.ImportacionResultado
import com.angel.gg.domain.model.ResultadoImportacion
import com.angel.gg.domain.model.ResumenImportacion
import com.angel.gg.domain.repository.CategoriaRepository
import com.angel.gg.domain.repository.GastoRepository
import com.angel.gg.domain.repository.IngresoMensualRepository
import kotlinx.coroutines.flow.first

class ImportarGastosUseCase(
    private val gastoRepository: GastoRepository,
    private val categoriaRepository: CategoriaRepository,
    private val ingresoMensualRepository: IngresoMensualRepository,
    private val gestionarCategoriaUseCase: GestionarCategoriaUseCase
) {
    private data class DedupKey(
        val monto: Double,
        val descripcion: String,
        val categoriaNombre: String,
        val fecha: String
    ) {
        companion object {
            fun de(gasto: Gasto) =
                DedupKey(gasto.monto, gasto.descripcion.trim().lowercase(), gasto.categoriaNombre.trim().lowercase(), gasto.fecha)
            fun deFila(monto: Double, descripcion: String, categoriaNombre: String, fecha: String) =
                DedupKey(monto, descripcion.trim().lowercase(), categoriaNombre.trim().lowercase(), fecha)
        }
    }

    // Identifica una serie de cuotas dentro del archivo. No hay un id de serie en el
    // xlsx, así que se reconstruye por descripción + categoría + total de cuotas y el
    // mes en que debería haber empezado la serie (fecha - (cuotaActual - 1) meses).
    private data class SerieKey(
        val descripcion: String,
        val categoriaNombre: String,
        val cuotaTotal: Int,
        val inicioAnioMes: Int
    )

    private fun claveSerie(fila: FilaImportada): SerieKey? {
        if (!fila.esCuota) return null
        val actual = fila.cuotaActual ?: return null
        val total = fila.cuotaTotal ?: return null
        if (actual < 1 || total < 2 || actual > total) return null
        val inicio = fila.fecha.minusMonths((actual - 1).toLong())
        return SerieKey(
            descripcion = fila.descripcion.trim().lowercase(),
            categoriaNombre = fila.categoriaNombre.trim().lowercase(),
            cuotaTotal = total,
            inicioAnioMes = inicio.year * 100 + inicio.monthValue
        )
    }

    suspend operator fun invoke(datos: ResultadoImportacion): ImportacionResultado {
        if (datos.filas.isEmpty()) return ImportacionResultado.SinGastos

        val desde = datos.filas.minOf { it.fecha }.toString()
        val hasta = datos.filas.maxOf { it.fecha }.toString()
        val existentes = HashSet<DedupKey>()
        gastoRepository.obtenerPorRango(desde, hasta).forEach { existentes.add(DedupKey.de(it)) }

        val categorias = HashMap<String, Categoria>()
        categoriaRepository.obtenerTodas().first().forEach {
            categorias[it.nombre.trim().lowercase()] = it
        }
        var creadas = 0

        suspend fun resolver(nombre: String): Categoria {
            val clave = nombre.trim().lowercase()
            categorias[clave]?.let { return it }
            val resultado = gestionarCategoriaUseCase.crear(nombre, null, "#4F46E5", "default", false)
            val categoria = (resultado as? GestionarCategoriaUseCase.Resultado.Exito)?.categoria
                ?: throw IllegalStateException("no se pudo crear la categoría $nombre")
            categorias[clave] = categoria
            creadas++
            return categoria
        }

        var nuevos = 0
        var omitidos = 0
        val idPadrePorSerie = HashMap<SerieKey, String>()
        for (fila in datos.filas) {
            val clave = DedupKey.deFila(fila.monto, fila.descripcion, fila.categoriaNombre, fila.fecha.toString())
            if (clave in existentes) {
                omitidos++
                continue
            }
            val categoria = resolver(fila.categoriaNombre)
            val idPadre = claveSerie(fila)?.let { serie ->
                idPadrePorSerie.getOrPut(serie) { generarId() }
            }
            gastoRepository.insertar(
                Gasto(
                    id = generarId(),
                    monto = fila.monto,
                    descripcion = fila.descripcion.trim(),
                    categoriaId = categoria.id,
                    categoriaNombre = categoria.nombre,
                    categoriaColor = categoria.color,
                    categoriaIcono = categoria.icono,
                    fecha = fila.fecha.toString(),
                    anio = fila.fecha.year,
                    mes = fila.fecha.monthValue,
                    cuotaActual = if (idPadre != null) fila.cuotaActual else null,
                    cuotaTotal = if (idPadre != null) fila.cuotaTotal else null,
                    idPadre = idPadre
                )
            )
            existentes.add(clave)
            nuevos++
        }

        var ingresosRestaurados = 0
        for (ingreso in datos.ingresosPorMes) {
            if (ingreso.monto > 0) {
                ingresoMensualRepository.guardar(IngresoMensual(generarId(), ingreso.anio, ingreso.mes, ingreso.monto))
                ingresosRestaurados++
            }
        }

        return ImportacionResultado.Exito(
            ResumenImportacion(nuevos, omitidos, creadas, ingresosRestaurados)
        )
    }
}