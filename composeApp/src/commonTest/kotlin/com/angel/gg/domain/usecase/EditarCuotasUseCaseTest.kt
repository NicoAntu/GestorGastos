package com.angel.gg.domain.usecase

import com.angel.gg.domain.model.Categoria
import com.angel.gg.domain.model.Gasto
import com.angel.gg.domain.repository.CategoriaRepository
import com.angel.gg.domain.repository.GastoCategoriaDb
import com.angel.gg.domain.repository.GastoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class EditarCuotasUseCaseTest {

    private class RepoGastosFake : GastoRepository {
        val datos = mutableListOf<Gasto>()
        override fun obtenerPorMes(anio: Int, mes: Int): Flow<List<Gasto>> =
            flowOf(datos.filter { it.anio == anio && it.mes == mes })
        override fun obtenerGastosPorCategoriaMes(anio: Int, mes: Int): Flow<List<GastoCategoriaDb>> =
            flowOf(emptyList())
        override suspend fun obtenerPorId(id: String): Gasto? = datos.find { it.id == id }
        override suspend fun obtenerPorIdPadre(idPadre: String): List<Gasto> =
            datos.filter { it.idPadre == idPadre }.sortedBy { it.cuotaActual }
        override suspend fun buscarPorDescripcion(query: String): List<Gasto> =
            datos.filter { it.descripcion.contains(query) }
        override suspend fun totalPorMes(anio: Int, mes: Int): Double = 0.0
        override suspend fun obtenerPorRango(desde: String, hasta: String): List<Gasto> =
            datos.filter { it.fecha >= desde && it.fecha <= hasta }
        override suspend fun insertar(gasto: Gasto) { datos.add(gasto) }
        override suspend fun insertarSerieCuotas(gastos: List<Gasto>) { datos.addAll(gastos) }
        override suspend fun actualizarUno(gasto: Gasto) {
            val i = datos.indexOfFirst { it.id == gasto.id }
            if (i != -1) datos[i] = gasto
        }
        override suspend fun actualizarCuotasFuturas(
            idPadre: String,
            desdeCuota: Int,
            monto: Double,
            descripcion: String,
            categoriaId: String
        ) {}
        override suspend fun actualizarTodaSerie(
            idPadre: String,
            monto: Double,
            descripcion: String,
            categoriaId: String
        ) {}
        override suspend fun eliminarUno(id: String) { datos.removeAll { it.id == id } }
        override suspend fun eliminarCuotasFuturas(idPadre: String, desdeCuota: Int) {}
        override suspend fun eliminarTodaSerie(idPadre: String) {}
        override suspend fun contarGastosPorCategoria(categoriaId: String): Int =
            datos.count { it.categoriaId == categoriaId }
    }

    private class RepoCategoriasFake : CategoriaRepository {
        private val datos = listOf(
            Categoria(
                id = "cat1",
                nombre = "Hogar",
                descripcion = null,
                color = "#4F46E5",
                icono = "",
                orden = 0,
                fijada = false
            )
        )
        override fun obtenerTodas(): Flow<List<Categoria>> = flowOf(datos)
        override suspend fun obtenerPorId(id: String): Categoria? = datos.find { it.id == id }
        override suspend fun insertar(categoria: Categoria) {}
        override suspend fun actualizar(categoria: Categoria) {}
        override suspend fun actualizarOrden(id: String, orden: Int) {}
        override suspend fun eliminar(id: String) {}
    }

    private fun caso(): Pair<EditarCuotasUseCase, RepoGastosFake> {
        val gastos = RepoGastosFake()
        gastos.datos.addAll(
            listOf(
                gasto("c1", 1, "2026-12-01"),
                gasto("c2", 2, "2027-01-01"),
                gasto("c3", 3, "2027-02-01")
            )
        )
        return EditarCuotasUseCase(gastos, RepoCategoriasFake()) to gastos
    }

    private fun gasto(id: String, cuota: Int, fecha: String) = Gasto(
        id = id,
        monto = 100.0,
        descripcion = "TV",
        categoriaId = "cat1",
        categoriaNombre = "Hogar",
        categoriaColor = "#4F46E5",
        categoriaIcono = "",
        fecha = fecha,
        anio = fecha.substring(0, 4).toInt(),
        mes = fecha.substring(5, 7).toInt(),
        cuotaActual = cuota,
        cuotaTotal = 3,
        idPadre = "p1"
    )

    private fun editar(
        useCase: EditarCuotasUseCase,
        alcance: EditarCuotasUseCase.AlcanceEdicion,
        fecha: String = "2027-01-15"
    ) = runBlocking {
        useCase(
            gastoId = "c2",
            monto = 150.0,
            descripcion = "TV nueva",
            categoriaId = "cat1",
            fecha = fecha,
            alcance = alcance
        )
    }

    @Test
    fun soloEstaCambiaLaFechaDeLaCuotaSeleccionada() {
        val (useCase, gastos) = caso()

        assertIs<EditarCuotasUseCase.Resultado.Exito>(
            editar(useCase, EditarCuotasUseCase.AlcanceEdicion.SOLO_ESTA)
        )

        val c1 = gastos.datos.single { it.id == "c1" }
        val c2 = gastos.datos.single { it.id == "c2" }
        val c3 = gastos.datos.single { it.id == "c3" }
        assertEquals("2026-12-01", c1.fecha)
        assertEquals("2027-01-15", c2.fecha)
        assertEquals(2027, c2.anio)
        assertEquals(1, c2.mes)
        assertEquals(150.0, c2.monto)
        assertEquals("TV nueva", c2.descripcion)
        assertEquals("2027-02-01", c3.fecha)
    }

    @Test
    fun futurasDesplazaLasFechasManteniendoLaCadenciaMensual() {
        val (useCase, gastos) = caso()

        assertIs<EditarCuotasUseCase.Resultado.Exito>(
            editar(useCase, EditarCuotasUseCase.AlcanceEdicion.FUTURAS)
        )

        assertEquals("2026-12-01", gastos.datos.single { it.id == "c1" }.fecha)
        assertEquals("2027-01-15", gastos.datos.single { it.id == "c2" }.fecha)
        assertEquals("2027-02-15", gastos.datos.single { it.id == "c3" }.fecha)
        assertEquals("TV", gastos.datos.single { it.id == "c1" }.descripcion)
        assertEquals("TV nueva", gastos.datos.single { it.id == "c3" }.descripcion)
    }

    @Test
    fun todaLaSerieRecalculaLasFechasDesdeLaCuotaSeleccionada() {
        val (useCase, gastos) = caso()

        assertIs<EditarCuotasUseCase.Resultado.Exito>(
            editar(useCase, EditarCuotasUseCase.AlcanceEdicion.TODA_LA_SERIE)
        )

        assertEquals("2026-12-15", gastos.datos.single { it.id == "c1" }.fecha)
        assertEquals("2027-01-15", gastos.datos.single { it.id == "c2" }.fecha)
        assertEquals("2027-02-15", gastos.datos.single { it.id == "c3" }.fecha)
    }

    @Test
    fun sinFechaNoModificaLasFechasDeLaSerie() {
        val (useCase, gastos) = caso()

        assertIs<EditarCuotasUseCase.Resultado.Exito>(
            runBlocking {
                useCase(
                    gastoId = "c2",
                    monto = 150.0,
                    descripcion = "TV nueva",
                    categoriaId = "cat1",
                    alcance = EditarCuotasUseCase.AlcanceEdicion.FUTURAS
                )
            }
        )

        assertEquals("2026-12-01", gastos.datos.single { it.id == "c1" }.fecha)
        assertEquals("2027-01-01", gastos.datos.single { it.id == "c2" }.fecha)
        assertEquals("2027-02-01", gastos.datos.single { it.id == "c3" }.fecha)
        assertEquals("TV nueva", gastos.datos.single { it.id == "c3" }.descripcion)
    }

    @Test
    fun mismaFechaNoNormalizaUnaSerieIrregular() {
        val gastos = RepoGastosFake()
        gastos.datos.addAll(
            listOf(
                gasto("c1", 1, "2026-01-31"),
                gasto("c2", 2, "2026-02-28"),
                gasto("c3", 3, "2026-03-31")
            )
        )
        val useCase = EditarCuotasUseCase(gastos, RepoCategoriasFake())

        assertIs<EditarCuotasUseCase.Resultado.Exito>(
            runBlocking {
                useCase(
                    gastoId = "c2",
                    monto = 150.0,
                    descripcion = "TV nueva",
                    categoriaId = "cat1",
                    fecha = "2026-02-28",
                    alcance = EditarCuotasUseCase.AlcanceEdicion.FUTURAS
                )
            }
        )

        assertEquals("2026-01-31", gastos.datos.single { it.id == "c1" }.fecha)
        assertEquals("2026-02-28", gastos.datos.single { it.id == "c2" }.fecha)
        assertEquals("2026-03-31", gastos.datos.single { it.id == "c3" }.fecha)
        assertEquals("TV nueva", gastos.datos.single { it.id == "c3" }.descripcion)
    }

    @Test
    fun fechaInvalidaDevuelveError() {
        val (useCase, _) = caso()

        val r = editar(useCase, EditarCuotasUseCase.AlcanceEdicion.SOLO_ESTA, fecha = "no-es-fecha")

        assertIs<EditarCuotasUseCase.Resultado.Fallo>(r)
        assertIs<EditarCuotasUseCase.Error.FechaInvalida>(r.error)
    }
}
