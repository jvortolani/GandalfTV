package com.centraltv.launcher

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.util.EventLogger

object PlayerSetup {

    fun criar(context: Context): ExoPlayer {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("GandalfTV")
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(DefaultDataSource.Factory(context, http))
            )
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 50_000,
                        /* maxBufferMs = */ 120_000,
                        /* bufferForPlaybackMs = */ 1_500,
                        /* bufferForPlaybackAfterRebufferMs = */ 3_000
                    )
                    .build()
            )
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .also { player ->
                if (BuildConfig.DEBUG) player.addAnalyticsListener(EventLogger())
            }
    }

    // Canais ao vivo .ts são fluxo contínuo numa única conexão — alguns
    // provedores encerram a conexão após poucos segundos (o player recebe
    // ENDED e congela). O mesmo canal costuma ter variante .m3u8 (HLS),
    // em que cada segmento é um pedido HTTP novo, imune a esse corte.
    fun urlPreferida(url: String): String =
        if (url.endsWith(".ts", ignoreCase = true)) {
            url.dropLast(3) + ".m3u8"
        } else {
            url
        }

    // Permite pequena aceleração para recuperar o atraso após engasgo
    // em transmissões ao vivo.
    fun item(url: String): MediaItem =
        MediaItem.Builder()
            .setUri(url)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMaxPlaybackSpeed(1.06f)
                    .build()
            )
            .build()
}
