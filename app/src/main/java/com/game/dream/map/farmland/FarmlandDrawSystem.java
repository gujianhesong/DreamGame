package com.game.dream.map.farmland;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 农田作物叠绘：每块田 8×4 或 4×8 栽植格，格内一株大作物
 */
public class FarmlandDrawSystem {

    private static final float VIEW_PAD = 80f;
    private static final float FIELD_INSET = 4f;
    private static final float GRID_LINE_ALPHA = 45;

    private static FarmlandDrawSystem instance = new FarmlandDrawSystem();

    public static FarmlandDrawSystem getInstance() {
        return instance;
    }

    private final List<FarmlandInstance> fields = new ArrayList<>();

    private FarmlandDrawSystem() {
    }

    public void init(List<FarmlandInstance> instances) {
        fields.clear();
        if (instances != null) {
            fields.addAll(instances);
        }
    }

    public void clear() {
        fields.clear();
    }

    public boolean hasFields() {
        return !fields.isEmpty();
    }

    public List<FarmlandInstance> getFields() {
        return Collections.unmodifiableList(fields);
    }

    public void draw(Canvas canvas, float cameraX, float cameraY, int screenW, int screenH) {
        if (fields.isEmpty()) {
            return;
        }
        int offX = (int) -cameraX;
        int offY = (int) -cameraY;
        float vl = cameraX - VIEW_PAD;
        float vt = cameraY - VIEW_PAD;
        float vr = cameraX + screenW + VIEW_PAD;
        float vb = cameraY + screenH + VIEW_PAD;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (FarmlandInstance field : fields) {
            if (!field.intersectsView(vl, vt, vr, vb, 0)) {
                continue;
            }
            drawOneField(canvas, paint, field, offX, offY);
        }
    }

    private void drawOneField(Canvas canvas, Paint paint, FarmlandInstance field, int offX, int offY) {
        float l = field.worldLeft + offX;
        float t = field.worldTop + offY;
        float r = field.worldRight + offX;
        float b = field.worldBottom + offY;

        float il = l + FIELD_INSET;
        float it = t + FIELD_INSET;
        float ir = r - FIELD_INSET;
        float ib = b - FIELD_INSET;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(201, 164, 100));
        canvas.drawRect(il, it, ir, ib, paint);
        paint.setColor(Color.argb(90, 168, 130, 72));
        canvas.drawRect(l, t, r, b, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.argb(130, 130, 100, 55));
        canvas.drawRect(l, t, r, b, paint);

        int cols = field.gridCols;
        int rows = field.gridRows;
        float cellW = (ir - il) / cols;
        float cellH = (ib - it) / rows;
        float plantSize = Math.min(cellW, cellH) * 0.92f;

        paint.setStrokeWidth(1f);
        paint.setColor(Color.argb(GRID_LINE_ALPHA, 145, 115, 68));
        for (int c = 1; c < cols; c++) {
            float x = il + c * cellW;
            canvas.drawLine(x, it, x, ib, paint);
        }
        for (int row = 1; row < rows; row++) {
            float y = it + row * cellH;
            canvas.drawLine(il, y, ir, y, paint);
        }

