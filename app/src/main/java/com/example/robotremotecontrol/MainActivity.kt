package com.example.robotremotecontrol

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.robotremotecontrol.control.JoystickView
import com.example.robotremotecontrol.net.UdpClient
import com.example.robotremotecontrol.proto.Commands
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource

class MainActivity : AppCompatActivity() {

    private lateinit var joystick: JoystickView
    private lateinit var playerView: PlayerView
    private lateinit var player: ExoPlayer

    // Raspberry defaults
    private val robotIp = "10.42.0.1"
    private val udpPort = 5005
    private val rtspUrl = "rtsp://10.42.0.1:8554/cam"

    // UDP sender + seq
    private val udp = UdpClient(robotIp, udpPort)
    private val io = Executors.newSingleThreadExecutor()
    private val seq = AtomicLong(1)

    // DRIVE loop (30 Hz)
    @Volatile private var targetV = 0.0
    @Volatile private var targetW = 0.0
    private lateinit var driveLoop: ScheduledExecutorService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        joystick = findViewById(R.id.joystick)

        initVideo(rtspUrl)
        startDriveLoop()

        joystick.listener = { x, y ->
            targetV = x.toDouble()
            targetW = y.toDouble()
        }
    }

    @OptIn(UnstableApi::class)
    private fun initVideo(streamUrl: String) {
        // RTSP source напрямую (без DefaultMediaSourceFactory.setRtspMediaSourceFactory)
        val rtspSource: MediaSource = RtspMediaSource.Factory()
            .setForceUseRtpTcp(true)   // важно: меньше артефактов/дропов
            .createMediaSource(MediaItem.fromUri(Uri.parse(streamUrl)))

        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        player.setMediaSource(rtspSource)
        player.prepare()
        player.play()
    }

    private fun startDriveLoop() {
        driveLoop = Executors.newSingleThreadScheduledExecutor()
        driveLoop.scheduleWithFixedDelay({
            val x = targetV
            val y = targetW
            val s = seq.getAndIncrement()
            val ts = System.currentTimeMillis()
            val json = Commands.drive(x, y, s, ts)
            io.execute { udp.sendUtf8(json) }
        }, 0, 33, TimeUnit.MILLISECONDS) // ~30 Hz
    }

    private fun sendStopOnce() {
        val s = seq.getAndIncrement()
        val ts = System.currentTimeMillis()
        val json = Commands.drive(0.0, 0.0, s, ts)
        io.execute { udp.sendUtf8(json) }
    }


    override fun onDestroy() {
        // На выходе — стоп (безопасно)
        sendStopOnce()

        try { driveLoop.shutdownNow() } catch (_: Throwable) {}
        try { io.shutdown() } catch (_: Throwable) {}
        try { player.release() } catch (_: Throwable) {}

        super.onDestroy()
    }
}
