package com.game.dream.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

import com.game.dream.GameEngine;
import com.game.dream.enemy.LonelySpirit;
import com.game.dream.enemy.SavageWraith;
import com.game.dream.system.GhostPathTrialSystem;
import com.game.dream.utils.TouchUtil;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 幽魂道试炼：横向卷轴 + 重力跳跃，障碍为静止孤魂/野鬼。
 */
public class GhostPathTrialOverlay {

    private static final float PLAYER_X_RATIO = 0.22f;
    private static final float PLAYER_R = 22f;
    private static final float GRAVITY = 1180f;
    private static final float JUMP_VY = -520f;
    private static final float MAX_VY = 720f;
    private static final long INVULN_MS = 1300;
    private static final float OBSTACLE_W = 72f;
    private static final float MIN_GAP = 168f;
    private static final float MAX_GAP = 248f;
    private static final float LEFT_ZONE_RATIO = 0.26f;

    private enum SpiritKind { LONELY, WRAITH }

    private static final class Obstacle {
        float x;
        float gapCenterY;
        float gapHalf;
        SpiritKind topKind;
        SpiritKind bottomKind;
        boolean hitConsumed;
    }

    private boolean visible;
    private int screenW;
    private int screenH;

    private final Rect closeButton = new Rect();
    private final Rect jumpButton = new Rect();
    private final Rect playBounds = new Rect();

    private float playerY;
    private float playerVy;
    private int hearts;
    private long invulnUntil;
    private float scrollSpeed;
    private float scrollAccum;
    private long lastUpdateMs;

    private boolean ended;
    private boolean cleared;
    private boolean showSettlement;
    private String settlementLine;

    private final List<Obstacle> obstacles = new ArrayList<>();
    private final Random random = new Random();

    private final LonelySpirit lonelySprite = new LonelySpirit(0, 0);
    private final SavageWraith wraithSprite = new SavageWraith(0, 0);

    public void setScreenSize(int w, int h) {
        screenW = w;
        screenH = h;
        layoutUi();
        if (visible) {
            resetPlayerY();
        }
    }

    private void layoutUi() {
        int pad = 14;
        int closeSz = 44;
        closeButton.set(screenW - pad - closeSz, pad, screenW - pad, pad + closeSz);
        int top = 72;
        int bottom = screenH - 36;
        playBounds.set((int) (screenW * 0.22f) + 8, top, screenW - 8, bottom);
        jumpButton.set(8, top, (int) (screenW * LEFT_ZONE_RATIO), bottom);
    }

    private float playerX() {
        return screenW * PLAYER_X_RATIO;
    }

    private void resetPlayerY() {
        playerY = playBounds.centerY();
    }

    public void show() {
        visible = true;
        ended = false;
        cleared = false;
        showSettlement = false;
        hearts = GhostPathTrialSystem.MAX_HEARTS;
        scrollSpeed = GhostPathTrialSystem.getInstance().getSessionScrollSpeed();
        scrollAccum = 0f;
        playerVy = 0f;
        obstacles.clear();
        invulnUntil = 0;
        lastUpdateMs = System.currentTimeMillis();
        layoutUi();
        resetPlayerY();
        lonelySprite.petMoveTowards(playerX() + 200, playerY, 0f);
        wraithSprite.petMoveTowards(playerX() + 200, playerY, 0f);
        spawnInitialObstacles();
    }

    private void spawnInitialObstacles() {
        float x = screenW + OBSTACLE_W * 0.5f;
        for (int i = 0; i < 4; i++) {
            spawnObstacleAt(x);
            x += 280 + random.nextInt(80);
        }
    }

