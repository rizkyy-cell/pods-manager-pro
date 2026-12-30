package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import java.io.File

class LayeredPanel(context: Context, private val content: View, private val minPanelHeight: Int) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        content.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val height = maxOf(content.measuredHeight, minPanelHeight)
        setMeasuredDimension(width, height)
        val exactHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        for (index in 0 until childCount) getChildAt(index).measure(exactWidth, exactHeight)
    }
}

class LoopingVideo(
    context: Context,
    private val file: File,
    private val onEnd: (() -> Unit)? = null,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var output: Surface? = null

    init {
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        val target = Surface(surface)
        output = target
        val next = MediaPlayer()
        player = next
        runCatching {
            next.setDataSource(file.path)
            next.setSurface(target)
            next.isLooping = onEnd == null
            next.setOnCompletionListener { onEnd?.invoke() }
            next.setVolume(0f, 0f)
            next.setOnVideoSizeChangedListener { _, videoWidth, videoHeight -> crop(videoWidth, videoHeight) }
            next.setOnErrorListener { _, _, _ ->
                onEnd?.invoke()
                true
            }
            next.setOnPreparedListener { it.start() }
            next.prepareAsync()
        }.onFailure {
            release()
            onEnd?.invoke()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        player?.let { active -> runCatching { crop(active.videoWidth, active.videoHeight) } }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    fun release() {
        player?.let { active -> runCatching { active.release() } }
        player = null
        output?.release()
        output = null
    }

    private fun crop(videoWidth: Int, videoHeight: Int) {
        if (videoWidth <= 0 || videoHeight <= 0 || width == 0 || height == 0) return
        val scale = maxOf(width.toFloat() / videoWidth, height.toFloat() / videoHeight)
        setTransform(
            Matrix().apply {
                setScale(videoWidth * scale / width, videoHeight * scale / height, width / 2f, height / 2f)
            },
        )
    }
}
