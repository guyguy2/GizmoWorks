package com.happypuppy.gizmoworks.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.gizmoworks.sim.BackdropTheme
import com.happypuppy.gizmoworks.sim.WorkshopConstants
import com.happypuppy.gizmoworks.ui.GameUiPrimitives
import kotlin.math.max

/**
 * Renders cover-aspect workshop backdrops across ultra-wide viewports
 * (zero pillarboxes) plus playfield frame and optional 8u blueprint grid.
 */
class WorkshopBackdropRenderer(private val sprites: WorkshopSprites) {
    private val gridColor = Color(0.133f, 0.827f, 0.933f, 0.09f)
    private val frameOuterColor = Color(0.063f, 0.078f, 0.125f, 0.92f)
    private val frameBorderColor = Color(0.32f, 0.44f, 0.64f, 0.88f)
    private val playfieldTint = Color(0.035f, 0.055f, 0.110f, 0.14f)

    fun renderBackdropAndGrid(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        theme: BackdropTheme,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        showGrid: Boolean,
    ) {
        val tex = sprites.backdrops[theme] ?: sprites.backdrops.getValue(BackdropTheme.WOOD)
        batch.begin()
        batch.setColor(0.98f, 0.98f, 1f, 1f)
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        batch.draw(
            tex,
            leftX + (worldW - drawW) * 0.5f,
            bottomY + (worldH - drawH) * 0.5f,
            drawW,
            drawH,
        )
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()

        // GL_BLEND must be re-enabled after SpriteBatch.end()
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = playfieldTint
        shapes.rect(
            WorkshopConstants.PLAYFIELD_LEFT,
            WorkshopConstants.PLAYFIELD_BOTTOM,
            WorkshopConstants.PLAYFIELD_W,
            WorkshopConstants.PLAYFIELD_H,
        )
        shapes.end()

        if (showGrid) {
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Line)
            shapes.color = gridColor
            val step = WorkshopConstants.SNAP_GRID_SIZE * 2f // 16u visual lines for clean readability
            var x = WorkshopConstants.PLAYFIELD_LEFT + step
            while (x < WorkshopConstants.PLAYFIELD_RIGHT) {
                shapes.line(x, WorkshopConstants.PLAYFIELD_BOTTOM, x, WorkshopConstants.PLAYFIELD_TOP)
                x += step
            }
            var y = WorkshopConstants.PLAYFIELD_BOTTOM + step
            while (y < WorkshopConstants.PLAYFIELD_TOP) {
                shapes.line(WorkshopConstants.PLAYFIELD_LEFT, y, WorkshopConstants.PLAYFIELD_RIGHT, y)
                y += step
            }
            shapes.end()
        }

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.color = frameOuterColor
        shapes.rect(
            WorkshopConstants.PLAYFIELD_LEFT - 1f,
            WorkshopConstants.PLAYFIELD_BOTTOM - 1f,
            WorkshopConstants.PLAYFIELD_W + 2f,
            WorkshopConstants.PLAYFIELD_H + 2f,
        )
        shapes.color = frameBorderColor
        shapes.rect(
            WorkshopConstants.PLAYFIELD_LEFT,
            WorkshopConstants.PLAYFIELD_BOTTOM,
            WorkshopConstants.PLAYFIELD_W,
            WorkshopConstants.PLAYFIELD_H,
        )
        shapes.end()
    }
}
