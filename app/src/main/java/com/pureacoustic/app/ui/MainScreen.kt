package com.pureacoustic.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pureacoustic.app.data.AcousticUiState
import com.pureacoustic.app.data.FreqBandPreset
import com.pureacoustic.app.data.MicDeviceOption
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.pow

private val ACOUSTIC_PANES = listOf("SPECTRUM", "PEAKS", "MIC")

@Composable
fun MainScreen(
    state: AcousticUiState,
    onRequestPermission: () -> Unit,
    onToggleFreeze: () -> Unit,
    onResetPeak: () -> Unit,
    onSelectMic: (Int) -> Unit,
    onRefreshMics: () -> Unit,
    onSelectPreset: (FreqBandPreset) -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcousticPalette.Black)
    ) {
        AcousticTopBar(
            paneTitle = ACOUSTIC_PANES[pagerState.currentPage],
            isRunning = state.isRunning,
            isFrozen = state.isFrozen,
            onToggleFreeze = onToggleFreeze,
            onResetPeak = onResetPeak
        )
        HorizontalDivider(thickness = 1.dp, color = AcousticPalette.Hairline)

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(AcousticPalette.Black)
        ) { page ->
            when (page) {
                0 -> SpectrumPane(state = state, onRequestPermission = onRequestPermission, onSelectPreset = onSelectPreset)
                1 -> PeaksPane(state = state)
                2 -> MicSelectorPane(
                    state = state,
                    onSelectMic = onSelectMic,
                    onRefreshMics = onRefreshMics
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = AcousticPalette.Hairline)
        AcousticBottomNav(
            currentPage = pagerState.currentPage,
            onSelectPage = { idx -> scope.launch { pagerState.animateScrollToPage(idx) } }
        )
    }
}

@Composable
private fun AcousticTopBar(
    paneTitle: String,
    isRunning: Boolean,
    isFrozen: Boolean,
    onToggleFreeze: () -> Unit,
    onResetPeak: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AcousticPalette.Black)
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isFrozen -> AcousticPalette.Amber
                            isRunning -> AcousticPalette.Green
                            else -> AcousticPalette.TextMuted
                        }
                    )
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = paneTitle,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.8.sp,
                    color = AcousticPalette.TextPrimary
                )
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "RST PK",
                modifier = Modifier
                    .border(1.dp, AcousticPalette.SubtleBorder, RoundedCornerShape(4.dp))
                    .clickable { onResetPeak() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = TextStyle(fontSize = 10.sp, letterSpacing = 0.8.sp, color = AcousticPalette.TextSecondary)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isFrozen) "RESUME" else "HOLD",
                modifier = Modifier
                    .border(
                        1.dp,
                        if (isFrozen) AcousticPalette.Amber else AcousticPalette.SubtleBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable { onToggleFreeze() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    color = if (isFrozen) AcousticPalette.Amber else AcousticPalette.TextPrimary
                )
            )
        }
    }
}

@Composable
private fun AcousticBottomNav(currentPage: Int, onSelectPage: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AcousticPalette.Black)
            .navigationBarsPadding()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ACOUSTIC_PANES.forEachIndexed { index, title ->
            val selected = index == currentPage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clickable { onSelectPage(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = 1.4.sp,
                        color = if (selected) AcousticPalette.TextPrimary else AcousticPalette.TextMuted
                    )
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(1.5.dp)
                        .background(if (selected) AcousticPalette.TextPrimary else AcousticPalette.Black)
                )
            }
        }
    }
}

