package com.pureacoustic.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class AcousticEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(AcousticUiState())
    val state: StateFlow<AcousticUiState> = _state.asStateFlow()

    @Volatile private var sampleRate = 48000
    private val fftSize = 4096 // ~11.72 Hz bin spacing at 48 kHz
    private val displayBins = 128
    private val maxWaterfallRows = 72
    private val minDb = -100f
    private val maxDb = 0f

    @Volatile private var displayMinHz = 20f
    @Volatile private var displayMaxHz = 24000f
    @Volatile private var activePreset = FreqBandPreset.MAX
    @Volatile private var needsWindowRebuild = true

    // Precomputed Hann window
    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private var binFreqEdges = FloatArray(displayBins + 1)

    private var recordThread: Thread? = null
    @Volatile private var shouldRun = false
    @Volatile private var isFrozen = false
    @Volatile private var selectedMicId = -1

    private var dbfsPeakHold = minDb
    private val peakHoldBins = FloatArray(displayBins)
    private val waterfallBuffer = ArrayDeque<FloatArray>(maxWaterfallRows)

    private val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    init {
        rebuildBinEdges(displayMinHz, displayMaxHz)
    }

    private fun rebuildBinEdges(minF: Float, maxF: Float) {
        val safeMin = minF.coerceAtLeast(10f)
        val safeMax = maxF.coerceAtLeast(safeMin + 20f)
        val edges = FloatArray(displayBins + 1) { i ->
            safeMin * (safeMax / safeMin).toDouble().pow(i.toDouble() / displayBins).toFloat()
        }
        binFreqEdges = edges
        peakHoldBins.fill(0f)
        waterfallBuffer.clear()
        needsWindowRebuild = false
    }

    fun applyBandPreset(preset: FreqBandPreset) {
        val nyquist = sampleRate / 2f
        val newMin = preset.minHz.coerceIn(10f, nyquist - 50f)
        val newMax = (preset.maxHz ?: nyquist).coerceIn(newMin + 50f, nyquist)
        activePreset = preset
        displayMinHz = newMin
        displayMaxHz = newMax
        needsWindowRebuild = true
        _state.update {
            it.copy(
                activePreset = preset,
                displayMinHz = newMin,
                displayMaxHz = newMax,
                nyquistHz = nyquist,
                peakHoldBins = FloatArray(displayBins),
                waterfallRows = emptyList()
            )
        }
    }

    fun setCustomBand(minHz: Float, maxHz: Float) {
        val nyquist = sampleRate / 2f
        val safeMin = minHz.coerceIn(10f, nyquist - 100f)
        val safeMax = maxHz.coerceIn(safeMin + 100f, nyquist)
        displayMinHz = safeMin
        displayMaxHz = safeMax
        needsWindowRebuild = true
        _state.update {
            it.copy(
                displayMinHz = safeMin,
                displayMaxHz = safeMax,
                nyquistHz = nyquist,
                peakHoldBins = FloatArray(displayBins),
                waterfallRows = emptyList()
            )
        }
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun refreshAvailableMics() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val options = mutableListOf(
            MicDeviceOption(
                id = -1,
                label = "System Default",
                detail = "OS preferred unprocessed mic",
                typeLabel = "AUTO"
            )
        )
        devices.forEach { d ->
            if (!d.isSource) return@forEach
            val typeStr = deviceTypeLabel(d.type)
            val addr = d.address?.takeIf { it.isNotBlank() }
            val locStr = when (addr) {
                "bottom" -> "Bottom"
                "top" -> "Top"
                "back" -> "Back"
                "front" -> "Front"
                else -> addr?.replaceFirstChar { it.uppercase() }
            }
            val desc = buildString {
                if (locStr != null) append("$locStr · ")
                append("ID ${d.id}")
                if (d.sampleRates.isNotEmpty()) {
                    append(" · ${d.sampleRates.maxOrNull() ?: 48000} Hz")
                }
            }
            options.add(
                MicDeviceOption(
                    id = d.id,
                    label = if (locStr != null) "$typeStr ($locStr)" else "$typeStr #${d.id}",
                    detail = desc,
                    typeLabel = typeStr
                )
            )
        }
        val activeLabel = options.firstOrNull { it.id == selectedMicId }?.label ?: "System Default"
        _state.update {
            it.copy(
                availableMics = options,
                selectedMicId = selectedMicId,
                activeMicLabel = activeLabel
            )
        }
    }

    fun selectMicrophone(deviceId: Int) {
        if (selectedMicId == deviceId) return
        selectedMicId = deviceId
        refreshAvailableMics()
        if (shouldRun) {
            stop()
            start()
        }
    }

    fun toggleFreeze() {
        isFrozen = !isFrozen
        _state.update { it.copy(isFrozen = isFrozen) }
    }

    fun resetPeakHold() {
        dbfsPeakHold = minDb
        peakHoldBins.fill(0f)
        _state.update {
            it.copy(
                dbfsPeakHold = minDb,
                peakHoldBins = FloatArray(displayBins)
            )
        }
    }

    fun start() {
        refreshAvailableMics()
        if (!hasPermission()) {
            _state.update { it.copy(permissionGranted = false, isRunning = false) }
            return
        }
        if (shouldRun) return
        shouldRun = true
        _state.update { it.copy(permissionGranted = true, isRunning = true, errorMessage = null) }

        recordThread = Thread({ runAudioLoop() }, "PureAcousticAudio").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        shouldRun = false
        recordThread?.join(600L)
        recordThread = null
        _state.update { it.copy(isRunning = false) }
    }

    @SuppressLint("MissingPermission")
    private fun negotiateRecorder(): Pair<AudioRecord, Int>? {
        val targetDevice = if (selectedMicId != -1) {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
                .firstOrNull { it.id == selectedMicId }
        } else null

        val candidateRates = buildList {
            if (targetDevice != null && targetDevice.sampleRates.contains(96000)) {
                add(96000)
            }
            add(48000)
            add(44100)
        }
        val sources = listOf(MediaRecorder.AudioSource.UNPROCESSED, MediaRecorder.AudioSource.MIC)

        for (rate in candidateRates) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val bufSize = minBuf.coerceAtLeast(fftSize * 2) * 2
            for (src in sources) {
                val rec = createRecorder(src, rate, bufSize)
                if (rec != null) {
                    if (targetDevice != null) rec.setPreferredDevice(targetDevice)
                    return rec to rate
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun runAudioLoop() {
        val negotiated = negotiateRecorder()
        if (negotiated == null) {
            _state.update {
                it.copy(
                    isRunning = false,
                    errorMessage = "Could not initialize AudioRecord on selected microphone."
                )
            }
            shouldRun = false
            return
        }

        val (recorder, actualRate) = negotiated
        sampleRate = actualRate
        val nyquist = actualRate / 2f
        val newMax = (activePreset.maxHz ?: nyquist).coerceIn(displayMinHz + 50f, nyquist)
        displayMaxHz = newMax
        rebuildBinEdges(displayMinHz, displayMaxHz)

        _state.update {
            it.copy(
                sampleRateHz = actualRate,
                nyquistHz = nyquist,
                displayMaxHz = newMax
            )
        }

        try {
            recorder.startRecording()
        } catch (e: Exception) {
            recorder.release()
            _state.update { it.copy(isRunning = false, errorMessage = e.message ?: "Recording failed") }
            shouldRun = false
            return
        }

        val pcmBuffer = ShortArray(fftSize)
        val real = DoubleArray(fftSize)
        val imag = DoubleArray(fftSize)
        val magDb = FloatArray(fftSize / 2)

        try {
            while (shouldRun) {
                var readTotal = 0
                while (readTotal < fftSize && shouldRun) {
                    val r = recorder.read(pcmBuffer, readTotal, fftSize - readTotal)
                    if (r > 0) readTotal += r else if (r < 0) break
                }
                if (!shouldRun || readTotal < fftSize) continue
                if (isFrozen) continue

                if (needsWindowRebuild) {
                    rebuildBinEdges(displayMinHz, displayMaxHz)
                }
                val fMin = displayMinHz
                val fMax = displayMaxHz
                val edges = binFreqEdges

                // Compute RMS dBFS & apply Hann window for FFT
                var sumSq = 0.0
                for (i in 0 until fftSize) {
                    val s = pcmBuffer[i] / 32768.0
                    sumSq += s * s
                    real[i] = s * hannWindow[i]
                    imag[i] = 0.0
                }
                val rms = sqrt(sumSq / fftSize)
                val dbfs = (20.0 * log10(rms.coerceAtLeast(1e-5))).toFloat().coerceIn(minDb, maxDb)
                if (dbfs > dbfsPeakHold) dbfsPeakHold = dbfs

                // In-place Radix-2 Cooley-Tukey FFT
                fftInPlace(real, imag)

                val half = fftSize / 2
                val binWidth = actualRate.toFloat() / fftSize.toFloat()
                val windowCompensation = 2.0 / (fftSize * 0.5)

                var peakIdx = 2
                var peakMag = -120f
                for (k in 1 until half) {
                    val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]) * windowCompensation
                    val db = (20.0 * log10(mag.coerceAtLeast(1e-5))).toFloat().coerceIn(minDb, maxDb)
                    magDb[k] = db
                    val freq = k * binWidth
                    if (freq in fMin..fMax && db > peakMag) {
                        peakMag = db
                        peakIdx = k
                    }
                }

                // Parabolic interpolation around peak bin for sub-Hz precision
                val refinedIdx = if (peakIdx in 2 until (half - 1)) {
                    val alpha = magDb[peakIdx - 1]
                    val beta = magDb[peakIdx]
                    val gamma = magDb[peakIdx + 1]
                    val denom = (alpha - 2f * beta + gamma)
                    if (denom != 0f) peakIdx + 0.5f * (alpha - gamma) / denom else peakIdx.toFloat()
                } else {
                    peakIdx.toFloat()
                }
                val peakFreq = (refinedIdx * binWidth).coerceIn(fMin, fMax)
                val (noteLabel, cents) = freqToNote(peakFreq)

                val topPeaks = findTopPeaks(magDb, binWidth, half, fMin, fMax, 3)

                // Downsample linear FFT bins into 128 log-spaced display bins across [fMin .. fMax]
                val logBins = FloatArray(displayBins)
                for (b in 0 until displayBins) {
                    val fLow = edges[b]
                    val fHigh = edges[b + 1]
                    val kLow = floor(fLow / binWidth).toInt().coerceIn(1, half - 1)
                    val kHigh = floor(fHigh / binWidth).toInt().coerceIn(kLow, half - 1)
                    var maxBinDb = minDb
                    for (k in kLow..kHigh) {
                        if (magDb[k] > maxBinDb) maxBinDb = magDb[k]
                    }
                    val norm = ((maxBinDb - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
                    logBins[b] = norm
                    if (norm > peakHoldBins[b]) {
                        peakHoldBins[b] = norm
                    } else {
                        peakHoldBins[b] = (peakHoldBins[b] - 0.004f).coerceAtLeast(norm)
                    }
                }

                if (waterfallBuffer.size >= maxWaterfallRows) {
                    waterfallBuffer.removeLast()
                }
                waterfallBuffer.addFirst(logBins.copyOf())

                val routedName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    recorder.routedDevice?.let { d ->
                        val t = deviceTypeLabel(d.type)
                        val addr = d.address?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }
                        if (addr != null) "$t ($addr)" else "$t #${d.id}"
                    }
                } else null

                _state.update { current ->
                    current.copy(
                        sampleRateHz = actualRate,
                        nyquistHz = nyquist,
                        fftSize = fftSize,
                        dbfsCurrent = dbfs,
                        dbfsPeakHold = dbfsPeakHold,
                        peakFreqHz = peakFreq,
                        peakDbFs = peakMag,
                        peakNoteLabel = noteLabel,
                        peakCentsOffset = cents,
                        topPeaks = topPeaks,
                        spectrumBins = logBins,
                        peakHoldBins = peakHoldBins.copyOf(),
                        waterfallRows = waterfallBuffer.toList(),
                        activeMicLabel = routedName ?: current.activeMicLabel
                    )
                }
            }
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {}
            recorder.release()
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(source: Int, rate: Int, bufferSize: Int): AudioRecord? {
        return try {
            val rec = AudioRecord(
                source,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (rec.state == AudioRecord.STATE_INITIALIZED) rec else {
                rec.release()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fftInPlace(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            val halfLen = len shr 1
            var i = 0
            while (i < n) {
                var wr = 1.0
                var wi = 0.0
                for (k in 0 until halfLen) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + halfLen] * wr - imag[i + k + halfLen] * wi
                    val vI = real[i + k + halfLen] * wi + imag[i + k + halfLen] * wr
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + halfLen] = uR - vR
                    imag[i + k + halfLen] = uI - vI
                    val nextWr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nextWr
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun findTopPeaks(
        magDb: FloatArray,
        binWidth: Float,
        half: Int,
        fMin: Float,
        fMax: Float,
        count: Int
    ): List<TopPeak> {
        val candidates = mutableListOf<Pair<Int, Float>>()
        for (k in 2 until (half - 1)) {
            val f = k * binWidth
            if (f !in fMin..fMax) continue
            val v = magDb[k]
            if (v > -85f && v >= magDb[k - 1] && v >= magDb[k + 1]) {
                candidates.add(k to v)
            }
        }
        candidates.sortByDescending { it.second }
        val chosen = mutableListOf<TopPeak>()
        for ((k, db) in candidates) {
            if (chosen.size >= count) break
            val f = k * binWidth
            val tooClose = chosen.any { kotlin.math.abs(it.freqHz - f) < (binWidth * 5f).coerceAtLeast(35f) }
            if (!tooClose) {
                chosen.add(TopPeak(f, db, freqToNote(f).first))
            }
        }
        return chosen
    }

    private fun freqToNote(freqHz: Float): Pair<String, Int> {
        if (freqHz <= 16f) return "—" to 0
        val midiFloat = 69.0 + 12.0 * log2(freqHz.toDouble() / 440.0)
        val midi = midiFloat.roundToInt()
        val cents = ((midiFloat - midi) * 100.0).roundToInt()
        val noteIdx = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        return "${noteNames[noteIdx]}$octave" to cents
    }

    private fun deviceTypeLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Mic"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Mic"
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line In"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Headset"
        else -> "Input Device"
    }
}
