package com.example.grass.todo

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import kotlin.random.Random

class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFilePath: String? = null

    fun startRecording(): String? {
        val fileName = "audio_${System.currentTimeMillis()}.3gp"
        val file = File(context.filesDir, fileName)
        currentFilePath = file.absolutePath

        recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
            setOutputFile(currentFilePath)
            setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            try {
                prepare()
                start()
            } catch (e: IOException) {
                Log.e("AudioRecorder", "prepare() failed")
                return null
            }
        }
        return currentFilePath
    }

    fun stopRecording() {
        try {
            recorder?.stop()
            recorder?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        recorder = null
    }
}

class AudioPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun play(filePathOrUri: String, onComplete: () -> Unit) {
        stop()
        player = MediaPlayer().apply {
            try {
                // Check if it's a content URI or file path
                if (filePathOrUri.startsWith("content://") || filePathOrUri.startsWith("file://")) {
                    val uri = android.net.Uri.parse(filePathOrUri)
                    setDataSource(context, uri)
                } else {
                    // It's a file path
                    setDataSource(filePathOrUri)
                }
                prepare()
                start()
                setOnCompletionListener { 
                    onComplete() 
                }
            } catch (e: IOException) {
                Log.e("AudioPlayer", "prepare() failed: ${e.message}")
                e.printStackTrace()
            } catch (e: Exception) {
                Log.e("AudioPlayer", "Error playing audio: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun pause() {
        try {
            player?.pause()
        } catch (e: Exception) {
            Log.e("AudioPlayer", "Error pausing player: ${e.message}")
        }
    }

    fun resume() {
        try {
            player?.start()
        } catch (e: Exception) {
            Log.e("AudioPlayer", "Error resuming player: ${e.message}")
        }
    }

    fun seekTo(position: Int) {
        try {
            player?.seekTo(position)
        } catch (e: Exception) {
            Log.e("AudioPlayer", "Error seeking: ${e.message}")
        }
    }

    fun getCurrentPosition(): Int {
        return try {
            player?.currentPosition ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun getDuration(): Int {
        return try {
            player?.duration ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun isPlaying(): Boolean {
        return try {
            player?.isPlaying ?: false
        } catch (e: Exception) {
            false
        }
    }

    fun stop() {
        try {
            player?.release()
        } catch (e: Exception) {
            Log.e("AudioPlayer", "Error stopping player: ${e.message}")
        }
        player = null
    }
}

@Composable
fun AudioWaveform(
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val phases =  List(10) { 
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 500 + (it * 100), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "phase$it"
        )
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val barWidth = 4.dp.toPx()
        val gap = 4.dp.toPx()
        val count = (width / (barWidth + gap)).toInt()
        
        val centerY = height / 2
        
        for (i in 0 until count) {
            val x = i * (barWidth + gap)
            // random-ish height based on animation
            val phaseValue = if (isRecording) phases[i % phases.size].value else 0.1f
            val barHeight = height * (0.2f + 0.8f * phaseValue * Random(i).nextFloat())
            
            drawLine(
                color = if (isRecording) Color(0xFF546E7A) else Color.LightGray,
                start = Offset(x, centerY - barHeight / 2),
                end = Offset(x, centerY + barHeight / 2),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
