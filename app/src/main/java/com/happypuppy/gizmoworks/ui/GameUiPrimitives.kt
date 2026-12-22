package com.happypuppy.gizmoworks.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

/**
 * HappyPuppyApps Option A dark-first UI palette and GL_BLEND-safe 16-bit drawing primitives.
 */
object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 0.95f)
    val SURFACE_CARD: Color = Color(0.067f, 0.094f, 0.173f, 0.96f)
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val SURFACE_PRESSED: Color = Color.valueOf("10182E")
    val SURFACE_DISABLED: Color = Color.valueOf("0E1528")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val BUTTON_OUTLINE: Color = Color.valueOf("101420")
    val BUTTON_BEVEL_LIGHT: Color = Color(1f, 1f, 1f, 0.24f)
    val BUTTON_BEVEL_DARK: Color = Color(0.03f, 0.05f, 0.10f, 0.44f)
    val TOOLTIP_BG: Color = Color(0.043f, 0.063f, 0.125f, 0.95f)
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.72f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("94A3B8")
    val TEXT_ON_ACCENT: Color = Color.valueOf("07101F")
    val ICON_DISABLED: Color = Color(0.58f, 0.64f, 0.72f, 0.42f)

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")
}

data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun contains(px: Float, py: Float): Boolean =
        w > 0f && h > 0f && px >= x && px <= x + w && py >= y && py <= y + h
}

