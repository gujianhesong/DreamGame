package com.game.dream.map.pond;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.Random;

/**
 * 观赏鱼：仅在池塘内游动，不参与战斗
 */
public class PondFish {

    private static final float MIN_SPEED = 22f;
    private static final float MAX_SPEED = 48f;
    private static final float ARRIVE_DIST = 14f;

    private final int color;
    private final float bodyLen;
    private final float cruiseSpeed;
    private float x;
    private float y;
    private float targetX;
    private float targetY;
    private float vx;
    private float vy;
    private float animPhase;
    private final PondInstance pond;
    private final Random rng;
    private final float minHopDistSq;

    public PondFish(PondInstance pond, float startX, float startY, int color, long fishSeed) {
        this.pond = pond;
        this.x = startX;
        this.y = startY;
        this.color = color;
        this.rng = new Random(fishSeed);
        this.bodyLen = 30f + rng.nextFloat() * 18f;
        this.cruiseSpeed = MIN_SPEED + rng.nextFloat() * (MAX_SPEED - MIN_SPEED);
        float minHop = Math.max(48f, pond.getMinSwimSpan() * 0.14f);
        this.minHopDistSq = minHop * minHop;
        pickNewTarget();
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public void update(long deltaMs) {
        if (deltaMs <= 0) {
            return;
        }
        float dt = deltaMs / 1000f;
        animPhase += dt * 5.5f;

        float dx = targetX - x;
        float dy = targetY - y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        if (dist < ARRIVE_DIST || rng.nextFloat() < 0.0018f * deltaMs) {
            pickNewTarget();
            dx = targetX - x;
            dy = targetY - y;
            dist = (float) Math.sqrt(dx * dx + dy * dy);
        }
        if (dist > 0.5f) {
            float speed = cruiseSpeed * (0.85f + rng.nextFloat() * 0.3f);
            vx = (dx / dist) * speed;
            vy = (dy / dist) * speed;
        }

        float nx = x + vx * dt;
        float ny = y + vy * dt;
        if (!pond.contains(nx, ny, PondInstance.SWIM_MARGIN * 0.97f)) {
            pickNewTarget();
        } else {
            x = nx;
            y = ny;
        }
    }

    private void pickNewTarget() {
        float[] pt = new float[2];
        for (int attempt = 0; attempt < 24; attempt++) {
            boolean explore = rng.nextFloat() < 0.55f;
            if (explore) {
                pond.sampleInSwimArea(rng, 0.28f, PondInstance.SWIM_MARGIN, pt);
            } else {
                pond.sampleInSwimArea(rng, 0f, PondInstance.SWIM_MARGIN, pt);
            }
            float dx = pt[0] - x;
            float dy = pt[1] - y;
            if (dx * dx + dy * dy >= minHopDistSq) {
                targetX = pt[0];
                targetY = pt[1];
                return;
            }
        }
        pond.sampleInSwimArea(rng, 0.15f, PondInstance.SWIM_MARGIN, pt);
        targetX = pt[0];
        targetY = pt[1];
    }

    public void draw(Canvas canvas, int offsetX, int offsetY) {
        float screenX = x + offsetX;
        float screenY = y + offsetY;

        float angle = (float) Math.atan2(vy, vx);
        if (Math.abs(vx) < 0.01f && Math.abs(vy) < 0.01f) {
            angle = 0f;
        }

        canvas.save();
        canvas.translate(screenX, screenY);
        canvas.rotate((float) Math.toDegrees(angle));

        float wiggle = (float) Math.sin(animPhase) * 4f;
        float scale = bodyLen / 36f;

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(color);
        bodyPaint.setStyle(Paint.Style.FILL);

        Paint finPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        finPaint.setColor(darken(color, 0.75f));
        finPaint.setStyle(Paint.Style.FILL);
        finPaint.setAlpha(200);

        float halfLen = bodyLen * 0.5f;
        float halfH = bodyLen * 0.24f;
        canvas.drawOval(-halfLen, -halfH + wiggle * 0.15f, halfLen, halfH + wiggle * 0.15f, bodyPaint);

        Path tail = new Path();
        float tailLen = 14f * scale + wiggle;
        tail.moveTo(-halfLen - 2f, 0f);
        tail.lineTo(-halfLen - tailLen, -halfH * 1.1f);
        tail.lineTo(-halfLen - tailLen, halfH * 1.1f);
        tail.close();
        canvas.drawPath(tail, finPaint);

        Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        eyePaint.setColor(Color.WHITE);
        float eyeR = 3.6f * scale;
        canvas.drawCircle(halfLen * 0.45f, -halfH * 0.28f, eyeR, eyePaint);
        eyePaint.setColor(Color.BLACK);
        canvas.drawCircle(halfLen * 0.48f, -halfH * 0.28f, eyeR * 0.45f, eyePaint);

        canvas.restore();
    }

    private static int darken(int color, float factor) {
        int a = Color.alpha(color);
        int r = (int) (Color.red(color) * factor);
        int g = (int) (Color.green(color) * factor);
        int b = (int) (Color.blue(color) * factor);
        return Color.argb(a, r, g, b);
    }
}