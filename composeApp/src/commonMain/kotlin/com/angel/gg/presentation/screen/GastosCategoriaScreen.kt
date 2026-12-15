package com.angel.gg.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.angel.gg.presentation.AppTheme
import com.angel.gg.presentation.i18n.Strings
import com.angel.gg.presentation.i18n.tr
import com.angel.gg.presentation.viewmodel.GastosCategoriaViewModel
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GastosCategoriaScreen(
    anio              : Int,
    mes               : Int,
    categoriaId       : String,
    onVolver          : () -> Unit,
    onVerDetalleCuota : (String) -> Unit,
    onEditarGasto     : (String) -> Unit,
    viewModel         : GastosCategoriaViewModel = koinInject()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(categoriaId, anio, mes) {
        viewModel.cargar(categoriaId, anio, mes)
    }

    Scaffold(
        containerColor = AppTheme.BgDark,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            state.categoria?.nombre ?: tr("categorias.titulo"),
                            color      = AppTheme.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${Strings.mes(mes)} $anio",
                            color    = AppTheme.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(AppIcons.Volver, contentDescription = tr("comun.volver"), tint = AppTheme.TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppTheme.CardDark)
            )
        }
    ) { padding ->

        if (state.cargando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppTheme.Indigo)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier            = Modifier.fillMaxSize().padding(padding).background(AppTheme.BgDark),
            contentPadding      = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    colors   = CardDefaults.cardColors(containerColor = AppTheme.CardDark),
                    shape    = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier              = Modifier.padding(20.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tr("categorias.totalGastado"), color = AppTheme.TextMuted, fontSize = 12.sp)
                            Text(
                                formatMonto(state.gastos.sumOf { it.monto }),
                                color      = AppTheme.Red,
                                fontWeight = FontWeight.Bold,
                                fontSize   = 24.sp
                            )
                        }
                        Text(
                            tr("home.registros", state.gastos.size),
                            color    = AppTheme.TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (state.gastos.isEmpty()) {
                item {
                    Box(
                        modifier         = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr("home.sinMovimientos"), color = AppTheme.TextSubtle, fontSize = 15.sp)
                    }
                }
            } else {
                items(state.gastos, key = { it.id }) { gasto ->
                    GastoItemDark(
                        gasto      = gasto,
                        categorias = state.categoria?.let { listOf(it) } ?: emptyList(),
                        onEditar   = { onEditarGasto(gasto.id) },
                        onEliminar = {},
                        onClick    = {
                            if (gasto.esCuota) onVerDetalleCuota(gasto.id)
                            else onEditarGasto(gasto.id)
                        },
                        showActions = false
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
