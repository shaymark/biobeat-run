package com.biobeat.run.platform

import com.biobeat.run.domain.ROUTE_SHARE_OSM_ATTRIBUTION
import com.biobeat.run.ui.routeMapProjection
import com.biobeat.run.domain.RouteShareImageSpec
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGContextAddLineToPoint
import platform.CoreGraphics.CGContextFillEllipseInRect
import platform.CoreGraphics.CGContextMoveToPoint
import platform.CoreGraphics.CGContextRestoreGState
import platform.CoreGraphics.CGContextAddPath
import platform.CoreGraphics.CGContextSetLineCap
import platform.CoreGraphics.CGContextSetLineJoin
import platform.CoreGraphics.CGLineCap
import platform.CoreGraphics.CGLineJoin
import platform.CoreGraphics.CGContextSaveGState
import platform.CoreGraphics.CGContextSetFillColorWithColor
import platform.CoreGraphics.CGContextSetLineWidth
import platform.CoreGraphics.CGContextSetStrokeColorWithColor
import platform.CoreGraphics.CGContextStrokePath
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSString
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIBezierPath
import platform.UIKit.UIImage
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.NSMutableParagraphStyle
import platform.UIKit.NSParagraphStyleAttributeName
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.NSTextAlignmentLeft
import platform.UIKit.NSTextAlignmentRight
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetCurrentContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIRectFill
import platform.UIKit.drawInRect
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
actual fun renderRouteSharePng(spec: RouteShareImageSpec): ByteArray? {
    return runCatching {
        val width = spec.width.toDouble()
        val height = spec.height.toDouble()
        val palette = spec.palette
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), true, 1.0)
        val context = UIGraphicsGetCurrentContext() ?: run {
            UIGraphicsEndImageContext()
            return null
        }

        uiColor(palette.background).setFill()
        UIRectFill(CGRectMake(0.0, 0.0, width, height))

        uiColor(palette.card).setFill()
        UIRectFill(CGRectMake(36.0, 36.0, width - 72.0, height - 72.0))

        drawText("BIOBEAT RUN  ·  WALK THE TALK", 72.0, 78.0, 28.0, palette.route, bold = true, rightAligned = false)
        drawText(spec.title, 72.0, 132.0, 48.0, palette.text, bold = true, rightAligned = spec.hebrew, canvasWidth = width)
        drawText(spec.dateLabel, 72.0, 188.0, 30.0, palette.muted, bold = false, rightAligned = spec.hebrew, canvasWidth = width)

        val mapLeft = 72.0
        val mapTop = 258.0
        val mapWidth = width - 144.0
        val mapHeight = 502.0
        uiColor(palette.map).setFill()
        UIRectFill(CGRectMake(mapLeft, mapTop, mapWidth, mapHeight))

        CGContextSaveGState(context)
        val mapRect = CGRectMake(mapLeft, mapTop, mapWidth, mapHeight)
        CGContextAddPath(context, UIBezierPath.bezierPathWithRoundedRect(mapRect, cornerRadius = 28.0).CGPath)
        platform.CoreGraphics.CGContextClip(context)

        // Real OSM street-map tiles underneath the route (same projection as the in-app RouteMap).
        // UIImage.drawInRect draws in UIKit orientation, so tiles are not flipped in this context.
        var drawnTiles = 0
        spec.mapTiles.forEach { tile ->
            val bytes = tile.bytes
            if (bytes.isEmpty()) return@forEach
            val image = runCatching { UIImage.imageWithData(bytes.toNSData()) }.getOrNull() ?: return@forEach
            val slot = tile.slot
            val w = (slot.right - slot.left).toDouble()
            val h = (slot.bottom - slot.top).toDouble()
            if (w > 0.0 && h > 0.0) {
                image.drawInRect(CGRectMake(slot.left.toDouble(), slot.top.toDouble(), w, h))
                drawnTiles++
            }
        }
        val hasMap = drawnTiles > 0
        if (hasMap) {
            // Subtle polish so the route and markers stay crisp over the street map.
            uiColor(if (spec.dark) 0x470B1220 else 0x1FFFFFFF).setFill()
            UIRectFill(mapRect)
        } else {
            CGContextSetStrokeColorWithColor(context, uiColor(palette.grid).CGColor)
            CGContextSetLineWidth(context, 2.0)
            var gridX = mapLeft + 48.0
            while (gridX < mapLeft + mapWidth) {
                CGContextMoveToPoint(context, gridX, mapTop)
                CGContextAddLineToPoint(context, gridX, mapTop + mapHeight)
                CGContextStrokePath(context)
                gridX += 72.0
            }
            var gridY = mapTop + 48.0
            while (gridY < mapTop + mapHeight) {
                CGContextMoveToPoint(context, mapLeft, gridY)
                CGContextAddLineToPoint(context, mapLeft + mapWidth, gridY)
                CGContextStrokePath(context)
                gridY += 72.0
            }
        }

        val mapProjection = routeMapProjection(spec.route, mapWidth.toFloat(), mapHeight.toFloat())
        val projected = spec.route.map { mapProjection.project(it.lat, it.lon, mapWidth.toFloat(), mapHeight.toFloat()) }
        val unit = width / 1080.0
        val halo = if (spec.dark) 0xB8000000 else 0xEBFFFFFF
        CGContextSetLineCap(context, CGLineCap.kCGLineCapRound)
        CGContextSetLineJoin(context, CGLineJoin.kCGLineJoinRound)
        if (projected.size >= 2) {
            CGContextSetStrokeColorWithColor(context, uiColor(halo).CGColor)
            CGContextSetLineWidth(context, 22.0 * unit)
            projected.forEachIndexed { index, point ->
                val x = mapLeft + point.x
                val y = mapTop + point.y
                if (index == 0) CGContextMoveToPoint(context, x.toDouble(), y.toDouble())
                else CGContextAddLineToPoint(context, x.toDouble(), y.toDouble())
            }
            CGContextStrokePath(context)
            CGContextSetStrokeColorWithColor(context, uiColor(palette.route).CGColor)
            CGContextSetLineWidth(context, 14.0 * unit)
            projected.forEachIndexed { index, point ->
                val x = mapLeft + point.x
                val y = mapTop + point.y
                if (index == 0) CGContextMoveToPoint(context, x.toDouble(), y.toDouble())
                else CGContextAddLineToPoint(context, x.toDouble(), y.toDouble())
            }
            CGContextStrokePath(context)
        }
        projected.firstOrNull()?.let { start ->
            CGContextSetFillColorWithColor(context, uiColor(halo).CGColor)
            CGContextFillEllipseInRect(
                context,
                CGRectMake(mapLeft + start.x - 22.0 * unit, mapTop + start.y - 22.0 * unit, 44.0 * unit, 44.0 * unit),
            )
            CGContextSetFillColorWithColor(context, uiColor(palette.start).CGColor)
            CGContextFillEllipseInRect(
                context,
                CGRectMake(mapLeft + start.x - 16.0 * unit, mapTop + start.y - 16.0 * unit, 32.0 * unit, 32.0 * unit),
            )
        }
        projected.lastOrNull()?.let { end ->
            CGContextSetFillColorWithColor(context, uiColor(halo).CGColor)
            CGContextFillEllipseInRect(
                context,
                CGRectMake(mapLeft + end.x - 22.0 * unit, mapTop + end.y - 22.0 * unit, 44.0 * unit, 44.0 * unit),
            )
            CGContextSetFillColorWithColor(context, uiColor(palette.end).CGColor)
            CGContextFillEllipseInRect(
                context,
                CGRectMake(mapLeft + end.x - 16.0 * unit, mapTop + end.y - 16.0 * unit, 32.0 * unit, 32.0 * unit),
            )
        }
        if (hasMap) {
            val label = ROUTE_SHARE_OSM_ATTRIBUTION
            val boxW = 150.0 * unit
            val boxH = 30.0 * unit
            val boxRight = mapLeft + mapWidth - 12.0 * unit
            val boxBottom = mapTop + mapHeight - 12.0 * unit
            uiColor(0xCCFFFFFF).setFill()
            UIBezierPath.bezierPathWithRoundedRect(
                CGRectMake(boxRight - boxW, boxBottom - boxH, boxW, boxH),
                cornerRadius = 8.0 * unit,
            ).fill()
            drawText(label, boxRight - boxW, boxBottom - boxH + 3.0 * unit, 19.0 * unit, 0xFF1E293B, bold = false, rightAligned = false, boxWidth = boxW, center = true)
        }
        CGContextRestoreGState(context)

        val stats = listOf(
            spec.distanceLabel to spec.distanceCaption,
            spec.durationLabel to spec.durationCaption,
            spec.paceLabel to spec.paceCaption,
            spec.speedLabel to spec.speedCaption,
        )
        val colWidth = (width - 144.0) / stats.size
        stats.forEachIndexed { index, (value, label) ->
            val cx = 72.0 + colWidth * index
            drawText(value, cx, 800.0, 36.0, palette.text, bold = true, rightAligned = false, boxWidth = colWidth, center = true)
            drawText(label, cx, 848.0, 24.0, palette.muted, bold = false, rightAligned = false, boxWidth = colWidth, center = true)
        }
        drawText("Walk the Talk", 72.0, 940.0, 28.0, palette.route, bold = true, rightAligned = false)
        if (spec.hebrew) {
            drawText(spec.endCaption, width - 280.0, 940.0, 26.0, palette.end, bold = true, rightAligned = false)
            drawText(spec.startCaption, width - 180.0, 940.0, 26.0, palette.start, bold = true, rightAligned = false)
        } else {
            drawText(spec.startCaption, width - 280.0, 940.0, 26.0, palette.start, bold = true, rightAligned = false)
            drawText(spec.endCaption, width - 180.0, 940.0, 26.0, palette.end, bold = true, rightAligned = false)
        }

        val image = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        val png = image?.let { UIImagePNGRepresentation(it) } ?: return null
        png.toByteArray()
    }.getOrNull()
}