@Composable
private fun SpectrumPane(state: AcousticUiState, onRequestPermission: () -> Unit, onSelectPreset: (FreqBandPreset) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcousticPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        if (!state.permissionGranted) {
            MicPermissionNotice(onRequestPermission)
            Spacer(Modifier.height(12.dp))
        }
        state.errorMessage?.let { err ->
            Text(text = err, style = TextStyle(fontSize = 12.sp, color = AcousticPalette.Red))
            Spacer(Modifier.height(8.dp))
        }

        // Loudness & Peak Frequency Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "LOUDNESS (UNCAL. RMS)",
                    style = TextStyle(fontSize = 10.sp, letterSpacing = 1.2.sp, color = AcousticPalette.TextMuted)
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "%.1f".format(state.dbfsCurrent),
                        style = TextStyle(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Light,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-1.2).sp,
                            color = AcousticPalette.TextPrimary
                        )
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "dBFS",
                        modifier = Modifier.padding(bottom = 8.dp),
                        style = TextStyle(fontSize = 13.sp, color = AcousticPalette.TextSecondary)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "PEAK · ${state.peakNoteLabel}",
                    style = TextStyle(fontSize = 10.sp, letterSpacing = 1.2.sp, color = AcousticPalette.Green)
                )
                Text(
                    text = formatHz(state.peakFreqHz),
                    style = TextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        color = AcousticPalette.TextPrimary
                    )
                )
                Text(
                    text = "HOLD %.1f dBFS".format(state.dbfsPeakHold),
                    style = TextStyle(fontSize = 10.sp, fontFeatureSettings = "tnum", color = AcousticPalette.Amber)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        // Horizontal dBFS bar meter with peak hold marker
        DbfsMeterBar(
            dbfs = state.dbfsCurrent,
            peakHold = state.dbfsPeakHold,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        )

        Spacer(Modifier.height(16.dp))
        // Band Focus / Cutout Preset Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FreqBandPreset.entries.forEach { preset ->
                val active = state.activePreset == preset
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            1.dp,
                            if (active) AcousticPalette.Green else AcousticPalette.SubtleBorder,
                            RoundedCornerShape(4.dp)
                        )
                        .background(if (active) AcousticPalette.Green.copy(alpha = 0.14f) else AcousticPalette.Black)
                        .clickable { onSelectPreset(preset) }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            letterSpacing = 0.8.sp,
                            color = if (active) AcousticPalette.Green else AcousticPalette.TextSecondary
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "FFT (${formatAxisHz(state.displayMinHz)} – ${formatAxisHz(state.displayMaxHz)})",
                style = TextStyle(fontSize = 10.sp, fontFeatureSettings = "tnum", letterSpacing = 1.0.sp, color = AcousticPalette.TextMuted)
            )
            Text(
                text = state.activeMicLabel.uppercase(),
                style = TextStyle(fontSize = 10.sp, letterSpacing = 0.8.sp, color = AcousticPalette.Cyan)
            )
        }
        Spacer(Modifier.height(6.dp))
        FftSpectrumCanvas(
            bins = state.spectrumBins,
            peakHold = state.peakHoldBins,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .border(1.dp, AcousticPalette.Hairline, RoundedCornerShape(6.dp))
                .background(AcousticPalette.Black)
        )

        // Dynamic log-frequency axis ticks matching current window
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val minF = state.displayMinHz.coerceAtLeast(10f)
            val maxF = state.displayMaxHz.coerceAtLeast(minF + 20f)
            for (i in 0..5) {
                val f = minF * (maxF / minF).toDouble().pow(i / 5.0).toFloat()
                Text(
                    text = formatAxisHz(f),
                    style = TextStyle(fontSize = 9.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextMuted)
                )
            }
        }

        Text(
            text = "WATERFALL SPECTROGRAM",
            style = TextStyle(fontSize = 10.sp, letterSpacing = 1.2.sp, color = AcousticPalette.TextMuted)
        )
        Spacer(Modifier.height(6.dp))
        WaterfallCanvas(
            rows = state.waterfallRows,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .border(1.dp, AcousticPalette.Hairline, RoundedCornerShape(6.dp))
                .background(AcousticPalette.Black)
        )

        Spacer(Modifier.height(12.dp))
        Text(
            text = "${state.sampleRateHz} Hz · ${state.fftSize}-pt Hann FFT · Local PCM only (never saved)",
            style = TextStyle(fontSize = 10.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextMuted)
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PeaksPane(state: AcousticUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcousticPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Text(
            text = "DOMINANT FREQUENCY",
            style = TextStyle(fontSize = 10.sp, letterSpacing = 1.4.sp, color = AcousticPalette.TextMuted)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = formatHz(state.peakFreqHz),
            style = TextStyle(
                fontSize = 54.sp,
                fontWeight = FontWeight.Light,
                fontFeatureSettings = "tnum",
                color = AcousticPalette.Green
            )
        )
        val centsSign = if (state.peakCentsOffset >= 0) "+" else ""
        Text(
            text = "PITCH ${state.peakNoteLabel} ($centsSign${state.peakCentsOffset} cents)   ·   ${"%.1f".format(state.peakDbFs)} dBFS",
            style = TextStyle(fontSize = 13.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextSecondary)
        )

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(thickness = 1.dp, color = AcousticPalette.Hairline)
        Text(
            text = "TOP DETECTED PEAKS",
            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.4.sp, color = AcousticPalette.TextMuted)
        )

        if (state.topPeaks.isEmpty()) {
            Text(
                text = "No tonal peaks above -85 dBFS detected.",
                style = TextStyle(fontSize = 12.sp, color = AcousticPalette.TextMuted)
            )
        } else {
            state.topPeaks.forEachIndexed { idx, p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "#${idx + 1}",
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextMuted)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = formatHz(p.freqHz),
                                style = TextStyle(fontSize = 18.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextPrimary)
                            )
                            Text(
                                text = "Note ${p.noteLabel}",
                                style = TextStyle(fontSize = 11.sp, color = AcousticPalette.TextMuted)
                            )
                        }
                    }
                    Text(
                        text = "%.1f dBFS".format(p.dbFs),
                        style = TextStyle(fontSize = 14.sp, fontFeatureSettings = "tnum", color = AcousticPalette.Green)
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = AcousticPalette.Hairline)
            }
        }
    }
}

