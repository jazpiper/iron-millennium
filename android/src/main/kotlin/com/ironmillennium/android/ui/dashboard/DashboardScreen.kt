package com.ironmillennium.android.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironmillennium.android.ui.theme.*
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onExitGame: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    val defconColor = when (state.defcon) {
        1 -> RedAlert
        2 -> RedAlert
        3 -> AmberWarning
        4 -> TerminalAmber
        else -> RadarGreen
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BunkerVoid)
            .padding(16.dp)
            .verticalScroll(scrollState)
    ) {
        // Top Bar: Nation & Date
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderTactical)
                .background(BunkerNavy)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${state.nationName} [${state.nationId}]",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "TURN ${state.turn} | ${state.dateDisplay}",
                    color = TerminalAmber,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .border(1.dp, defconColor)
                    .background(PanelSurface)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "DEFCON ${state.defcon}",
                    color = defconColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Key Metrics Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderTactical)
                .background(PanelSurface)
                .padding(14.dp)
        ) {
            Text(
                text = "[ MACROECONOMIC & DOMESTIC INDICATORS ]",
                color = RadarGreen,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(12.dp))

            MetricRow(
                label = "GDP (국내총생산)",
                value = "$${DashboardViewModel.formatBillions(state.gdp)}B",
                accentColor = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetricRow(
                label = "TREASURY (국고 잔고)",
                value = "$${DashboardViewModel.formatBillions(state.treasury)}B",
                accentColor = RadarGreen
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetricRow(
                label = "STABILITY (국가 안정도)",
                value = "${"%.1f".format(Locale.US, state.stability)}%",
                accentColor = if (state.stability < 40.0) RedAlert else TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetricRow(
                label = "PUBLIC OPINION (국민 지지율)",
                value = "${"%.1f".format(Locale.US, state.publicOpinion)}%",
                accentColor = if (state.publicOpinion < 35.0) RedAlert else TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // First Session Hint (non-modal)
        if (state.showFirstSessionHint) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TerminalAmber)
                    .background(PanelSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI 서술은 설정에서 켤 수 있습니다",
                        color = TerminalAmber,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenSettings)
                    )
                    Row {
                        Text(
                            text = "[설정]",
                            color = RadarGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 6.dp)
                        )
                        Text(
                            text = "[닫기]",
                            color = TextDim,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clickable { viewModel.dismissFirstSessionHint() }
                                .padding(horizontal = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Last Turn Log or Error line
        if (state.errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, RedAlert)
                    .background(PanelSurface)
                    .padding(12.dp)
            ) {
                Text(
                    text = "[!] ERROR: ${state.errorMessage}",
                    color = RedAlert,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        } else if (state.lastTurnSummary != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderTactical)
                    .background(BunkerNavy)
                    .padding(12.dp)
            ) {
                Text(
                    text = "LOG: ${state.lastTurnSummary}",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Action Buttons
        Button(
            onClick = { viewModel.advanceTurn() },
            enabled = !state.isProcessing,
            colors = ButtonDefaults.buttonColors(
                containerColor = RadarGreen,
                contentColor = BunkerVoid,
                disabledContainerColor = PanelSurface,
                disabledContentColor = TextDim
            ),
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .border(1.dp, if (state.isProcessing) BorderTactical else RadarGreen)
        ) {
            if (state.isProcessing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = TextDim,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "시뮬레이션 연산 중...",
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                Text(
                    text = "다음 턴",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onExitGame,
            colors = ButtonDefaults.buttonColors(
                containerColor = PanelSurface,
                contentColor = TextSecondary
            ),
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .border(1.dp, BorderTactical)
        ) {
            Text(
                text = "작전 종료 (국가 선택으로)",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "* IN-MEMORY SIMULATION MODE (PERSISTENCE DEFERRED)",
            color = TextDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = accentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