object GameUiPrimitives {
    private val tmpFill = Color()

    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f)
        shapes.color = color
        shapes.rect(x + r, y + r, w - 2f * r, h - 2f * r)
        shapes.rect(x + r, y, w - 2f * r, r)
        shapes.rect(x + r, y + h - r, w - 2f * r, r)
        shapes.rect(x, y + r, r, h - 2f * r)
        shapes.rect(x + w - r, y + r, r, h - 2f * r)
        shapes.arc(x + r, y + r, r, 180f, 90f, 16)
        shapes.arc(x + w - r, y + r, r, 270f, 90f, 16)
        shapes.arc(x + w - r, y + h - r, r, 0f, 90f, 16)
        shapes.arc(x + r, y + h - r, r, 90f, 90f, 16)
    }

    private fun drawChamferedPixelRect(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        cut: Float,
        color: Color,
    ) {
        val c = cut.coerceAtMost(minOf(w, h) * 0.25f)
        shapes.color = color
        shapes.rect(x + c, y, w - 2f * c, h)
        shapes.rect(x, y + c, w, h - 2f * c)
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        card: HitRect,
        accentBorder: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        drawChamferedPixelRect(shapes, card.x - 4f, card.y - 4f, card.w + 8f, card.h + 8f, 6f, GameUiPalette.BUTTON_OUTLINE)
        drawChamferedPixelRect(shapes, card.x - 2f, card.y - 2f, card.w + 4f, card.h + 4f, 4f, accentBorder)
        drawChamferedPixelRect(shapes, card.x, card.y, card.w, card.h, 3f, GameUiPalette.SURFACE_CARD)
        shapes.end()
    }

    /**
     * Crisp 16-bit pixel-bevel button with dark #101420 outer outline, 2u top highlight /
     * bottom shadow bevels, and tactile pressed/disabled state styling (zero allocations).
     */
    fun drawPixelButton(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        border: Color? = null,
        pressed: Boolean = false,
        disabled: Boolean = false,
    ) {
        val x = rect.x
        val y = rect.y
        val w = rect.w
        val h = rect.h
        if (w <= 0f || h <= 0f) return

        // Dark 16-bit pixel outer outline (#101420)
        drawChamferedPixelRect(shapes, x - 2f, y - 2f, w + 4f, h + 4f, 3f, GameUiPalette.BUTTON_OUTLINE)

        // Optional subtle/accent rim
        val inset = if (border != null) {
            drawChamferedPixelRect(shapes, x, y, w, h, 2f, border)
            1.5f
        } else {
            0f
        }

        val ix = x + inset
        val iy = y + inset
        val iw = (w - inset * 2f).coerceAtLeast(2f)
        val ih = (h - inset * 2f).coerceAtLeast(2f)

        // Button face fill
        when {
            disabled -> tmpFill.set(GameUiPalette.SURFACE_DISABLED)
            pressed -> tmpFill.set(bg.r * 0.78f, bg.g * 0.78f, bg.b * 0.78f, bg.a)
            else -> tmpFill.set(bg)
        }
        drawChamferedPixelRect(shapes, ix, iy, iw, ih, 2f, tmpFill)

        // 2u 16-bit pixel bevel highlights & shadows (Y-up)
        if (!disabled) {
            val bevel = 2f
            if (pressed) {
                // Depressed: dark top & left inner shadow, faint bottom catch-light
                shapes.color = GameUiPalette.BUTTON_BEVEL_DARK
                shapes.rect(ix + 2f, iy + ih - bevel - 0.5f, iw - 4f, bevel + 0.5f)
                shapes.rect(ix, iy + 2f, bevel, ih - 4f)
                shapes.color = GameUiPalette.BUTTON_BEVEL_LIGHT
                shapes.rect(ix + 2f, iy, iw - 4f, 1.5f)
            } else {
                // Raised: bright top & left bevel, crisp dark bottom & right shadow
                shapes.color = GameUiPalette.BUTTON_BEVEL_LIGHT
                shapes.rect(ix + 2f, iy + ih - bevel, iw - 4f, bevel)
                shapes.rect(ix, iy + 2f, bevel, ih - 4f)
                shapes.color = GameUiPalette.BUTTON_BEVEL_DARK
                shapes.rect(ix + 2f, iy, iw - 4f, bevel + 0.5f)
                shapes.rect(ix + iw - bevel, iy + 2f, bevel, ih - 4f)
            }
        }
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        border: Color? = null,
        @Suppress("UNUSED_PARAMETER") radius: Float = 8f,
        pressed: Boolean = false,
        disabled: Boolean = false,
    ) {
        drawPixelButton(shapes, rect, bg, border, pressed = pressed, disabled = disabled)
    }

    /**
     * Draws a crisp Nearest-filtered pixel-art icon centered inside [rect],
     * shifting down 1.5u when [pressed] for tactile 16-bit press feedback.
     */
    fun drawIconCentered(
        batch: SpriteBatch,
        texture: Texture,
        rect: HitRect,
        iconSize: Float,
        tint: Color = GameUiPalette.TEXT_PRIMARY,
        pressed: Boolean = false,
        alpha: Float = 1f,
    ) {
        if (rect.w <= 0f || rect.h <= 0f) return
        val aspect = texture.width.toFloat() / texture.height.coerceAtLeast(1).toFloat()
        val dw = if (aspect >= 1f) iconSize else iconSize * aspect
        val dh = if (aspect >= 1f) iconSize / aspect else iconSize
        val dx = rect.x + (rect.w - dw) * 0.5f
        val dy = rect.y + (rect.h - dh) * 0.5f - (if (pressed) 1.5f else 0f)
        batch.setColor(tint.r, tint.g, tint.b, tint.a * alpha)
        batch.draw(texture, dx, dy, dw, dh)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    fun drawIconAt(
        batch: SpriteBatch,
        texture: Texture,
        centerX: Float,
        centerY: Float,
        iconSize: Float,
        tint: Color = GameUiPalette.TEXT_PRIMARY,
        alpha: Float = 1f,
    ) {
        val aspect = texture.width.toFloat() / texture.height.coerceAtLeast(1).toFloat()
        val dw = if (aspect >= 1f) iconSize else iconSize * aspect
        val dh = if (aspect >= 1f) iconSize / aspect else iconSize
        batch.setColor(tint.r, tint.g, tint.b, tint.a * alpha)
        batch.draw(texture, centerX - dw * 0.5f, centerY - dh * 0.5f, dw, dh)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /**
     * Draws a leading pixel icon paired with concise text inside [rect].
     */
    fun drawIconLeftOfText(
        batch: SpriteBatch,
        texture: Texture,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rect: HitRect,
        iconSize: Float,
        textScale: Float,
        color: Color = GameUiPalette.TEXT_PRIMARY,
        gap: Float = 10f,
        centered: Boolean = true,
        leftPad: Float = 14f,
        pressed: Boolean = false,
    ) {
        font.data.setScale(textScale)
        font.color = color
        layout.setText(font, text)

        val aspect = texture.width.toFloat() / texture.height.coerceAtLeast(1).toFloat()
        val dw = if (aspect >= 1f) iconSize else iconSize * aspect
        val dh = if (aspect >= 1f) iconSize / aspect else iconSize
        val pressShift = if (pressed) 1.5f else 0f
        val cy = rect.y + rect.h * 0.5f - pressShift

        val startX = if (centered) {
            rect.x + (rect.w - (dw + gap + layout.width)) * 0.5f
        } else {
            rect.x + leftPad
        }

        batch.setColor(color.r, color.g, color.b, color.a)
        batch.draw(texture, startX, cy - dh * 0.5f, dw, dh)
        batch.setColor(1f, 1f, 1f, 1f)
        font.draw(batch, layout, startX + dw + gap, cy + layout.height * 0.5f)
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 0.5f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        x: Float,
        centerY: Float,
        scale: Float = 0.5f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, x, centerY + layout.height * 0.5f)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 0.5f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f)
    }
}