@Composable
private fun MicSelectorPane(
    state: AcousticUiState,
    onSelectMic: (Int) -> Unit,
    onRefreshMics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AcousticPalette.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "INPUT MICROPHONES (${state.availableMics.size})",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp,
                    color = AcousticPalette.TextMuted
                )
            )
            Text(
                text = "REFRESH",
                modifier = Modifier
                    .border(1.dp, AcousticPalette.SubtleBorder, RoundedCornerShape(4.dp))
                    .clickable { onRefreshMics() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = TextStyle(fontSize = 10.sp, letterSpacing = 1.0.sp, color = AcousticPalette.TextSecondary)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap any physical or external microphone to route AudioRecord directly to it.",
            style = TextStyle(fontSize = 12.sp, color = AcousticPalette.TextMuted)
        )
        Spacer(Modifier.height(14.dp))

        state.availableMics.forEach { mic ->
            MicOptionRow(
                option = mic,
                selected = mic.id == state.selectedMicId,
                onClick = { onSelectMic(mic.id) }
            )
            HorizontalDivider(thickness = 1.dp, color = AcousticPalette.Hairline)
        }
    }
}

@Composable
private fun MicOptionRow(option: MicDeviceOption, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) AcousticPalette.Green else AcousticPalette.SubtleBorder)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = option.label,
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) AcousticPalette.TextPrimary else AcousticPalette.TextSecondary
                    )
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = option.detail,
                    style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum", color = AcousticPalette.TextMuted)
                )
            }
        }
        if (selected) {
            Text(
                text = "ACTIVE",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.0.sp,
                    color = AcousticPalette.Green
                )
            )
        }
    }
}

