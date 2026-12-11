package com.example.core.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

enum class SoundFixStep {
    IDLE,
    SPEAKER_CLEAN_SWEEP,
    STEREO_LEFT,
    STEREO_RIGHT,
    MIC_CHECK,
    ROUTING_RESET
}

data class SoundFixState(
    val activeStep: SoundFixStep = SoundFixStep.IDLE,
    val currentHz: Float = 165f,
    val progress: Float = 0f,
    val micLevelNormalized: Float = 0f,
    val micDbText: String = "-- dB",
    val activeOutputs: List<String> = emptyList(),
    val statusMessage: String = "Ready to run speaker clean sweep, stereo balance, mic check, or audio routing reset.",
    val hasMicPermission: Boolean = false
)

@Singleton
class SoundFixAudioEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(SoundFixState())
    val state: StateFlow<SoundFixState> = _state.asStateFlow()

    fun refreshDeviceDiagnostics() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.map { describeOutputDevice(it) }
            ?.distinct()
            ?: emptyList()
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        _state.update {
            it.copy(
                activeOutputs = outputs.ifEmpty { listOf("Built-in Speaker") },
                hasMicPermission = micGranted
            )
        }
    }

    fun startSpeakerCleanSweep() {
        stopAll()
        refreshDeviceDiagnostics()
        activeJob = scope.launch {
            val sampleRate = 44100
            val durationSeconds = 4.0
            val totalSamples = (sampleRate * durationSeconds).toInt()
            val chunkSamples = 2048
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                _state.update {
                    it.copy(
                        activeStep = SoundFixStep.IDLE,
                        statusMessage = "Unable to initialize AudioTrack on this device."
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    activeStep = SoundFixStep.SPEAKER_CLEAN_SWEEP,
                    currentHz = 165f,
                    progress = 0f,
                    statusMessage = "Playing 165 Hz - 440 Hz acoustic speaker clean sweep..."
                )
            }

            runCatching {
                track.play()
                val buffer = ShortArray(chunkSamples)
                var phase = 0.0
                var written = 0
                while (isActive && written < totalSamples) {
                    val count = minOf(chunkSamples, totalSamples - written)
                    var latestHz = 165.0
                    for (i in 0 until count) {
                        val frac = (written + i).toDouble() / totalSamples.toDouble()
                        latestHz = 165.0 + (440.0 - 165.0) * frac
                        phase += 2.0 * PI * latestHz / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                        val envelope = when {
                            frac < 0.04 -> frac / 0.04
                            frac > 0.94 -> (1.0 - frac) / 0.06
                            else -> 1.0
                        }.coerceIn(0.0, 1.0)
                        buffer[i] = (sin(phase) * envelope * 26000.0).toInt().toShort()
                    }
                    track.write(buffer, 0, count)
                    written += count
                    _state.update {
                        it.copy(
                            currentHz = latestHz.toFloat(),
                            progress = (written.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
                        )
                    }
                }
            }

            runCatching {
                track.stop()
                track.release()
            }

            _state.update {
                it.copy(
                    activeStep = SoundFixStep.IDLE,
                    progress = 1f,
                    statusMessage = "Speaker 165-440 Hz clean sweep completed."
                )
            }
        }
    }

    fun playStereoChannelTest(left: Boolean, right: Boolean) {
        stopAll()
        refreshDeviceDiagnostics()
        val step = when {
            left && !right -> SoundFixStep.STEREO_LEFT
            right && !left -> SoundFixStep.STEREO_RIGHT
            else -> SoundFixStep.SPEAKER_CLEAN_SWEEP
        }
        val label = when {
            left && !right -> "Left Channel (440 Hz)"
            right && !left -> "Right Channel (523 Hz)"
            else -> "Dual Stereo Channels"
        }
        val freq = if (right && !left) 523.25 else 440.0

        activeJob = scope.launch {
            val sampleRate = 44100
            val frames = (sampleRate * 1.5).toInt()
            val pcm = ShortArray(frames * 2)
            for (i in 0 until frames) {
                val env = when {
                    i < 1200 -> i / 1200.0
                    i > frames - 2000 -> (frames - i) / 2000.0
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                val sample = (sin(2.0 * PI * freq * i / sampleRate) * env * 22000.0).toInt().toShort()
                pcm[i * 2] = if (left) sample else 0
                pcm[i * 2 + 1] = if (right) sample else 0
            }

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()

            if (track == null) {
                _state.update {
                    it.copy(
                        activeStep = SoundFixStep.IDLE,
                        statusMessage = "Stereo AudioTrack unavailable."
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    activeStep = step,
                    currentHz = freq.toFloat(),
                    progress = 0.5f,
                    statusMessage = "Testing $label..."
                )
            }

            runCatching {
                track.write(pcm, 0, pcm.size)
                track.play()
                kotlinx.coroutines.delay(1550L)
                track.stop()
                track.release()
            }

            _state.update {
                it.copy(
                    activeStep = SoundFixStep.IDLE,
                    progress = 1f,
                    statusMessage = "$label test finished."
                )
            }
        }
    }

    fun runMicrophoneLoopbackCheck() {
        stopAll()
        refreshDeviceDiagnostics()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _state.update {
                it.copy(
                    activeStep = SoundFixStep.IDLE,
                    hasMicPermission = false,
                    statusMessage = "Microphone permission is required for live mic diagnostics."
                )
            }
            return
        }

        activeJob = scope.launch {
            val sampleRate = 16000
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _state.update {
                    it.copy(
                        activeStep = SoundFixStep.IDLE,
                        statusMessage = "Microphone hardware could not be opened."
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    activeStep = SoundFixStep.MIC_CHECK,
                    progress = 0f,
                    statusMessage = "Listening to microphone input for 2.5 seconds..."
                )
            }

            val buffer = ShortArray(1024)
            var peakNormalized = 0f
            runCatching {
                recorder.startRecording()
                val startTime = System.currentTimeMillis()
                while (isActive && System.currentTimeMillis() - startTime < 2500L) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSquares += s * s
                        }
                        val rms = sqrt(sumSquares / read)
                        val normalized = (rms / 12000.0).toFloat().coerceIn(0f, 1f)
                        if (normalized > peakNormalized) peakNormalized = normalized
                        val db = if (rms > 1.0) (20.0 * log10(rms / 32767.0)).toInt() else -60
                        val elapsedFraction = ((System.currentTimeMillis() - startTime) / 2500f).coerceIn(0f, 1f)
                        _state.update {
                            it.copy(
                                micLevelNormalized = normalized,
                                micDbText = "$db dBFS",
                                progress = elapsedFraction
                            )
                        }
                    }
                }
                recorder.stop()
            }
            runCatching { recorder.release() }

            val quality = if (peakNormalized > 0.03f) {
                "Mic signal healthy (peak ${(peakNormalized * 100).toInt()}%)."
            } else {
                "Mic active — low ambient input detected."
            }
            _state.update {
                it.copy(
                    activeStep = SoundFixStep.IDLE,
                    progress = 1f,
                    statusMessage = quality
                )
            }
        }
    }

    fun resetAudioRoutingAndFocus() {
        stopAll()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager == null) {
            _state.update {
                it.copy(
                    activeStep = SoundFixStep.IDLE,
                    statusMessage = "AudioManager unavailable."
                )
            }
            return
        }

        runCatching {
            audioManager.mode = AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            @Suppress("DEPRECATION")
            audioManager.stopBluetoothSco()
            @Suppress("DEPRECATION")
            audioManager.isBluetoothScoOn = false

            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            audioManager.requestAudioFocus(focusRequest)
            audioManager.abandonAudioFocusRequest(focusRequest)
        }
        refreshDeviceDiagnostics()
        _state.update {
            it.copy(
                activeStep = SoundFixStep.ROUTING_RESET,
                progress = 1f,
                statusMessage = "Audio focus flushed, mode reset to NORMAL, and Bluetooth SCO cleared."
            )
        }
    }

    fun stopAll() {
        activeJob?.cancel()
        activeJob = null
        _state.update {
            if (it.activeStep != SoundFixStep.IDLE) {
                it.copy(activeStep = SoundFixStep.IDLE, progress = 0f)
            } else {
                it
            }
        }
    }

    private fun describeOutputDevice(device: AudioDeviceInfo): String {
        val typeName = when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Audio"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
            else -> "Audio Output"
        }
        val product = device.productName?.toString()?.trim().orEmpty()
        return if (product.isNotBlank() && !typeName.equals(product, ignoreCase = true)) {
            "$typeName ($product)"
        } else {
            typeName
        }
    }
}
