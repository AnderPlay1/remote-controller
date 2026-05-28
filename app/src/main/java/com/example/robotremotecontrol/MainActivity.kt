package com.example.robotremotecontrol

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.robotremotecontrol.control.JoystickView
import com.example.robotremotecontrol.net.UdpClient
import com.example.robotremotecontrol.proto.Commands
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class MainActivity : AppCompatActivity() {
    private lateinit var joystick: JoystickView
    private lateinit var vlcVideoLayout: VLCVideoLayout

    private lateinit var libVLC: LibVLC
    private lateinit var mediaPlayer: MediaPlayer

    // Raspberry defaults
    private val robotIp = "10.42.0.1"
    private val udpPort = 5005
    private val rtspUrl = "rtsp://10.42.0.1:8554/cam"

    // UDP sender + seq
    private val udp = UdpClient(robotIp, udpPort)
    private val io = Executors.newSingleThreadExecutor()
    private val seq = AtomicLong(1)

    // DRIVE loop, about 30 Hz
    @Volatile private var targetV = 0.0
    @Volatile private var targetW = 0.0

    private lateinit var driveLoop: ScheduledExecutorService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        vlcVideoLayout = findViewById(R.id.vlcVideoLayout)
        joystick = findViewById(R.id.joystick)

        initVideo(rtspUrl)
        startDriveLoop()

        // JoystickView gives x = left/right, y = forward/back.
        // Gateway expects v = forward/back, w = turn.
        joystick.listener = { x, y ->
            targetV = y.toDouble()
            targetW = x.toDouble()
        }
    }

    private fun initVideo(streamUrl: String) {
        val options = arrayListOf(
            "--rtsp-tcp",
            "--network-caching=150",
            "--clock-jitter=0",
            "--drop-late-frames",
            "--skip-frames"
        )

        libVLC = LibVLC(this, options)
        mediaPlayer = MediaPlayer(libVLC)

        mediaPlayer.attachViews(vlcVideoLayout, null, false, false)

        val media = Media(libVLC, Uri.parse(streamUrl)).apply {
            // Software decode is safer here because ExoPlayer/MediaCodec showed green frames.
            // For 640x480 this should be fine. If CPU is too high, try true instead.
            setHWDecoderEnabled(false, false)
            addOption(":rtsp-tcp")
            addOption(":network-caching=150")
        }

        mediaPlayer.media = media
        media.release()

        mediaPlayer.play()
    }

    private fun startDriveLoop() {
        driveLoop = Executors.newSingleThreadScheduledExecutor()
        driveLoop.scheduleWithFixedDelay({
            val v = targetV
            val w = targetW
            val s = seq.getAndIncrement()
            val ts = System.currentTimeMillis()
            val json = Commands.drive(v, w, s, ts)

            io.execute {
                udp.sendUtf8(json)
            }
        }, 0, 33, TimeUnit.MILLISECONDS)
    }

    private fun sendStopOnce() {
        val s = seq.getAndIncrement()
        val ts = System.currentTimeMillis()
        val json = Commands.drive(0.0, 0.0, s, ts)

        io.execute {
            udp.sendUtf8(json)
        }
    }

    override fun onDestroy() {
        sendStopOnce()

        try {
            driveLoop.shutdownNow()
        } catch (_: Throwable) {}

        try {
            io.shutdown()
        } catch (_: Throwable) {}

        try {
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            libVLC.release()
        } catch (_: Throwable) {}

        try {
            udp.close()
        } catch (_: Throwable) {}

        super.onDestroy()
    }
}