        Random cellRng = new Random(field.seed * 31L + field.crop.ordinal() * 97L);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                float cx = il + (col + 0.5f) * cellW;
                float groundY = it + (row + 1) * cellH - cellH * 0.1f;
                float jitterX = (cellRng.nextFloat() - 0.5f) * cellW * 0.06f;
                drawOnePlant(canvas, paint, field.crop, cx + jitterX, groundY, plantSize);
            }
        }
    }

    /** @param groundY 株脚所落地的 y（侧视，向上为减 y） */
    private void drawOnePlant(Canvas canvas, Paint paint, CropKind crop, float cx, float groundY, float size) {
        switch (crop) {
            case RICE:
                drawRicePlant(canvas, paint, cx, groundY, size);
                break;
            case RADISH:
                drawRadishPlant(canvas, paint, cx, groundY, size);
                break;
            case CABBAGE:
                drawCabbageSide(canvas, paint, cx, groundY, size,
                        Color.rgb(48, 125, 48), Color.rgb(78, 160, 72));
                break;
            case TOMATO:
                drawTomatoPlant(canvas, paint, cx, groundY, size);
                break;
            case CORN:
                drawCornPlant(canvas, paint, cx, groundY, size);
                break;
            case EGGPLANT:
                drawEggplantPlant(canvas, paint, cx, groundY, size);
                break;
            case PEPPER:
                drawPepperPlant(canvas, paint, cx, groundY, size);
                break;
            case CUCUMBER:
                drawCucumberPlant(canvas, paint, cx, groundY, size);
                break;
            default:
                break;
        }
    }

    /** 侧视：禾秆直立，稻穗下垂 */
    private void drawRicePlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        float h = size * 0.95f;
        float topY = groundY - h;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(90, 130, 105, 65));
        canvas.drawOval(cx - size * 0.35f, groundY - size * 0.08f, cx + size * 0.35f, groundY + size * 0.06f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, size * 0.09f));
        paint.setColor(Color.rgb(42, 120, 48));
        float[] stalkX = {cx, cx - size * 0.14f, cx + size * 0.12f};
        for (float sx : stalkX) {
            canvas.drawLine(sx, groundY, sx + (sx - cx) * 0.08f, topY + h * 0.12f, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.5f, size * 0.06f));
        paint.setColor(Color.rgb(168, 188, 75));
        float headY = topY + h * 0.05f;
        canvas.drawLine(cx - size * 0.2f, headY, cx + size * 0.22f, headY - size * 0.08f, paint);
        canvas.drawLine(cx + size * 0.22f, headY - size * 0.08f, cx + size * 0.28f, headY + size * 0.12f, paint);
        canvas.drawLine(cx - size * 0.2f, headY, cx - size * 0.26f, headY + size * 0.1f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(175, 195, 78));
        canvas.drawOval(cx - size * 0.18f, headY - size * 0.1f, cx + size * 0.2f, headY + size * 0.14f, paint);
    }

    /** 侧视：萝卜半截埋土，叶丛上挺 */
    private void drawRadishPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        float rootR = size * 0.28f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(225, 75, 88));
        canvas.drawOval(cx - rootR * 0.85f, groundY - rootR * 1.1f, cx + rootR * 0.9f, groundY + rootR * 0.35f, paint);
        paint.setColor(Color.rgb(255, 125, 135));
        canvas.drawOval(cx - rootR * 0.45f, groundY - rootR * 0.85f, cx + rootR * 0.25f, groundY - rootR * 0.15f, paint);

        paint.setColor(Color.rgb(58, 132, 52));
        paint.setStrokeWidth(Math.max(1.8f, size * 0.07f));
        paint.setStyle(Paint.Style.STROKE);
        float leafBase = groundY - rootR * 0.95f;
        canvas.drawLine(cx, leafBase, cx - size * 0.22f, leafBase - size * 0.45f, paint);
        canvas.drawLine(cx, leafBase, cx + size * 0.08f, leafBase - size * 0.5f, paint);
        canvas.drawLine(cx, leafBase, cx + size * 0.2f, leafBase - size * 0.38f, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawOval(cx - size * 0.28f, leafBase - size * 0.52f, cx - size * 0.08f, leafBase - size * 0.32f, paint);
        canvas.drawOval(cx + size * 0.02f, leafBase - size * 0.55f, cx + size * 0.24f, leafBase - size * 0.34f, paint);
    }

    /** 侧视：卷心菜由下到上叠层弧面 */
    private void drawCabbageSide(Canvas canvas, Paint paint, float cx, float groundY, float size,
                                 int dark, int light) {
        paint.setStyle(Paint.Style.FILL);
        int layers = 4;
        for (int i = 0; i < layers; i++) {
            float layerH = size * 0.22f;
            float layerW = size * (0.55f - i * 0.12f);
            float bottom = groundY - i * layerH * 0.82f;
            float top = bottom - layerH;
            paint.setColor(i % 2 == 0 ? dark : light);
            RectF oval = new RectF(cx - layerW, top, cx + layerW * 0.95f, bottom);
            canvas.drawOval(oval, paint);
        }
        paint.setColor(Color.argb(150, 35, 80, 38));
        canvas.drawRect(cx - size * 0.08f, groundY - size * 0.08f, cx + size * 0.08f, groundY, paint);
    }

    /** 侧视：番茄矮秧挂红果 */
    private void drawTomatoPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, size * 0.08f));
        paint.setColor(Color.rgb(48, 118, 50));
        float top = groundY - size * 0.72f;
        canvas.drawLine(cx, groundY, cx - size * 0.04f, top, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(62, 142, 58));
        canvas.drawOval(cx - size * 0.22f, top - size * 0.08f, cx + size * 0.18f, top + size * 0.14f, paint);
        canvas.drawOval(cx + size * 0.05f, top - size * 0.22f, cx + size * 0.28f, top, paint);

        paint.setColor(Color.rgb(218, 52, 48));
        canvas.drawCircle(cx - size * 0.12f, groundY - size * 0.38f, size * 0.14f, paint);
        canvas.drawCircle(cx + size * 0.14f, groundY - size * 0.48f, size * 0.12f, paint);
        paint.setColor(Color.rgb(235, 85, 72));
        canvas.drawCircle(cx + size * 0.02f, groundY - size * 0.55f, size * 0.11f, paint);
        paint.setColor(Color.rgb(55, 130, 52));
        canvas.drawCircle(cx + size * 0.02f, groundY - size * 0.58f, size * 0.04f, paint);
    }

    /** 侧视：玉米高秆结穗 */
    private void drawCornPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        float h = size * 0.98f;
        float top = groundY - h;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2.2f, size * 0.1f));
        paint.setColor(Color.rgb(52, 128, 48));
        canvas.drawLine(cx, groundY, cx, top + size * 0.08f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(88, 168, 62));
        canvas.drawOval(cx - size * 0.14f, top, cx + size * 0.1f, top + size * 0.16f, paint);

        float cobY = groundY - h * 0.48f;
        paint.setColor(Color.rgb(228, 200, 88));
        canvas.drawRect(cx - size * 0.06f, cobY - size * 0.22f, cx + size * 0.1f, cobY + size * 0.22f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(Color.rgb(185, 155, 70));
        for (int i = 0; i < 4; i++) {
            float ry = cobY - size * 0.14f + i * size * 0.09f;
            canvas.drawLine(cx + size * 0.1f, ry, cx + size * 0.1f, ry + size * 0.05f, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(Color.rgb(175, 195, 75));
        canvas.drawLine(cx - size * 0.2f, top + size * 0.12f, cx + size * 0.22f, top, paint);
        canvas.drawLine(cx, top + size * 0.08f, cx + size * 0.18f, top - size * 0.06f, paint);
    }

    /** 侧视：茄子紫果下垂 */
    private void drawEggplantPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, size * 0.08f));
        paint.setColor(Color.rgb(50, 115, 48));
        float branch = groundY - size * 0.35f;
        canvas.drawLine(cx, groundY, cx, branch, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(68, 138, 58));
        canvas.drawOval(cx - size * 0.2f, groundY - size * 0.72f, cx + size * 0.15f, branch, paint);

        float fruitTop = branch + size * 0.02f;
        paint.setColor(Color.rgb(72, 38, 118));
        canvas.drawOval(cx - size * 0.14f, fruitTop - size * 0.42f, cx + size * 0.16f, fruitTop + size * 0.08f, paint);
        paint.setColor(Color.rgb(98, 52, 148));
        canvas.drawOval(cx - size * 0.1f, fruitTop - size * 0.38f, cx + size * 0.12f, fruitTop + size * 0.04f, paint);
        paint.setColor(Color.rgb(58, 125, 52));
        canvas.drawRect(cx - size * 0.04f, fruitTop - size * 0.44f, cx + size * 0.06f, fruitTop - size * 0.36f, paint);
    }

    /** 侧视：辣椒红果成串 */
    private void drawPepperPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.8f, size * 0.07f));
        paint.setColor(Color.rgb(46, 112, 46));
        canvas.drawLine(cx, groundY, cx, groundY - size * 0.55f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(64, 135, 56));
        canvas.drawOval(cx - size * 0.18f, groundY - size * 0.68f, cx + size * 0.12f, groundY - size * 0.48f, paint);

        drawPepperFruit(canvas, paint, cx - size * 0.12f, groundY - size * 0.42f, size * 0.2f, true);
        drawPepperFruit(canvas, paint, cx + size * 0.1f, groundY - size * 0.52f, size * 0.18f, true);
        drawPepperFruit(canvas, paint, cx + size * 0.02f, groundY - size * 0.35f, size * 0.16f, false);
    }

    private void drawPepperFruit(Canvas canvas, Paint paint, float cx, float cy, float len, boolean red) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(red ? Color.rgb(210, 45, 40) : Color.rgb(58, 138, 52));
        canvas.drawOval(cx - len * 0.35f, cy - len, cx + len * 0.35f, cy + len * 0.15f, paint);
        paint.setColor(Color.rgb(48, 120, 48));
        canvas.drawRect(cx - len * 0.1f, cy - len * 1.05f, cx + len * 0.05f, cy - len * 0.88f, paint);
    }

    /** 侧视：黄瓜长条绿果 */
    private void drawCucumberPlant(Canvas canvas, Paint paint, float cx, float groundY, float size) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.8f, size * 0.07f));
        paint.setColor(Color.rgb(48, 118, 48));
        canvas.drawLine(cx, groundY, cx - size * 0.08f, groundY - size * 0.62f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(70, 150, 62));
        canvas.drawOval(cx - size * 0.24f, groundY - size * 0.78f, cx + size * 0.08f, groundY - size * 0.55f, paint);

        float fruitY = groundY - size * 0.32f;
        paint.setColor(Color.rgb(52, 128, 55));
        canvas.drawOval(cx - size * 0.28f, fruitY - size * 0.14f, cx + size * 0.12f, fruitY + size * 0.38f, paint);
        paint.setColor(Color.rgb(72, 158, 72));
        canvas.drawOval(cx - size * 0.24f, fruitY - size * 0.1f, cx + size * 0.08f, fruitY + size * 0.34f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(Color.argb(120, 40, 95, 42));
        for (int i = 0; i < 5; i++) {
            float ty = fruitY + i * size * 0.07f;
            canvas.drawLine(cx - size * 0.2f, ty, cx + size * 0.04f, ty + size * 0.03f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }
}