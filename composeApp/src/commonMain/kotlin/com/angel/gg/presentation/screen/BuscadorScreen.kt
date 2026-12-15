package com.angel.gg.presentation.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.angel.gg.domain.model.Gasto
import com.angel.gg.presentation.i18n.Strings
import com.angel.gg.presentation.i18n.tr
import com.angel.gg.presentation.viewmodel.BuscadorViewModel
import com.angel.gg.presentation.viewmodel.TipoFecha
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuscadorScreen(
    onVolver          : () -> Unit,
    onVerDetalleCuotas: (String) -> Unit,
    viewModel         : BuscadorViewModel = koinInject()
) {
    val state by viewModel.state.collectAsState()
    var mostrarPickerDesde by remember { mutableStateOf(false) }
    var mostrarPickerHasta by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("buscador.titulo")) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(AppIcons.Volver, contentDescription = tr("comun.volver"))
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value         = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder   = { Text(tr("buscador.placeholder")) },
                singleLine    = true,
                trailingIcon  = {
                    if (state.query.isNotBlank() || state.filtroFechaActivo) {
                        IconButton(onClick = viewModel::limpiar) {
                            Icon(AppIcons.Limpiar, contentDescription = tr("buscador.limpiar"))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.filtroFechaActivo,
                    onClick  = { viewModel.onFiltroFechaActivoChange(!state.filtroFechaActivo) },
                    label    = { Text(tr("buscador.modoFecha")) }
                )
            }

            if (state.filtroFechaActivo) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.tipoFecha == TipoFecha.DESDE,
                        onClick  = { viewModel.onTipoFechaChange(TipoFecha.DESDE) },
                        label    = { Text(tr("buscador.tipoDesde")) }
                    )
                    FilterChip(
                        selected = state.tipoFecha == TipoFecha.HASTA,
                        onClick  = { viewModel.onTipoFechaChange(TipoFecha.HASTA) },
                        label    = { Text(tr("buscador.tipoHasta")) }
                    )
                    FilterChip(
                        selected = state.tipoFecha == TipoFecha.ENTRE,
                        onClick  = { viewModel.onTipoFechaChange(TipoFecha.ENTRE) },
                        label    = { Text(tr("buscador.tipoEntre")) }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.tipoFecha == TipoFecha.DESDE || state.tipoFecha == TipoFecha.ENTRE) {
                        SelectorFecha(
                            etiqueta = tr("buscador.desde"),
                            valor    = state.fechaDesde,
                            onClick  = { mostrarPickerDesde = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (state.tipoFecha == TipoFecha.HASTA || state.tipoFecha == TipoFecha.ENTRE) {
                        SelectorFecha(
                            etiqueta = tr("buscador.hasta"),
                            valor    = state.fechaHasta,
                            onClick  = { mostrarPickerHasta = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            state.mensajeError?.let { mensaje ->
                Text(
                    text = mensaje,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            val sinEntrada = state.query.trim().length < 2 && !(
                state.filtroFechaActivo && when (state.tipoFecha) {
                    TipoFecha.DESDE -> state.fechaDesde.isNotBlank()
                    TipoFecha.HASTA -> state.fechaHasta.isNotBlank()
                    TipoFecha.ENTRE -> state.fechaDesde.isNotBlank() && state.fechaHasta.isNotBlank()
                }
            )

            when {
                state.buscando -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                state.sinResultados -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (state.query.trim().length >= 2)
                                tr("buscador.sinResultados", state.query.trim())
                            else
                                tr("buscador.sinResultadosFecha"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                state.resultados.isEmpty() && sinEntrada -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            tr("buscador.empezar"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier            = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }
                        items(state.resultados, key = { it.id }) { gasto ->
                            ResultadoBusquedaItem(
                                gasto   = gasto,
                                onClick = {
                                    if (gasto.esCuota) onVerDetalleCuotas(gasto.id)
                                }
                            )
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    if (mostrarPickerDesde) {
        PickerFecha(
            fechaActual = state.fechaDesde,
            onDismiss   = { mostrarPickerDesde = false },
            onConfirm   = {
                viewModel.onFechaDesdeChange(it)
                mostrarPickerDesde = false
            }
        )
    }
    if (mostrarPickerHasta) {
        PickerFecha(
            fechaActual = state.fechaHasta,
            onDismiss   = { mostrarPickerHasta = false },
            onConfirm   = {
                viewModel.onFechaHastaChange(it)
                mostrarPickerHasta = false
            }
        )
    }
}

@Composable
private fun SelectorFecha(
    etiqueta: String,
    valor: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = valor.ifBlank { tr("registrar.seleccionarFecha") },
                style = MaterialTheme.typography.bodyMedium,
                color = if (valor.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerFecha(
    fechaActual: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val millisInicial = remember(fechaActual) {
        runCatching {
            java.time.LocalDate.parse(fechaActual)
                .atStartOfDay(java.time.ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = millisInicial)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis ?: return@TextButton
                    val fecha = java.time.Instant.ofEpochMilli(millis)
                        .atZone(java.time.ZoneOffset.UTC)
                        .toLocalDate()
                    onConfirm(fecha.toString())
                }
            ) { Text(tr("comun.aceptar")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("comun.cancelar")) }
        }
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun ResultadoBusquedaItem(gasto: Gasto, onClick: () -> Unit) {
    Card(
        onClick  = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier              = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gasto.descripcion,     style = MaterialTheme.typography.bodyLarge)
                Text(gasto.categoriaNombre, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
                // Muestra la fecha y mes para ubicar el registro (Tarjeta 8, CA2)
                Text(
                    "${gasto.fecha} · ${Strings.mes(gasto.mes)} ${gasto.anio}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatMonto(gasto.monto),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}