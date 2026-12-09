package com.example.data.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.example.data.model.VoiceFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong

/**
 * Real-time low-latency Voice Chat Engine backed by Android AudioRecord/AudioTrack,
 * AcousticEchoCanceler, NoiseSuppressor, Voice Activity Detection, and ADPCM burst streaming.
 */
class VoiceChatManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onSendVoiceFrame: suspend (audioB64: String, seq: Long) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _isMicActive = MutableStateFlow(false)
    val isMicActive: StateFlow<Boolean> = _isMicActive.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _activeSpeakerName = MutableStateFlow<String?>(null)
    val activeSpeakerName: StateFlow<String?> = _activeSpeakerName.asStateFlow()

    private val locallyMutedUids = Collections.synchronizedSet(mutableSetOf<String>())
    private val playedFrameIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val seqCounter = AtomicLong(0L)

    private var recordJob: Job? = null
    private var playbackJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    private val playbackQueue = Channel<VoiceFrame>(capacity = 32)
    private var lastReportedSpeaking = false

    @Suppress("DEPRECATION")
    fun setSpeakerphone(enabled: Boolean) {
        _isSpeakerOn.value = enabled
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w(TAG, "AudioManager routing warning: ${e.message}")
        }
    }

    fun toggleLocalMute(uid: String): Boolean {
        val nowMuted = if (locallyMutedUids.contains(uid)) {
            locallyMutedUids.remove(uid)
            false
        } else {
            locallyMutedUids.add(uid)
            true
        }
        return nowMuted
    }

    fun isLocallyMuted(uid: String): Boolean = locallyMutedUids.contains(uid)

    fun startPlaybackLoop() {
        if (playbackJob?.isActive == true) return
        setSpeakerphone(_isSpeakerOn.value)
        playbackJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(SAMPLE_RATE)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            try {
                track.play()
                for (frame in playbackQueue) {
                    if (!isActive) break
                    val samples = AdpcmCodec.decodeFromBase64(frame.audioB64)
                    if (samples.isNotEmpty()) {
                        _activeSpeakerName.value = frame.senderName
                        track.write(samples, 0, samples.size)
                    }
                    @Suppress("OPT_IN_USAGE")
                    if (playbackQueue.isEmpty) {
                        _activeSpeakerName.value = null
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack playback stopped: ${e.message}")
            } finally {
                _activeSpeakerName.value = null
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {}
                audioTrack = null
            }
        }
    }

    fun enqueueIncomingFrames(
        frames: List<VoiceFrame>,
        myUid: String,
        allowedChannels: Set<String>
    ) {
        val nowMs = System.currentTimeMillis()
        for (frame in frames) {
            if (frame.id.isBlank()) continue
            if (!playedFrameIds.add(frame.id)) continue
            if (playedFrameIds.size > 400) {
                playedFrameIds.clear()
                playedFrameIds.add(frame.id)
            }
            if (frame.senderId == myUid) continue
            if (locallyMutedUids.contains(frame.senderId)) continue
            if (frame.channel !in allowedChannels) continue

            val frameTimeMs = frame.createdAt?.toDate()?.time ?: nowMs
            if (nowMs - frameTimeMs > MAX_FRAME_AGE_MS) continue

            playbackQueue.trySend(frame)
        }
    }

    @SuppressLint("MissingPermission")
    fun startCapture(pushToTalk: Boolean = false) {
        if (_isMicActive.value) return
        startPlaybackLoop()
        _isMicActive.value = true

        recordJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(CHUNK_SAMPLES * 2)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord failed to initialize")
                _isMicActive.value = false
                recorder.release()
                return@launch
            }

            audioRecord = recorder
            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                        enabled = true
                    }
                }
                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                        enabled = true
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioFX unavailable: ${e.message}")
            }

            val chunkBuffer = ShortArray(CHUNK_SAMPLES)
            try {
                recorder.startRecording()
                while (isActive && _isMicActive.value) {
                    var readTotal = 0
                    while (readTotal < CHUNK_SAMPLES && isActive && _isMicActive.value) {
                        val read = recorder.read(chunkBuffer, readTotal, CHUNK_SAMPLES - readTotal)
                        if (read > 0) {
                            readTotal += read
                        } else {
                            break
                        }
                    }
                    if (readTotal <= 0) continue

                    val level = AdpcmCodec.computeRmsLevel(chunkBuffer, readTotal)
                    _micLevel.value = level

                    val isVoiceDetected = pushToTalk || level >= VAD_THRESHOLD
                    if (isVoiceDetected != lastReportedSpeaking) {
                        lastReportedSpeaking = isVoiceDetected
                        onSpeakingStateChanged(isVoiceDetected)
                    }

                    if (isVoiceDetected) {
                        val encoded = AdpcmCodec.encodeToBase64(chunkBuffer, readTotal)
                        if (encoded.isNotEmpty()) {
                            onSendVoiceFrame(encoded, seqCounter.incrementAndGet())
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio capture ended: ${e.message}")
            } finally {
                _micLevel.value = 0f
                if (lastReportedSpeaking) {
                    lastReportedSpeaking = false
                    onSpeakingStateChanged(false)
                }
                try { echoCanceler?.release() } catch (_: Exception) {}
                try { noiseSuppressor?.release() } catch (_: Exception) {}
                echoCanceler = null
                noiseSuppressor = null
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Exception) {}
                audioRecord = null
            }
        }
    }

    fun stopCapture() {
        _isMicActive.value = false
        recordJob?.cancel()
        recordJob = null
        _micLevel.value = 0f
        if (lastReportedSpeaking) {
            lastReportedSpeaking = false
            onSpeakingStateChanged(false)
        }
    }

    fun release() {
        stopCapture()
        playbackJob?.cancel()
        playbackJob = null
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {}
    }

    companion object {
        private const val TAG = "VoiceChatManager"
        const val SAMPLE_RATE = 8000
        private const val CHUNK_SAMPLES = 4800 // 600ms low-latency burst (~2.4 KB ADPCM)
        private const val VAD_THRESHOLD = 0.025f
        private const val MAX_FRAME_AGE_MS = 10_000L
    }
}
