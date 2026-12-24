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

        // Reabre a conexão por dentro quando o provedor a encerra
        // (canais .ts), sem derrubar o player.
        val comReconexao = androidx.media3.datasource.DataSource.Factory {
            ReconnectDataSource(http.createDataSource())
        }

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(DefaultDataSource.Factory(context, comReconexao))
            )
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 50_000,
                        /* maxBufferMs = */ 120_000,
                        /* bufferForPlaybackMs = */ 1_500,
                        /* bufferForPlaybackAfterRebufferMs = */ 1_500
                    )
                    .build()
            )
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .also { player ->
                if (BuildConfig.DEBUG) player.addAnalyticsListener(EventLogger())
            }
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
