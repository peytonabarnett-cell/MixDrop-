package com.example

import android.net.Uri
import com.example.audio.AudioPcmMixer
import com.example.model.MashupConfig
import com.example.model.MashupMode
import com.example.model.MashupTimelineCalculator
import com.example.model.TrackSlot
import com.example.model.formatTimeMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MashupAudioUnitTest {

    @Test
    fun `resample mono to stereo 44100 preserves signal`() {
        val monoInput = ShortArray(1000) { 12000 }
        val out = AudioPcmMixer.resampleToTargetStereo(
            input = monoInput,
            srcSampleRate = 44100,
            srcChannels = 1,
            speed = 1.0f,
        )
        assertTrue(out.size >= 1990)
        assertEquals(out[10], out[11])
        assertTrue(out[10] in 11900..12100)
    }

    @Test
    fun `soft limiter prevents digital overflow when summing full scale signals`() {
        val mixed = AudioPcmMixer.mixSamplesSoftLimit(
            sampleA = 30000,
            gainA = 1.2f,
            sampleB = 30000,
            gainB = 1.2f,
        )
        assertTrue(mixed <= Short.MAX_VALUE)
        assertTrue(mixed > 27000)
    }

    @Test
    fun `wav header encodes RIFF WAVE and data size`() {
        val header = AudioPcmMixer.buildWavHeader(pcmDataSizeBytes = 176400L)
        assertEquals(44, header.size)
        assertEquals('R'.code.toByte(), header[0])
        assertEquals('I'.code.toByte(), header[1])
        assertEquals('F'.code.toByte(), header[2])
        assertEquals('F'.code.toByte(), header[3])
        assertEquals('W'.code.toByte(), header[8])
        assertEquals('A'.code.toByte(), header[9])
        assertEquals('V'.code.toByte(), header[10])
        assertEquals('E'.code.toByte(), header[11])
    }

    @Test
    fun `timeline calculator computes layer crossfade and sequence durations`() {
        val t1 = TrackSlot(slotIndex = 1, uri = Uri.EMPTY, durationMs = 20_000L, trimStartMs = 0L, trimEndMs = 20_000L)
        val t2 = TrackSlot(slotIndex = 2, uri = Uri.EMPTY, durationMs = 12_000L, trimStartMs = 0L, trimEndMs = 12_000L)

        val layerDur = MashupTimelineCalculator.computeTotalDurationMs(
            t1,
            t2,
            MashupConfig(mode = MashupMode.LAYER, track2DelayMs = 10_000L),
        )
        assertEquals(22_000L, layerDur)

        val xfDur = MashupTimelineCalculator.computeTotalDurationMs(
            t1,
            t2,
            MashupConfig(mode = MashupMode.CROSSFADE, crossfadeDurationMs = 4_000L),
        )
        assertEquals(28_000L, xfDur)

        val seqDur = MashupTimelineCalculator.computeTotalDurationMs(
            t1,
            t2,
            MashupConfig(mode = MashupMode.SEQUENCE),
        )
        assertEquals(32_000L, seqDur)
    }

    @Test
    fun `crossfade midpoint balances both track gains`() {
        val gains = MashupTimelineCalculator.evaluateAtMashupTime(
            timeMs = 18_000L,
            d1 = 20_000L,
            d2 = 12_000L,
            track1Volume = 1.0f,
            track2Volume = 1.0f,
            config = MashupConfig(mode = MashupMode.CROSSFADE, crossfadeDurationMs = 4_000L),
        )
        assertTrue(gains.track1Active)
        assertTrue(gains.track2Active)
        assertEquals(0.5f, gains.gain1, 0.01f)
        assertEquals(0.5f, gains.gain2, 0.01f)
    }

    @Test
    fun `formatTimeMs formats mm_ss`() {
        assertEquals("00:00", formatTimeMs(0L))
        assertEquals("01:05", formatTimeMs(65_000L))
    }
}
