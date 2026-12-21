package com.biobeat.run.platform

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.biobeat.run.domain.RouteShareGeometry
import com.biobeat.run.domain.RouteShareImageSpec
import java.io.ByteArrayOutputStream

actual fun renderRouteSharePng(spec: RouteShareImageSpec): ByteArray? {
    return runCatching {
        val width = spec.width
        val height = spec.height
        val palette = spec.palette
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val titlePaint = textPaint(palette.text, 52f, bold = true, align = Paint.Align.RIGHT)
        val mutedPaint = textPaint(palette.muted, 32f, bold = false, align = Paint.Align.RIGHT)
        val brandPaint = textPaint(palette.route, 28f, bold = true, align = Paint.Align.LEFT)
        val statValuePaint = textPaint(palette.text, 40f, bold = true, align = Paint.Align.CENTER)
        val statLabelPaint = textPaint(palette.muted, 26f, bold = false, align = Paint.Align.CENTER)

        fill.color = palette.background.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)

        val card = RectF(36f, 36f, width - 36f, height - 36f)
        fill.color = palette.card.toInt()
        canvas.drawRoundRect(card, 36f, 36f, fill)
        stroke.color = palette.border.toInt()
        stroke.strokeWidth = 3f
        canvas.drawRoundRect(card, 36f, 36f, stroke)

        canvas.drawText("BIOBEAT RUN  ·  WALK THE TALK", 72f, 110f, brandPaint)
        canvas.drawText(spec.title, width - 72f, 178f, titlePaint)
        canvas.drawText(spec.dateLabel, width - 72f, 226f, mutedPaint)

        val mapRect = RectF(72f, 258f, width - 72f, 760f)
        fill.color = palette.map.toInt()
        canvas.drawRoundRect(mapRect, 28f, 28f, fill)
        stroke.color = palette.border.toInt()
        stroke.strokeWidth = 2f
        canvas.drawRoundRect(mapRect, 28f, 28f, stroke)

        canvas.save()
        canvas.clipRect(mapRect)
        stroke.color = palette.grid.toInt()
        stroke.strokeWidth = 2f
        var gridX = mapRect.left + 48f
        while (gridX < mapRect.right) {
            canvas.drawLine(gridX, mapRect.top, gridX, mapRect.bottom, stroke)
            gridX += 72f
        }
        var gridY = mapRect.top + 48f
        while (gridY < mapRect.bottom) {
            canvas.drawLine(mapRect.left, gridY, mapRect.right, gridY, stroke)
            gridY += 72f
        }

        val projection = RouteShareGeometry.project(
            route = spec.route,
            width = mapRect.width(),
            height = mapRect.height(),
            padding = 48f,
        )
        if (projection.points.size >= 2) {
            val path = Path()
            projection.points.forEachIndexed { index, point ->
                val x = mapRect.left + point.x
                val y = mapRect.top + point.y
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            stroke.color = palette.route.toInt()
            stroke.strokeWidth = 12f
            canvas.drawPath(path, stroke)
        }
        projection.start?.let { start ->
            fill.color = palette.start.toInt()
            canvas.drawCircle(mapRect.left + start.x, mapRect.top + start.y, 16f, fill)
        }
        projection.end?.let { end ->
            fill.color = palette.end.toInt()
            canvas.drawCircle(mapRect.left + end.x, mapRect.top + end.y, 16f, fill)
        }
        canvas.restore()

        val statsTop = 820f
        val columns = listOf(
            "מרחק" to spec.distanceLabel,
            "זמן" to spec.durationLabel,
            "קצב" to spec.paceLabel,
            "מהירות" to spec.speedLabel,
        )
        val colWidth = (width - 144f) / columns.size
        columns.forEachIndexed { index, (label, value) ->
            val cx = 72f + colWidth * index + colWidth / 2f
            canvas.drawText(value, cx, statsTop, statValuePaint)
            canvas.drawText(label, cx, statsTop + 42f, statLabelPaint)
        }
        canvas.drawText("התחלה", width - 72f, 980f, textPaint(palette.start, 28f, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("סיום", width - 200f, 980f, textPaint(palette.end, 28f, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("Walk the Talk", 72f, 980f, brandPaint)

        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        output.toByteArray()
    }.getOrNull()
}

private fun textPaint(color: Long, size: Float, bold: Boolean, align: Paint.Align): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toInt()
        textSize = size
        textAlign = align
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
    }
