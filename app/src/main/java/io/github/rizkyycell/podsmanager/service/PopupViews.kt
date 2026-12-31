package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import io.github.rizkyycell.podsmanager.core.ImagePlace
import java.io.File

class LayeredPanel(context: Context, private val content: View, private val minPanelHeight: Int, private val shape: Float) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        content.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val room = (resources.displayMetrics.heightPixels * 0.78f).toInt()
        val wanted = (width * shape).toInt().coerceAtMost(room)
        val height = maxOf(content.measuredHeight, minPanelHeight, wanted)
        setMeasuredDimension(width, height)
        val exactHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        for (index in 0 until childCount) getChildAt(index).measure(exactWidth, exactHeight)
    }
}

@SuppressLint("ViewConstructor")
class PlacedImage(context: Context, private val place: ImagePlace) : ImageView(context) {
    init {
        scaleType = ScaleType.MATRIX
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        arrange()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        arrange()
    }

    private fun arrange() {
        val picture = drawable ?: return
        if (width == 0 || height == 0 || picture.intrinsicWidth <= 0 || picture.intrinsicHeight <= 0) return
        val frame = place.frame(picture.intrinsicWidth, picture.intrinsicHeight, width.toFloat(), height.toFloat())
        imageMatrix = Matrix().apply {
            setScale(frame.width / picture.intrinsicWidth, frame.height / picture.intrinsicHeight)
            postTranslate(frame.left, frame.top)
        }
    }
}

@SuppressLint("ViewConstructor")
class LoopingVideo(
    context: Context,
    private val file: File,
    private val place: ImagePlace,
    private val onEnd: (() -> Unit)? = null,
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var output: Surface? = null

    init {
        surfaceTextureListener = this
        isOpaque = false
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
        val frame = place.frame(videoWidth, videoHeight, width.toFloat(), height.toFloat())
        setTransform(
            Matrix().apply {
                setScale(frame.width / width, frame.height / height)
                postTranslate(frame.left, frame.top)
            },
        )
    }
}
