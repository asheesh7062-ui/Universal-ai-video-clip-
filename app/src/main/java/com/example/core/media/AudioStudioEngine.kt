package com.example.core.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.io.File
import java.util.Locale

private const val TAG = "AudioStudioEngine"

class AudioStudioEngine(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L

    fun initTts(onReady: (Boolean) -> Unit = {}) {
        if (tts != null) {
            onReady(ttsReady)
            return
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            onReady(ttsReady)
        }
    }

    fun speakText(
        text: String,
        languageCode: String,
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
        onError: (String) -> Unit = {}
    ) {
        val engine = tts
        if (engine == null || !ttsReady) {
            onError("Text-to-Speech engine is initializing. Please try again in a moment.")
            initTts()
            return
        }
        val locale = if (languageCode == "hi") Locale("hi", "IN") else Locale.US
        engine.language = locale
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_${System.currentTimeMillis()}")
    }

    fun synthesizeToWavFile(
        text: String,
        languageCode: String,
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
        onComplete: (Result<File>) -> Unit
    ) {
        val engine = tts
        if (engine == null || !ttsReady) {
            onComplete(Result.failure(Exception("TTS engine not ready yet.")))
            return
        }
        val dir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = File(dir, "tts_${System.currentTimeMillis()}.wav")
        val locale = if (languageCode == "hi") Locale("hi", "IN") else Locale.US
        engine.language = locale
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        val utteranceId = "synth_${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(uid: String?) = Unit
            override fun onDone(uid: String?) {
                if (uid == utteranceId) onComplete(Result.success(outFile))
            }
            @Deprecated("Deprecated in Android API")
            override fun onError(uid: String?) {
                if (uid == utteranceId) onComplete(Result.failure(Exception("TTS file synthesis failed.")))
            }
            override fun onError(uid: String?, errorCode: Int) {
                if (uid == utteranceId) onComplete(Result.failure(Exception("TTS synthesis error code $errorCode.")))
            }
        })
        val res = engine.synthesizeToFile(text, Bundle(), outFile, utteranceId)
        if (res != TextToSpeech.SUCCESS) {
            onComplete(Result.failure(Exception("Could not start TTS synthesis.")))
        }
    }

    fun startRecording(): Result<File> {
        return try {
            stopRecording()
            val dir = File(context.filesDir, "audio").apply { mkdirs() }
            val file = File(dir, "voiceover_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            recordingFile = file
            recordingStartMs = System.currentTimeMillis()
            Result.success(file)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voiceover recording", e)
            Result.failure(e)
        }
    }

    fun stopRecording(): Pair<File, Long>? {
        val recorder = mediaRecorder ?: return null
        val file = recordingFile
        val elapsed = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(500L)
        return try {
            recorder.stop()
            recorder.release()
            mediaRecorder = null
            recordingFile = null
            if (file != null && file.exists()) file to elapsed else null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping recorder", e)
            recorder.release()
            mediaRecorder = null
            recordingFile = null
            null
        }
    }

    fun currentAmplitudeNormalized(): Float {
        return try {
            val amp = mediaRecorder?.maxAmplitude ?: 0
            (amp / 32767f).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun playAudioFile(path: String, onCompletion: () -> Unit = {}) {
        stopPlayback()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    onCompletion()
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Audio playback failed", e)
            onCompletion()
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }

    fun release() {
        stopRecording()
        stopPlayback()
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
