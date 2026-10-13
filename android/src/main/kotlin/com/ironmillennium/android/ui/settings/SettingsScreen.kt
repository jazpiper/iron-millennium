package com.ironmillennium.android.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ironmillennium.android.ui.theme.*

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BunkerVoid)
            .padding(16.dp)
            .verticalScroll(scrollState)
    ) {
        // Header Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderTactical)
                .background(BunkerNavy)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = "[ SYSTEM CONFIGURATION // AI ENGINE ]",
                color = RadarGreen,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "설정 > AI 서술 모델",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Model List
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            state.options.forEach { option ->
                ModelOptionCard(
                    option = option,
                    onSelect = { viewModel.selectModel(option.model) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Effective Model & Notice Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderTactical)
                .background(PanelSurface)
                .padding(14.dp)
        ) {
            Text(
                text = "[ RUNTIME STATUS ]",
                color = RadarGreen,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "적용 모델: ${state.effectiveModel.displayNameKo}",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            if (state.effectiveNotice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "[*] ${state.effectiveNotice}",
                    color = TerminalAmber,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (state.downloadStatusNotice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "[!] ${state.downloadStatusNotice}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Back Button
        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = PanelSurface,
                contentColor = TextPrimary
            ),
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(1.dp, BorderTactical)
        ) {
            Text(
                text = "뒤로 가기",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun ModelOptionCard(
    option: ModelOptionUiState,
    onSelect: () -> Unit
) {
    val borderColor = when {
        option.isSelected -> RadarGreen
        !option.isAvailable -> BorderTactical.copy(alpha = 0.5f)
        else -> BorderTactical
    }
    val cardBackground = when {
        option.isSelected -> BunkerNavy
        !option.isAvailable -> PanelSurface.copy(alpha = 0.6f)
        else -> PanelSurface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor)
            .background(cardBackground)
            .then(
                if (option.isAvailable) {
                    Modifier.clickable(onClick = onSelect)
                } else {
                    Modifier
                }
            )
            .padding(14.dp)
    ) {
        // Title Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = if (option.isSelected) "(●)" else "( )",
                    color = if (option.isSelected) RadarGreen else TextDim,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = option.displayName,
                    color = if (option.isAvailable) TextPrimary else TextDim,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (option.isRecommended) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .border(1.dp, TerminalAmber)
                            .background(BunkerVoid)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "추천",
                            color = TerminalAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                if (option.isSelected) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .border(1.dp, RadarGreen)
                            .background(BunkerVoid)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "선택됨",
                            color = RadarGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Text(
                text = option.downloadSize,
                color = if (option.isAvailable) TerminalAmber else TextDim,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Summary
        Text(
            text = option.summary,
            color = if (option.isAvailable) TextSecondary else TextDim,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )

        // Unavailable reason
        if (!option.isAvailable && option.unavailableReason != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "사용 불가: ${option.unavailableReason}",
                color = RedAlert,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
