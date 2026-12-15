package com.angel.gg.domain.usecase

import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.repository.GastoCategoriaDb
import com.angel.gg.domain.repository.GastoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BuscarGastosPorFechaUseCaseTest {

    private class RepoGastosFake : GastoRepository {
        val datos = mutableListOf<Gasto>()
        override fun obtenerPorMes(anio: Int, mes: Int): Flow<List<Gasto>> = flowOf(emptyList())
        override fun obtenerGastosPorCategoriaMes(anio: Int, mes: Int): Flow<List<GastoCategoriaDb>> = flowOf(emptyList())
        override suspend fun obtenerPorId(id: String): Gasto? = datos.find { it.id == id }
        override suspend fun obtenerPorIdPadre(idPadre: String): List<Gasto> = datos.filter { it.idPadre == idPadre }
        override suspend fun buscarPorDescripcion(query: String): List<Gasto> = emptyList()
        override suspend fun totalPorMes(anio: Int, mes: Int): Double = 0.0
        override suspend fun obtenerPorRango(desde: String, hasta: String): List<Gasto> =
            datos.filter { it.fecha >= desde && it.fecha <= hasta }
        override suspend fun insertar(gasto: Gasto) { datos.add(gasto) }
        override suspend fun insertarSerieCuotas(gastos: List<Gasto>) { datos.addAll(gastos) }
        override suspend fun actualizarUno(gasto: Gasto) {}
        override suspend fun actualizarCuotasFuturas(idPadre: String, desdeCuota: Int, monto: Double, descripcion: String, categoriaId: String) {}
        override suspend fun actualizarTodaSerie(idPadre: String, monto: Double, descripcion: String, categoriaId: String) {}
        override suspend fun eliminarUno(id: String) {}
        override suspend fun eliminarCuotasFuturas(idPadre: String, desdeCuota: Int) {}
        override suspend fun eliminarTodaSerie(idPadre: String) {}
        override suspend fun contarGastosPorCategoria(categoriaId: String): Int = 0
    }

    private fun gasto(id: String, fecha: String) = Gasto(
        id = id,
        monto = 10.0,
        descripcion = "Gasto $id",
        categoriaId = "cat1",
        categoriaNombre = "Hogar",
        categoriaColor = "#000000",
        categoriaIcono = "",
        fecha = fecha,
        anio = fecha.substring(0, 4).toInt(),
        mes = fecha.substring(5, 7).toInt()
    )

    private fun caso(): Pair<BuscarGastosPorFechaUseCase, RepoGastosFake> {
        val repo = RepoGastosFake()
        repo.datos.addAll(
            listOf(
                gasto("a", "2026-01-10"),
                gasto("b", "2026-02-15"),
                gasto("c", "2026-03-20")
            )
        )
        return BuscarGastosPorFechaUseCase(repo) to repo
    }

    @Test
    fun desdeDevuelveGastosDesdeLaFechaIndicada() {
        runBlocking {
            val (useCase, _) = caso()
            val r = useCase(BuscarGastosPorFechaUseCase.Tipo.DESDE, desde = "2026-02-01", hasta = null)
            val exito = assertIs<BuscarGastosPorFechaUseCase.Resultado.Exito>(r)
            assertEquals(listOf("c", "b"), exito.resultados.map { it.id })
        }
    }

    @Test
    fun hastaDevuelveGastosHastaLaFechaIndicada() {
        runBlocking {
            val (useCase, _) = caso()
            val r = useCase(BuscarGastosPorFechaUseCase.Tipo.HASTA, desde = null, hasta = "2026-02-15")
            val exito = assertIs<BuscarGastosPorFechaUseCase.Resultado.Exito>(r)
            assertEquals(listOf("b", "a"), exito.resultados.map { it.id })
        }
    }

    @Test
    fun entreDevuelveGastosDentroDelRango() {
        runBlocking {
            val (useCase, _) = caso()
            val r = useCase(BuscarGastosPorFechaUseCase.Tipo.ENTRE, desde = "2026-01-10", hasta = "2026-02-15")
            val exito = assertIs<BuscarGastosPorFechaUseCase.Resultado.Exito>(r)
            assertEquals(listOf("b", "a"), exito.resultados.map { it.id })
        }
    }

    @Test
    fun rangoInvertidoDevuelveError() {
        runBlocking {
            val (useCase, _) = caso()
            val r = useCase(BuscarGastosPorFechaUseCase.Tipo.ENTRE, desde = "2026-03-01", hasta = "2026-02-01")
            val fallo = assertIs<BuscarGastosPorFechaUseCase.Resultado.Fallo>(r)
            assertIs<BuscarGastosPorFechaUseCase.Error.RangoInvalido>(fallo.error)
        }
    }

    @Test
    fun fechaInvalidaDevuelveError() {
        runBlocking {
            val (useCase, _) = caso()
            val r = useCase(BuscarGastosPorFechaUseCase.Tipo.DESDE, desde = "mala", hasta = null)
            val fallo = assertIs<BuscarGastosPorFechaUseCase.Resultado.Fallo>(r)
            assertIs<BuscarGastosPorFechaUseCase.Error.FechaInvalida>(fallo.error)
        }
    }
}
