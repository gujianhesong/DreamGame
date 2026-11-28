package com.game.dream.map.pond;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Path;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 观赏鱼更新与绘制（按地图生命周期管理）
 */
public class PondFishSystem {

    private static final float SURFACE_OUTSET = 18f;
    private static final float SHORE_RING_OUTSET = 26f;

    private static PondFishSystem instance = new PondFishSystem();

    public static PondFishSystem getInstance() {
        return instance;
    }

    private final List<PondInstance> ponds = new ArrayList<>();

    private PondFishSystem() {
    }

    public void init(List<PondInstance> instances) {
        ponds.clear();
        if (instances != null) {
            ponds.addAll(instances);
        }
    }

    public void clear() {
        ponds.clear();
    }

    public boolean hasPonds() {
        return !ponds.isEmpty();
    }

    public List<PondInstance> getPonds() {
        return Collections.unmodifiableList(ponds);
    }

    /** 脚底在观赏池水域内（与地形 SCENIC_POND 形状一致，弥补未盖章的缝） */
    public boolean isInsideWaterBody(float worldX, float worldY) {
        if (ponds.isEmpty()) {
            return false;
        }
        for (PondInstance pond : ponds) {
            if (pond.contains(worldX, worldY, 1.0f)) {
                return true;
            }
        }
        return false;
    }

    public void update(long deltaMs) {
        if (ponds.isEmpty()) {
            return;
        }
        for (PondInstance pond : ponds) {
            for (PondFish fish : pond.getFish()) {
                fish.update(deltaMs);
            }
        }
    }

    /**
     * 抗锯齿平滑水面（盖在瓦片地形之上，消除马赛克感与亮蓝色）
     */
    public void drawWaterSurfaces(Canvas canvas, float cameraX, float cameraY, int screenW, int screenH) {
        if (ponds.isEmpty()) {
            return;
        }
        int offX = (int) -cameraX;
        int offY = (int) -cameraY;
        float pad = 160f;
        float left = cameraX - pad;
        float top = cameraY - pad;
        float right = cameraX + screenW + pad;
        float bottom = cameraY + screenH + pad;
        long now = System.currentTimeMillis();

        for (PondInstance pond : ponds) {
            float pr = pond.getBoundRadius() + SHORE_RING_OUTSET;
            if (pond.centerX + pr < left || pond.centerX - pr > right
                    || pond.centerY + pr < top || pond.centerY - pr > bottom) {
                continue;
            }
            drawOnePondSurface(canvas, pond, offX, offY, now);
        }
    }

    private void drawOnePondSurface(Canvas canvas, PondInstance pond, int offX, int offY, long timeMs) {
        float cx = pond.centerX + offX;
        float cy = pond.centerY + offY;
        float hw = pond.radiusA + SURFACE_OUTSET;
        float hh = pond.radiusB + SURFACE_OUTSET;
        if (pond.shapeType == PondShapeType.CIRCLE) {
            float r = Math.max(hw, hh);
            hw = hh = r;
        }
        float angleDeg = (float) Math.toDegrees(pond.angle);

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(angleDeg);

        float shoreHw = hw + SHORE_RING_OUTSET;
        float shoreHh = hh + SHORE_RING_OUTSET;
        if (pond.shapeType == PondShapeType.CIRCLE) {
            float r = Math.max(shoreHw, shoreHh);
            shoreHw = shoreHh = r;
        }

        Paint shore = new Paint(Paint.ANTI_ALIAS_FLAG);
        shore.setStyle(Paint.Style.FILL);
        shore.setColor(Color.argb(65, 68, 105, 58));
        PondShapeUtil.drawLocalShape(canvas, pond.shapeType, shoreHw, shoreHh, pond.cornerFrac, shore);

        Path waterPath = new Path();
        PondShapeUtil.buildLocalPath(waterPath, pond.shapeType, hw, hh, pond.cornerFrac);

        int clipSave = canvas.save();
        canvas.clipPath(waterPath);

        Paint water = new Paint(Paint.ANTI_ALIAS_FLAG);
        float gradR = Math.max(hw, hh) * 1.08f;
        RadialGradient gradient = new RadialGradient(
                0, 0, gradR,
                new int[]{
                        Color.rgb(78, 118, 96),
                        Color.rgb(58, 96, 78),
                        Color.rgb(42, 72, 58)
                },
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP);
        water.setShader(gradient);
        canvas.drawPaint(water);
        canvas.restoreToCount(clipSave);

        Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
        highlight.setStyle(Paint.Style.FILL);
        highlight.setColor(Color.argb(45, 165, 195, 145));
        float hx = hw * 0.1f;
        float hy = -hh * 0.32f;
        Path hl = new Path();
        PondShapeUtil.buildLocalPath(hl, pond.shapeType, hw * 0.35f, hh * 0.28f, pond.cornerFrac * 0.8f);
        canvas.save();
        canvas.translate(hx, hy);
        canvas.drawPath(hl, highlight);
        canvas.restore();

        Paint ripple = new Paint(Paint.ANTI_ALIAS_FLAG);
        ripple.setStyle(Paint.Style.STROKE);
        ripple.setStrokeWidth(1.2f);
        float phase = (timeMs % 4000L) / 4000f;
        for (int i = 0; i < 3; i++) {
            float t = (phase + i * 0.33f) % 1f;
            float shrink = 1f - t * 0.35f;
            int alpha = (int) ((1f - t) * 55);
            ripple.setColor(Color.argb(alpha, 120, 160, 130));
            Path ring = new Path();
            PondShapeUtil.buildLocalPath(ring, pond.shapeType, hw * shrink * 0.55f, hh * shrink * 0.55f,
                    pond.cornerFrac);
            canvas.drawPath(ring, ripple);
        }

        canvas.restore();
    }

    public void drawFish(Canvas canvas, float cameraX, float cameraY, int screenW, int screenH) {
        if (ponds.isEmpty()) {
            return;
        }
        int offX = (int) -cameraX;
        int offY = (int) -cameraY;
        float pad = 120f;
        float left = cameraX - pad;
        float top = cameraY - pad;
        float right = cameraX + screenW + pad;
        float bottom = cameraY + screenH + pad;

        for (PondInstance pond : ponds) {
            float pr = pond.getBoundRadius();
            if (pond.centerX + pr < left || pond.centerX - pr > right
                    || pond.centerY + pr < top || pond.centerY - pr > bottom) {
                continue;
            }
            for (PondFish fish : pond.getFish()) {
                float fx = fish.getX();
                float fy = fish.getY();
                if (fx < left || fx > right || fy < top || fy > bottom) {
                    continue;
                }
                fish.draw(canvas, offX, offY);
            }
        }
    }

    /** @deprecated 请分别调用 {@link #drawWaterSurfaces} 与 {@link #drawFish} */
    public void draw(Canvas canvas, float cameraX, float cameraY, int screenW, int screenH) {
        drawWaterSurfaces(canvas, cameraX, cameraY, screenW, screenH);
        drawFish(canvas, cameraX, cameraY, screenW, screenH);
    }
}