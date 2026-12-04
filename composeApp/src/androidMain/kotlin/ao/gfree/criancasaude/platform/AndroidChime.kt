package ao.gfree.criancasaude.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sin

internal object AndroidChime {
  private val scope = CoroutineScope(Dispatchers.Default)

  /**
   * Plays a gentle 3-tone chime (C5 -> E5 -> G5) to celebrate medication adherence,
   * hydration log, or milestone completion with zero blocking dialogs.
   */
  fun playPleasantChime() {
    scope.launch {
      try {
        val sampleRate = 44100
        val noteDurations = intArrayOf(120, 120, 200) // ms per note
        val frequencies = doubleArrayOf(523.25, 659.25, 783.99) // C5, E5, G5

        var totalSamples = 0
        for (dur in noteDurations) {
          totalSamples += (sampleRate * dur) / 1000
        }

        val generatedSnd = ShortArray(totalSamples)
        var sampleIndex = 0

        for (i in frequencies.indices) {
          val freq = frequencies[i]
          val numSamplesInNote = (sampleRate * noteDurations[i]) / 1000
          for (j in 0 until numSamplesInNote) {
            val t = j.toDouble() / sampleRate
            // Apply gentle attack and decay envelope to prevent clicks
            val envelope = when {
              j < numSamplesInNote * 0.1 -> j / (numSamplesInNote * 0.1)
              j > numSamplesInNote * 0.7 -> (numSamplesInNote - j) / (numSamplesInNote * 0.3)
              else -> 1.0
            }
            val sampleVal = (sin(2.0 * Math.PI * freq * t) * 28000 * envelope).toInt()
            generatedSnd[sampleIndex++] = sampleVal.coerceIn(-32767, 32767).toShort()
          }
        }

        val track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_NOTIFICATION)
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
          .setBufferSizeInBytes(generatedSnd.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

        track.write(generatedSnd, 0, generatedSnd.size)
        track.play()
        // Wait until playback ends, then release
        kotlinx.coroutines.delay(500)
        track.stop()
        track.release()
      } catch (e: Exception) {
        // Fallback gracefully if audio device is unavailable
      }
    }
  }

  fun playNotification(context: Any? = null) {
    playPleasantChime()
  }

  fun playSuccess(context: Any? = null) {
    playPleasantChime()
  }
}
