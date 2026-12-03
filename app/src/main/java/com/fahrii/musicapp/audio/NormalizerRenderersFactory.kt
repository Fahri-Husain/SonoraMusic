package com.fahrii.musicapp.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Pabrik renderer yang menyisipkan [normalizer] (penyama volume antar lagu) ke rantai audio pemutar.
 * Rantai bawaan Media3 (lewati senyap, ubah kecepatan) tetap ikut, jadi pengaturan
 * "Lewati bagian senyap" tetap jalan. Satu normalizer untuk satu pemutar.
 */
@OptIn(UnstableApi::class)
class NormalizerRenderersFactory(
    context: Context,
    private val normalizer: LoudnessNormalizerAudioProcessor
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink =
        DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setAudioProcessors(arrayOf<AudioProcessor>(normalizer))
            .build()
}
