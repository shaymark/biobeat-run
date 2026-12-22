package com.biobeat.run.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.biobeat.run.domain.ROUTE_SHARE_OSM_ATTRIBUTION
import com.biobeat.run.ui.routeMapProjection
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
        val titleAlign = if (spec.hebrew) Paint.Align.RIGHT else Paint.Align.LEFT
        val titleX = if (spec.hebrew) width - 72f else 72f
        val titlePaint = textPaint(palette.text, 52f, bold = true, align = titleAlign)
        val mutedPaint = textPaint(palette.muted, 32f, bold = false, align = titleAlign)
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
        canvas.drawText(spec.title, titleX, 178f, titlePaint)
        canvas.drawText(spec.dateLabel, titleX, 226f, mutedPaint)

        val mapRect = RectF(72f, 258f, width - 72f, 760f)
        fill.color = palette.map.toInt()
        canvas.drawRoundRect(mapRect, 28f, 28f, fill)
        stroke.color = palette.border.toInt()
        stroke.strokeWidth = 2f
        canvas.drawRoundRect(mapRect, 28f, 28f, stroke)

        val mapClip = Path().apply { addRoundRect(mapRect, 28f, 28f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(mapClip)

        // Real OSM street-map tiles underneath the route (same projection as the in-app RouteMap).
        val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var drawnTiles = 0
        spec.mapTiles.forEach { tile ->
            val bytes = tile.bytes
            if (bytes.isEmpty()) return@forEach
            val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull() ?: return@forEach
            val slot = tile.slot
            val dst = RectF(slot.left, slot.top, slot.right, slot.bottom)
            if (dst.width() > 0f && dst.height() > 0f) {
                canvas.drawBitmap(bmp, null, dst, tilePaint)
                drawnTiles++
            }
            bmp.recycle()
        }
        val hasMap = drawnTiles > 0
        if (hasMap) {
            // Subtle polish so the route and markers stay crisp over the street map.
            fill.color = if (spec.dark) 0x470B1220 else 0x1FFFFFFF
            canvas.drawRect(mapRect, fill)
        } else {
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
        }

        val mapProjection = routeMapProjection(spec.route, mapRect.width(), mapRect.height())
        val projected = spec.route.map { mapProjection.project(it.lat, it.lon, mapRect.width(), mapRect.height()) }
        val unit = width / 1080f
        val haloColor = if (spec.dark) 0xB8000000 else 0xEBFFFFFF
        if (projected.size >= 2) {
            val path = Path()
            projected.forEachIndexed { index, point ->
                val x = mapRect.left + point.x
                val y = mapRect.top + point.y
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            stroke.color = haloColor.toInt()
            stroke.strokeWidth = 22f * unit
            canvas.drawPath(path, stroke)
            stroke.color = palette.route.toInt()
            stroke.strokeWidth = 14f * unit
            canvas.drawPath(path, stroke)
        }
        projected.firstOrNull()?.let { start ->
            fill.color = haloColor.toInt()
            canvas.drawCircle(mapRect.left + start.x, mapRect.top + start.y, 22f * unit, fill)
            fill.color = palette.start.toInt()
            canvas.drawCircle(mapRect.left + start.x, mapRect.top + start.y, 16f * unit, fill)
        }
        projected.lastOrNull()?.let { end ->
            run {
                fill.color = haloColor.toInt()
                canvas.drawCircle(mapRect.left + end.x, mapRect.top + end.y, 22f * unit, fill)
                fill.color = palette.end.toInt()
                canvas.drawCircle(mapRect.left + end.x, mapRect.top + end.y, 16f * unit, fill)
            }
        }
        if (hasMap) {
            val attrPaint = textPaint(0xFF1E293B, 20f * unit, bold = false, align = Paint.Align.LEFT)
            val label = ROUTE_SHARE_OSM_ATTRIBUTION
            val textW = attrPaint.measureText(label)
            val padX = 10f * unit
            val boxH = 30f * unit
            val boxRight = mapRect.right - 12f * unit
            val boxBottom = mapRect.bottom - 12f * unit
            fill.color = 0xCCFFFFFF.toInt()
            canvas.drawRoundRect(
                RectF(boxRight - textW - padX * 2f, boxBottom - boxH, boxRight, boxBottom),
                8f * unit, 8f * unit, fill,
            )
            canvas.drawText(label, boxRight - textW - padX, boxBottom - 8f * unit, attrPaint)
        }
        canvas.restore()

        val statsTop = 820f
        val columns = listOf(
            spec.distanceCaption to spec.distanceLabel,
            spec.durationCaption to spec.durationLabel,
            spec.paceCaption to spec.paceLabel,
            spec.speedCaption to spec.speedLabel,
        )
        val colWidth = (width - 144f) / columns.size
        columns.forEachIndexed { index, (label, value) ->
            val cx = 72f + colWidth * index + colWidth / 2f
            canvas.drawText(value, cx, statsTop, statValuePaint)
            canvas.drawText(label, cx, statsTop + 42f, statLabelPaint)
        }
        if (spec.hebrew) {
            canvas.drawText(spec.startCaption, width - 72f, 980f, textPaint(palette.start, 28f, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText(spec.endCaption, width - 200f, 980f, textPaint(palette.end, 28f, bold = true, align = Paint.Align.RIGHT))
        } else {
            canvas.drawText(spec.startCaption, width - 220f, 980f, textPaint(palette.start, 28f, bold = true, align = Paint.Align.LEFT))
            canvas.drawText(spec.endCaption, width - 120f, 980f, textPaint(palette.end, 28f, bold = true, align = Paint.Align.LEFT))
        }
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
