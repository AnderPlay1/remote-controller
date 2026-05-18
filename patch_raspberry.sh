#!/usr/bin/env bash
set -euo pipefail

echo "[1/6] Check files exist..."
MAIN="app/src/main/java/com/example/robotremotecontrol/MainActivity.kt"
GRADLE="app/build.gradle.kts"
UDP="app/src/main/java/com/example/robotremotecontrol/net/UdpClient.kt"
CMD="app/src/main/java/com/example/robotremotecontrol/proto/Commands.kt"

for f in "$MAIN" "$GRADLE" "$UDP" "$CMD"; do
  if [ ! -f "$f" ]; then
    echo "ERROR: missing file: $f"
    exit 1
  fi
done
echo "OK: files exist"

echo "[2/6] Backup MainActivity.kt and build.gradle.kts..."
cp -v "$MAIN" "${MAIN}.bak"
cp -v "$GRADLE" "${GRADLE}.bak"

echo "[3/6] Ensure RTSP dependency present in app/build.gradle.kts..."
# Insert implementation(...) right after the first 'dependencies {' if not present
perl -0777 -i -pe '
  my $dep = qq{    implementation("androidx.media3:media3-exoplayer-rtsp:1.2.1")\n};
  if ($_ !~ /media3-exoplayer-rtsp/) {
    if ($_ =~ /dependencies\s*\{/) {
      s/(dependencies\s*\{\s*)/$1\n$dep/;
    } else {
      die "No dependencies { } block found in app/build.gradle.kts\n";
    }
  }
' "$GRADLE"

echo "[4/6] Replace MainActivity.kt with Raspberry RTSP + UDP drive loop..."
cat > "$MAIN" <<'KOT'
package com.example.robotremotecontrol

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.robotremotecontrol.control.JoystickView
import com.example.robotremotecontrol.net.UdpClient
import com.example.robotremotecontrol.proto.Commands
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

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
            // JoystickView обычно x,y в [-1..1]
            // Принято: вперед = +v. Часто y вверх отрицательный -> инвертируем.
            targetV = clamp((-y).toDouble(), -1.0, 1.0)
            targetW = clamp((x).toDouble(), -1.0, 1.0)
        }
    }

    private fun initVideo(url: String) {
        player = ExoPlayer.Builder(this).build()
        playerView.player = player
        val mediaItem = MediaItem.fromUri(Uri.parse(url))
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    private fun startDriveLoop() {
        driveLoop = Executors.newSingleThreadScheduledExecutor()
        driveLoop.scheduleAtFixedRate({
            val v = targetV
            val w = targetW
            val s = seq.getAndIncrement()
            val ts = System.currentTimeMillis()
            val json = Commands.drive(v, w, s, ts)
            io.execute { udp.sendUtf8(json) }
        }, 0, 33, TimeUnit.MILLISECONDS) // ~30 Hz
    }

    private fun sendStopOnce() {
        val s = seq.getAndIncrement()
        val ts = System.currentTimeMillis()
        val json = Commands.drive(0.0, 0.0, s, ts)
        io.execute { udp.sendUtf8(json) }
    }

    private fun clamp(v: Double, lo: Double, hi: Double): Double =
        when {
            v < lo -> lo
            v > hi -> hi
            else -> v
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
KOT

echo "[5/6] Verify edits..."
echo "---- media3-exoplayer-rtsp line:"
grep -n "media3-exoplayer-rtsp" "$GRADLE" || { echo "ERROR: dependency not found after patch"; exit 1; }

echo "---- MainActivity RTSP/UDP lines:"
grep -nE "rtsp://10\.42\.0\.1:8554/cam|UdpClient|Commands\.drive|udpPort" "$MAIN" || true

echo "[6/6] Done."
echo ""
echo "NEXT: build debug APK:"
echo "  ./gradlew :app:assembleDebug"
