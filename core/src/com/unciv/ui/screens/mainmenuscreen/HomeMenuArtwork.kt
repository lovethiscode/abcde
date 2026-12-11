package com.unciv.ui.screens.mainmenuscreen

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.sqrt

/** Screen-owned textures: the approved map art is cropped, never regenerated on the home screen. */
internal class HomeMenuArtwork : Disposable {
    private val map = Texture(Gdx.files.internal("ExtraImages/MainMenuMap.png")).apply {
        setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }

    fun cover(cornerRadius: Float) = object : BaseDrawable() {
        override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) {
            if (width <= 0f || height <= 0f) return
            val originalColor = batch.packedColor
            val alpha = batch.color.a
            val radius = minOf(cornerRadius, width / 2f, height / 2f)
            val scale = max(width / map.width, height / map.height)
            val u = (1f - width / (map.width * scale)) * .6f
            val v = (1f - height / (map.height * scale)) * .62f
            val du = width / (map.width * scale)
            val dv = height / (map.height * scale)
            // Horizontal strips preserve rounded corners without a stencil or a per-frame framebuffer.
            fun strip(bottom: Float, h: Float, inset: Float) {
                if (h <= 0f) return
                val fraction = (bottom + h * .5f) / height
                val shade = max(0f, kotlin.math.abs(fraction - .52f) * 2f - .24f)
                batch.setColor(.79f - shade * .64f, .88f - shade * .64f, .88f - shade * .57f, alpha)
                val left = inset / width
                val top = 1f - (bottom + h) / height
                batch.draw(map, x + inset, y + bottom, width - inset * 2f, h,
                    u + du * left, v + dv * (1f - bottom / height),
                    u + du * (1f - left), v + dv * top)
            }
            val middleStep = (height - 2f * radius) / 20f
            for (i in 0 until 20) strip(radius + i * middleStep, middleStep, 0f)
            val step = radius / 16f
            for (i in 0 until 16) {
                val bottom = i * step
                val dy = radius - bottom - step / 2f
                val inset = radius - sqrt(radius * radius - dy * dy)
                strip(bottom, step, inset)
                strip(height - bottom - step, step, inset)
            }
            batch.packedColor = originalColor
        }
    }

    override fun dispose() = map.dispose()
}
