package com.pureacoustic.app.data

data class MicDeviceOption(
    val id: Int, // AudioDeviceInfo.id, or -1 for System Default
    val label: String,
    val detail: String,
    val typeLabel: String
)

data class TopPeak(
    val freqHz: Float,
    val dbFs: Float,
    val noteLabel: String
)

enum class FreqBandPreset(
    val label: String,
    val minHz: Float,
    val maxHz: Float? // null = Nyquist MAX (sampleRate / 2)
) {
    FULL_20K("20k", 20f, 20000f),
    MAX("MAX", 20f, null),
    SUB_BASS("SUB", 20f, 250f),
    MID("MID", 250f, 4000f),
    HIGH("HIGH", 4000f, 20000f),
    ULTRASONIC("ULTRA", 15000f, null)
}

data class AcousticUiState(
    val permissionGranted: Boolean = false,
    val isRunning: Boolean = false,
    val isFrozen: Boolean = false,
    val sampleRateHz: Int = 48000,
    val nyquistHz: Float = 24000f,
    val fftSize: Int = 4096,
    val displayMinHz: Float = 20f,
    val displayMaxHz: Float = 24000f,
    val activePreset: FreqBandPreset = FreqBandPreset.MAX,
    val dbfsCurrent: Float = -100f,
    val dbfsPeakHold: Float = -100f,
    val peakFreqHz: Float = 0f,
    val peakDbFs: Float = -100f,
    val peakNoteLabel: String = "—",
    val peakCentsOffset: Int = 0,
    val topPeaks: List<TopPeak> = emptyList(),
    // 128 log-spaced display bins covering [displayMinHz .. displayMaxHz], normalized 0..1
    val spectrumBins: FloatArray = FloatArray(128),
    val peakHoldBins: FloatArray = FloatArray(128),
    // Waterfall ring buffer stored newest-first (row 0 = latest frame)
    val waterfallRows: List<FloatArray> = emptyList(),
    val availableMics: List<MicDeviceOption> = emptyList(),
    val selectedMicId: Int = -1,
    val activeMicLabel: String = "SYSTEM DEFAULT",
    val errorMessage: String? = null
)