    public void hide() {
        visible = false;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isPlaying() {
        return visible && !ended && !showSettlement;
    }

    public void update() {
        if (!visible || showSettlement) {
            return;
        }
        if (ended) {
            return;
        }
        long now = System.currentTimeMillis();
        if (lastUpdateMs == 0) {
            lastUpdateMs = now;
        }
        long deltaMs = Math.min(48L, now - lastUpdateMs);
        lastUpdateMs = now;
        float dt = deltaMs / 1000f;

        float dx = scrollSpeed * dt;
        scrollAccum += dx;

        playerVy = Math.min(MAX_VY, playerVy + GRAVITY * dt);
        playerY += playerVy * dt;

        float px = playerX();
        float floor = playBounds.bottom - PLAYER_R - 4;
        float ceil = playBounds.top + PLAYER_R + 4;
        if (playerY > floor) {
            playerY = floor;
            playerVy = 0f;
        }
        if (playerY < ceil) {
            playerY = ceil;
            playerVy = 0f;
        }

        Iterator<Obstacle> it = obstacles.iterator();
        while (it.hasNext()) {
            Obstacle o = it.next();
            o.x -= dx;
            if (o.x < -OBSTACLE_W * 2) {
                it.remove();
            }
        }

        float maxX = -OBSTACLE_W;
        for (Obstacle o : obstacles) {
            maxX = Math.max(maxX, o.x);
        }
        while (maxX < screenW + 300f) {
            maxX += 260 + random.nextInt(110);
            spawnObstacleAt(maxX);
        }

        if (now >= invulnUntil) {
            resolveHits();
            resolveBoundsHits();
        }

        if (scrollAccum >= GhostPathTrialSystem.CLEAR_SCROLL_DISTANCE) {
            finishRun(true);
        } else if (hearts <= 0) {
            finishRun(false);
        }
    }

    private void spawnObstacleAt(float centerX) {
        Obstacle o = new Obstacle();
        o.x = centerX;
        float gapHalf = (MIN_GAP + random.nextFloat() * (MAX_GAP - MIN_GAP)) * 0.5f;
        o.gapHalf = gapHalf;
        float margin = gapHalf + 90;
        float minY = playBounds.top + margin;
        float maxY = playBounds.bottom - margin;
        o.gapCenterY = minY + random.nextFloat() * Math.max(40f, maxY - minY);
        o.topKind = random.nextBoolean() ? SpiritKind.LONELY : SpiritKind.WRAITH;
        o.bottomKind = o.topKind == SpiritKind.LONELY ? SpiritKind.WRAITH : SpiritKind.LONELY;
        o.hitConsumed = false;
        obstacles.add(o);
    }

    private void resolveBoundsHits() {
        if (playerY - PLAYER_R <= playBounds.top + 2
                || playerY + PLAYER_R >= playBounds.bottom - 2) {
            takeHeartHit();
        }
    }

    private void resolveHits() {
        float px = playerX();
        float py = playerY;
        for (Obstacle o : obstacles) {
            if (hitObstacle(px, py, o)) {
                takeHeartHit();
                break;
            }
        }
    }

    private boolean hitObstacle(float px, float py, Obstacle o) {
        float halfW = OBSTACLE_W * 0.5f;
        float left = o.x - halfW;
        float right = o.x + halfW;
        float gapTop = o.gapCenterY - o.gapHalf;
        float gapBot = o.gapCenterY + o.gapHalf;

        if (px + PLAYER_R < left || px - PLAYER_R > right) {
            return false;
        }

        boolean hitTop = py - PLAYER_R < gapTop;
        boolean hitBottom = py + PLAYER_R > gapBot;
        return hitTop || hitBottom;
    }

    private void takeHeartHit() {
        hearts--;
        invulnUntil = System.currentTimeMillis() + INVULN_MS;
        GameEngine.getInstance().showCenterToast("碰撞！-1 心", 750);
    }

    public void flap() {
        if (!isPlaying()) {
            return;
        }
        playerVy = JUMP_VY;
    }

    private void finishRun(boolean win) {
        if (ended) {
            return;
        }
        ended = true;
        cleared = win;
        if (win) {
            GhostPathTrialSystem.getInstance().onCleared();
            int tier = GhostPathTrialSystem.getInstance().getSpeedTierForDisplay();
            settlementLine = "幽魂道试炼通关！\n阴司记档：下次试炼疾风 +" + tier + " 档";
            GameEngine.getInstance().showCenterToast("幽魂道试炼通关！", 1200);
        } else {
            settlementLine = "魂飞魄散……试炼未竟。\n心灯尽灭，他日再渡。";
        }
        showSettlement = true;
    }

    public void draw(Canvas canvas) {
        if (!visible) {
            return;
        }
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        int top = playBounds.top;
        int bottom = playBounds.bottom;
        LinearGradient grad = new LinearGradient(
                0, top, 0, bottom,
                new int[]{
                        Color.rgb(35, 18, 48),
                        Color.rgb(22, 28, 42),
                        Color.rgb(12, 14, 22)
                },
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(grad);
        canvas.drawRect(0, 0, screenW, screenH, paint);
        paint.setShader(null);

        drawMist(canvas, paint);
        drawPathGround(canvas, paint);

        for (Obstacle o : obstacles) {
            drawObstacle(canvas, paint, o);
        }

        drawPlayer(canvas, paint);

        drawHud(canvas, paint);
        drawJumpButton(canvas, paint);

        if (showSettlement) {
            drawSettlement(canvas, paint);
        }
    }

    private void drawMist(Canvas canvas, Paint paint) {
        long t = System.currentTimeMillis();
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            float phase = (t * 0.02f + i * 1.3f);
            float y = playBounds.top + (playBounds.height() * (0.15f + i * 0.14f))
                    + (float) Math.sin(phase) * 12f;
            paint.setColor(Color.argb(35, 120, 180, 160));
            canvas.drawRect(0, y, screenW, y + 28f, paint);
        }
    }

    private void drawPathGround(Canvas canvas, Paint paint) {
        paint.setColor(Color.rgb(55, 42, 70));
        canvas.drawRect(0, playBounds.bottom, screenW, screenH, paint);
        paint.setColor(Color.argb(90, 200, 80, 120));
        paint.setStrokeWidth(3f);
        paint.setStyle(Paint.Style.STROKE);
        float y = playBounds.bottom - 2;
        Path path = new Path();
        float off = (scrollAccum * 0.35f) % 80f;
        path.moveTo(-off, y);
        for (float x = -off; x < screenW + 80; x += 80) {
            path.lineTo(x + 40, y - 6);
            path.lineTo(x + 80, y);
        }
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawObstacle(Canvas canvas, Paint paint, Obstacle o) {
        float halfW = OBSTACLE_W * 0.5f;
        float gapTop = o.gapCenterY - o.gapHalf;
        float gapBot = o.gapCenterY + o.gapHalf;

        float topBlockCenterY = (playBounds.top + gapTop) * 0.5f;
        float botBlockCenterY = (gapBot + playBounds.bottom) * 0.5f;

        drawSpirit(canvas, o.topKind, o.x, topBlockCenterY);
        drawSpirit(canvas, o.bottomKind, o.x, botBlockCenterY);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(Color.argb(60, 255, 120, 180));
        canvas.drawRect(o.x - halfW, playBounds.top, o.x + halfW, gapTop, paint);
        canvas.drawRect(o.x - halfW, gapBot, o.x + halfW, playBounds.bottom, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSpirit(Canvas canvas, SpiritKind kind, float sx, float sy) {
        if (kind == SpiritKind.LONELY) {
            lonelySprite.setX(sx);
            lonelySprite.setY(sy);
            lonelySprite.petMoveTowards(sx + 80, sy, 0f);
            lonelySprite.onDraw(canvas, 0, 0);
        } else {
            wraithSprite.setX(sx);
            wraithSprite.setY(sy);
            wraithSprite.petMoveTowards(sx + 80, sy, 0f);
            wraithSprite.onDraw(canvas, 0, 0);
        }
    }

    private void drawPlayer(Canvas canvas, Paint paint) {
        float px = playerX();
        long now = System.currentTimeMillis();
        int alpha = 255;
        if (now < invulnUntil) {
            alpha = ((int) (now / 80)) % 2 == 0 ? 120 : 255;
        }
        paint.setColor(Color.argb(alpha, 180, 230, 255));
        canvas.drawCircle(px, playerY, PLAYER_R, paint);
        paint.setColor(Color.argb(alpha / 2, 100, 200, 255));
        canvas.drawCircle(px, playerY, PLAYER_R + 8, paint);
        paint.setColor(Color.argb(alpha, 40, 60, 80));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        canvas.drawCircle(px, playerY, PLAYER_R, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawHud(Canvas canvas, Paint paint) {
        paint.setColor(Color.argb(200, 30, 20, 40));
        canvas.drawRect(0, 0, screenW, 64, paint);

        paint.setColor(Color.rgb(230, 210, 240));
        paint.setTextSize(fitText(paint, "幽魂道·试炼", screenW - closeButton.width() - 40, 22, 30));
        canvas.drawText("幽魂道·试炼", 16, 42, paint);

        float progress = Math.min(1f, scrollAccum / GhostPathTrialSystem.CLEAR_SCROLL_DISTANCE);
        int barW = (int) (screenW * 0.42f);
        int barLeft = screenW / 2 - barW / 2;
        RectF bar = new RectF(barLeft, 22, barLeft + barW, 38);
        paint.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(bar, 6, 6, paint);
        paint.setColor(Color.rgb(160, 90, 180));
        RectF fill = new RectF(bar.left, bar.top, bar.left + barW * progress, bar.bottom);
        canvas.drawRoundRect(fill, 6, 6, paint);

        for (int i = 0; i < GhostPathTrialSystem.MAX_HEARTS; i++) {
            paint.setColor(i < hearts ? Color.rgb(255, 70, 110) : Color.argb(80, 50, 50, 50));
            float hx = screenW - 100 + i * 28;
            canvas.drawCircle(hx, 32, 10, paint);
        }

        paint.setColor(Color.rgb(180, 160, 200));
        paint.setTextSize(18);
        String tier = "疾风档 " + GhostPathTrialSystem.getInstance().getSpeedTierForDisplay();
        canvas.drawText(tier, bar.right + 12, 38, paint);

        paint.setColor(Color.rgb(200, 200, 210));
        paint.setTextSize(22);
        canvas.drawText("×", closeButton.centerX() - 7, closeButton.centerY() + 8, paint);
    }

    private void drawJumpButton(Canvas canvas, Paint paint) {
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRect(jumpButton, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.argb(180, 120, 200, 160));
        RectF rf = new RectF(jumpButton);
        rf.inset(6, 6);
        canvas.drawRoundRect(rf, 12, 12, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(200, 230, 210));
        paint.setTextSize(fitText(paint, "起飞", jumpButton.width() - 16, 26, 36));
        canvas.drawText("起飞", jumpButton.centerX() - paint.measureText("起飞") / 2f,
                jumpButton.centerY() + 12, paint);
    }

    private void drawSettlement(Canvas canvas, Paint paint) {
        paint.setColor(Color.argb(170, 0, 0, 0));
        canvas.drawRect(0, 0, screenW, screenH, paint);
        int boxW = (int) (screenW * 0.78f);
        int boxH = (int) (screenH * 0.32f);
        int left = (screenW - boxW) / 2;
        int top = (screenH - boxH) / 2;
        paint.setColor(Color.rgb(48, 36, 58));
        RectF box = new RectF(left, top, left + boxW, top + boxH);
        canvas.drawRoundRect(box, 16, 16, paint);

        paint.setColor(Color.rgb(235, 220, 245));
        paint.setTextAlign(Paint.Align.CENTER);
        float ty = top + 56;
        for (String line : settlementLine.split("\n")) {
            paint.setTextSize(fitText(paint, line, boxW - 32, 20, 28));
            canvas.drawText(line, screenW / 2f, ty, paint);
            ty += paint.getTextSize() + 10;
        }
        paint.setTextSize(22);
        canvas.drawText("点按任意处关闭", screenW / 2f, top + boxH - 36, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    public boolean handleTouch(MotionEvent event) {
        if (!visible) {
            return false;
        }
        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN) {
            return true;
        }
        float x = event.getX();
        float y = event.getY();

        if (showSettlement) {
            hide();
            return true;
        }
        if (TouchUtil.checkIsInTouchRectFloat(closeButton, x, y)) {
            hide();
            return true;
        }
        if (TouchUtil.checkIsInTouchRectFloat(jumpButton, x, y) && isPlaying()) {
            flap();
            return true;
        }
        return true;
    }

    private static float fitText(Paint paint, String text, float maxWidth, float min, float max) {
        float size = max;
        paint.setTextSize(size);
        while (size > min && paint.measureText(text) > maxWidth) {
            size -= 1f;
            paint.setTextSize(size);
        }
        return size;
    }
}