package com.game.dream.map.pond;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.List;

/**
 * 在小地图 / 大地图上绘制观赏池塘（避免缩略采样漏掉小水面）
 */
public final class PondMapOverlay {

    private static final int FILL = Color.rgb(58, 102, 82);
    private static final int STROKE = Color.rgb(95, 145, 118);

    private PondMapOverlay() {
    }

    /** 小地图：玩家居中坐标系 */
    public static void drawOnMinimap(Canvas canvas, List<PondInstance> ponds,
                                     float playerX, float playerY,
                                     float centerX, float centerY, float viewScale) {
        if (ponds == null || ponds.isEmpty()) {
            return;
        }
        Paint fill = buildFillPaint();
        Paint stroke = buildStrokePaint(1.5f);
        for (PondInstance p : ponds) {
            float sx = centerX + (p.centerX - playerX) * viewScale;
            float sy = centerY + (p.centerY - playerY) * viewScale;
            drawPond(canvas, sx, sy, p, viewScale, fill, stroke);
        }
    }

    /** 大地图面板：世界坐标转屏幕 */
    public static void drawOnWorldMap(Canvas canvas, List<PondInstance> ponds,
                                      float viewScale, float panWorldX, float panWorldY,
                                      float mapViewLeft, float mapViewTop) {
        if (ponds == null || ponds.isEmpty()) {
            return;
        }
        Paint fill = buildFillPaint();
        Paint stroke = buildStrokePaint(2f);
        for (PondInstance p : ponds) {
            float sx = mapViewLeft + (p.centerX - panWorldX) * viewScale;
            float sy = mapViewTop + (p.centerY - panWorldY) * viewScale;
            drawPond(canvas, sx, sy, p, viewScale, fill, stroke);
        }
    }

    /** 全图缩略位图（固定 scale = outputSize / max(mapW, mapH)） */
    public static void drawOnOverviewBitmap(Canvas canvas, List<PondInstance> ponds, float scale) {
        if (ponds == null || ponds.isEmpty()) {
            return;
        }
        Paint fill = buildFillPaint();
        Paint stroke = buildStrokePaint(1f);
        for (PondInstance p : ponds) {
            float sx = p.centerX * scale;
            float sy = p.centerY * scale;
            float minR = Math.max(4f, Math.max(p.radiusA, p.radiusB) * scale);
            float viewScale = scale;
            if (p.radiusA * scale < minR || p.radiusB * scale < minR) {
                viewScale = scale * (minR / Math.max(p.radiusA, p.radiusB));
            }
            drawPond(canvas, sx, sy, p, viewScale, fill, stroke);
        }
    }

    private static void drawPond(Canvas canvas, float sx, float sy, PondInstance p,
                                 float viewScale, Paint fill, Paint stroke) {
        float hw = p.radiusA * viewScale;
        float hb = p.radiusB * viewScale;
        if (hw < 1f && hb < 1f) {
            return;
        }
        canvas.save();
        canvas.translate(sx, sy);
        canvas.rotate((float) Math.toDegrees(p.angle));
        if (p.shapeType == PondShapeType.CIRCLE) {
            float r = Math.max(hw, hb);
            hw = hb = r;
        }
        PondShapeUtil.drawLocalShape(canvas, p.shapeType, hw, hb, p.cornerFrac, fill);
        Path path = new Path();
        PondShapeUtil.buildLocalPath(path, p.shapeType, hw, hb, p.cornerFrac);
        canvas.drawPath(path, stroke);
        canvas.restore();
    }

    private static Paint buildFillPaint() {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(FILL);
        return paint;
    }

    private static Paint buildStrokePaint(float width) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(STROKE);
        return paint;
    }
}