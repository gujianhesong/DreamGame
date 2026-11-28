package com.game.dream.map.pond;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 单个池塘实例：水域形状 + 观赏鱼
 */
public class PondInstance {

    public static final float SWIM_MARGIN = 0.93f;

    public final PondShapeType shapeType;
    public final float centerX;
    public final float centerY;
    public final float radiusA;
    public final float radiusB;
    public final float angle;
    public final float cornerFrac;

    private final List<PondFish> fish = new ArrayList<>();

    public PondInstance(PondShapeType shapeType, float centerX, float centerY,
                        float radiusA, float radiusB, float angle, float cornerFrac) {
        this.shapeType = shapeType;
        this.centerX = centerX;
        this.centerY = centerY;
        this.radiusA = radiusA;
        this.radiusB = radiusB;
        this.angle = angle;
        this.cornerFrac = cornerFrac;
    }

    public List<PondFish> getFish() {
        return fish;
    }

    void addFish(PondFish f) {
        fish.add(f);
    }

    public boolean contains(float x, float y) {
        return contains(x, y, 1.0f);
    }

    public boolean contains(float x, float y, float marginScale) {
        float[] local = PondShapeUtil.worldToLocal(x, y, centerX, centerY, angle);
        float hw = radiusA * marginScale;
        float hh = radiusB * marginScale;
        if (shapeType == PondShapeType.CIRCLE) {
            float r = Math.max(hw, hh);
            hw = hh = r;
        }
        return PondShapeUtil.containsLocal(shapeType, local[0], local[1], hw, hh, cornerFrac);
    }

    public float randomPointInside(Random rng, float[] outXY) {
        sampleInSwimArea(rng, 0f, SWIM_MARGIN, outXY);
        return 1f;
    }

    public void sampleInSwimArea(Random rng, float minRadialFrac, float maxRadialFrac, float[] outXY) {
        float maxR = Math.min(SWIM_MARGIN, Math.max(maxRadialFrac, minRadialFrac));
        float minR = Math.max(0f, Math.min(minRadialFrac, maxR));
        for (int attempt = 0; attempt < 80; attempt++) {
            float lx = (rng.nextFloat() * 2f - 1f) * radiusA * maxR;
            float ly = (rng.nextFloat() * 2f - 1f) * radiusB * maxR;
            if (shapeType == PondShapeType.CIRCLE) {
                float r = Math.max(radiusA, radiusB) * maxR;
                lx = (rng.nextFloat() * 2f - 1f) * r;
                ly = (rng.nextFloat() * 2f - 1f) * r;
            }
            float hw = radiusA * maxR;
            float hh = radiusB * maxR;
            if (shapeType == PondShapeType.CIRCLE) {
                float r = Math.max(hw, hh);
                hw = hh = r;
            }
            if (!PondShapeUtil.containsLocal(shapeType, lx, ly, hw, hh, cornerFrac)) {
                continue;
            }
            if (minR > 0.01f) {
                float rx = lx / Math.max(radiusA, 1f);
                float ry = ly / Math.max(radiusB, 1f);
                float radial = (float) Math.sqrt(rx * rx + ry * ry);
                if (radial < minR) {
                    continue;
                }
            }
            PondShapeUtil.localToWorld(lx, ly, centerX, centerY, angle, outXY);
            return;
        }
        PondShapeUtil.localToWorld(0, 0, centerX, centerY, angle, outXY);
    }

    /** @deprecated 使用 {@link #sampleInSwimArea} */
    public void sampleInEllipse(Random rng, float minR, float maxR, float[] outXY) {
        sampleInSwimArea(rng, minR, maxR, outXY);
    }

    public void sampleSpawnPoint(Random rng, int slotIndex, int slotCount, float[] outXY) {
        float sector = (float) (Math.PI * 2 / Math.max(1, slotCount));
        float theta = sector * slotIndex + rng.nextFloat() * sector * 0.85f;
        float dist = 0.35f + rng.nextFloat() * 0.55f;
        float lx;
        float ly;
        if (shapeType == PondShapeType.CIRCLE) {
            float r = Math.max(radiusA, radiusB) * SWIM_MARGIN * dist;
            lx = (float) Math.cos(theta) * r;
            ly = (float) Math.sin(theta) * r;
        } else {
            lx = (float) Math.cos(theta) * radiusA * SWIM_MARGIN * dist;
            ly = (float) Math.sin(theta) * radiusB * SWIM_MARGIN * dist;
        }
        if (!PondShapeUtil.containsLocal(shapeType, lx, ly,
                radiusA * SWIM_MARGIN, radiusB * SWIM_MARGIN, cornerFrac)) {
            sampleInSwimArea(rng, 0.2f, SWIM_MARGIN, outXY);
        } else {
            PondShapeUtil.localToWorld(lx, ly, centerX, centerY, angle, outXY);
        }
    }

    public float getMinSwimSpan() {
        return Math.min(radiusA, radiusB) * SWIM_MARGIN * 2f;
    }

    public float getBoundRadius() {
        return PondShapeUtil.boundRadius(shapeType, radiusA, radiusB);
    }
}