@Composable
private fun DbfsMeterBar(dbfs: Float, peakHold: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val currNorm = ((dbfs + 100f) / 100f).coerceIn(0f, 1f)
        val peakNorm = ((peakHold + 100f) / 100f).coerceIn(0f, 1f)

        drawRect(color = AcousticPalette.Hairline, size = Size(w, h))
        val barColor = when {
            dbfs >= -6f -> AcousticPalette.Red
            dbfs >= -18f -> AcousticPalette.Amber
            else -> AcousticPalette.Green
        }
        drawRect(color = barColor, size = Size(w * currNorm, h))
        drawLine(
            color = AcousticPalette.TextPrimary,
            start = Offset(w * peakNorm, 0f),
            end = Offset(w * peakNorm, h),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
private fun FftSpectrumCanvas(bins: FloatArray, peakHold: FloatArray, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val n = bins.size
        if (n < 2) return@Canvas

        // Horizontal dBFS gridlines (-20, -40, -60, -80)
        for (i in 1..4) {
            val y = h * (i / 5f)
            drawLine(AcousticPalette.Hairline, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }

        val stepX = w / (n - 1).coerceAtLeast(1)

        // Peak-hold trace
        val peakPath = Path()
        for (i in 0 until n) {
            val x = i * stepX
            val y = h - peakHold[i].coerceIn(0f, 1f) * h
            if (i == 0) peakPath.moveTo(x, y) else peakPath.lineTo(x, y)
        }
        drawPath(
            path = peakPath,
            color = AcousticPalette.Amber.copy(alpha = 0.5f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Live FFT trace
        val livePath = Path()
        for (i in 0 until n) {
            val x = i * stepX
            val y = h - bins[i].coerceIn(0f, 1f) * h
            if (i == 0) livePath.moveTo(x, y) else livePath.lineTo(x, y)
        }
        drawPath(
            path = livePath,
            color = AcousticPalette.Green,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun WaterfallCanvas(rows: List<FloatArray>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (rows.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val rowCount = rows.size
        val colCount = rows[0].size
        val cellW = w / colCount
        val cellH = h / 72f

        for (r in 0 until rowCount) {
            val row = rows[r]
            val y = r * cellH
            for (c in 0 until colCount) {
                val v = row[c].coerceIn(0f, 1f)
                if (v < 0.08f) continue
                drawRect(
                    color = heatColor(v),
                    topLeft = Offset(c * cellW, y),
                    size = Size(cellW + 0.5f, cellH + 0.5f)
                )
            }
        }
    }
}

private fun heatColor(v: Float): Color {
    return when {
        v < 0.35f -> {
            val t = v / 0.35f
            Color(0f, 0.25f * t, 0.55f * t, 1f)
        }
        v < 0.65f -> {
            val t = (v - 0.35f) / 0.30f
            Color(0f, 0.25f + 0.65f * t, 0.55f * (1f - t), 1f)
        }
        v < 0.85f -> {
            val t = (v - 0.65f) / 0.20f
            Color(0.95f * t, 0.90f, 0.10f * t, 1f)
        }
        else -> {
            val t = (v - 0.85f) / 0.15f
            Color(1f, 0.90f - 0.65f * t, 0.10f + 0.85f * t, 1f)
        }
    }
}

@Composable
private fun MicPermissionNotice(onRequestPermission: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AcousticPalette.Amber.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "MICROPHONE PERMISSION",
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.0.sp, color = AcousticPalette.Amber)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Required for local real-time FFT analysis. Audio is never saved.",
                style = TextStyle(fontSize = 12.sp, color = AcousticPalette.TextSecondary)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "GRANT",
            modifier = Modifier
                .border(1.dp, AcousticPalette.Amber, RoundedCornerShape(4.dp))
                .clickable { onRequestPermission() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.0.sp, color = AcousticPalette.Amber)
        )
    }
}

private fun formatHz(hz: Float): String = when {
    hz >= 1000f -> "%.2f kHz".format(hz / 1000f)
    hz > 0f -> "%.1f Hz".format(hz)
    else -> "—"
}

private fun formatAxisHz(hz: Float): String = when {
    hz >= 10000f -> "%.0fk".format(hz / 1000f)
    hz >= 1000f -> "%.1fk".format(hz / 1000f)
    else -> "%.0fHz".format(hz)
}