@OptIn(ExperimentalForeignApi::class)
private fun uiColor(argb: Long): UIColor {
    val a = ((argb shr 24) and 0xFF).toDouble() / 255.0
    val r = ((argb shr 16) and 0xFF).toDouble() / 255.0
    val g = ((argb shr 8) and 0xFF).toDouble() / 255.0
    val b = (argb and 0xFF).toDouble() / 255.0
    return UIColor.colorWithRed(r, green = g, blue = b, alpha = a)
}

@OptIn(ExperimentalForeignApi::class)
private fun drawText(
    text: String,
    x: Double,
    y: Double,
    size: Double,
    color: Long,
    bold: Boolean,
    rightAligned: Boolean,
    canvasWidth: Double = 1080.0,
    boxWidth: Double = 0.0,
    center: Boolean = false,
) {
    val font = if (bold) UIFont.boldSystemFontOfSize(size) else UIFont.systemFontOfSize(size)
    val paragraph = NSMutableParagraphStyle()
    paragraph.setAlignment(
        when {
            center -> NSTextAlignmentCenter
            rightAligned -> NSTextAlignmentRight
            else -> NSTextAlignmentLeft
        },
    )
    val attributes = mapOf<Any?, Any>(
        NSFontAttributeName to font,
        NSForegroundColorAttributeName to uiColor(color),
        NSParagraphStyleAttributeName to paragraph,
    )
    val width = when {
        center -> boxWidth
        rightAligned -> canvasWidth - 144.0
        else -> canvasWidth - x - 72.0
    }
    (text as NSString).drawInRect(
        CGRectMake(x, y, width, size + 12.0),
        withAttributes = attributes,
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData = memScoped {
    if (isEmpty()) NSData() else NSData.create(bytes = allocArrayOf(this@toNSData), length = size.toULong())
}

@OptIn(ExperimentalForeignApi::class)
private fun platform.Foundation.NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val output = ByteArray(size)
    output.usePinned { pinned ->
        memcpy(pinned.addressOf(0), bytes, length)
    }
    return output
}
