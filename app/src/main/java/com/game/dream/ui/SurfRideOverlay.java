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
import com.game.dream.figure.Player;
import com.game.dream.item.EquipmentItem;
import com.game.dream.system.ItemSystem;
import com.game.dream.system.SkillSystem;
import com.game.dream.system.SurfRideSystem;
import com.game.dream.utils.SwordLook;
import com.game.dream.utils.TouchUtil;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 东海湾海上冲浪：纵向卷轴，只能左右移动，D-pad 与剑气复用主界面按钮。
 */
public class SurfRideOverlay {

    private enum Kind {
        ROCK, SHARK, BIRD, COIN, CHEST, STAR
    }

    private static final float BIRD_CHARGE_SPEED = 340f;

    /** 海星赋能：同时三发剑气，相邻弹道偏离竖直方向 30°。 */
    private static final long STAR_TRIPLE_QI_MS = 10_000L;
    private static final float STAR_QI_SPREAD_DEG = 30f;

    private static final class SurfOctopus {
        float x;
        float y;
        int hp;
        int shotsDone;
        long nextShotAt;
        long vanishAt;
    }

    private static final class InkBubble {
        float x;
        float y;
        float vx;
        float vy;
        final float radius = 24f;
    }

    private static final class PickupFloat {
        float x;
        float y;
        String label;
        long bornMs;
        boolean big;
    }

    private static final long PICKUP_FLOAT_LIFE_MS = 1500;

    private static final class Entity {
        Kind kind;
        float x;
        float y;
        float w;
        float h;
        float vx;
        int hp;
        int silver;
        boolean gone;
    }

    private static final class SurfBolt {
        float x;
        float y;
        float vx;
        float vy;
        float speed;
        int level;
        int pierce;
        boolean active = true;
    }

    private boolean visible;
    private int screenW;
    private int screenH;
    private final Rect closeButton = new Rect();
    private final Random random = new Random();

    private float playerX;
    private float playerY;
    private static final float PLAYER_R = 26f;
    private static final float MOVE_SPEED = 515f;

    private boolean moveLeft;
    private boolean moveRight;

    private int hearts;
    private long invulnUntil;
    private long roundStartMs;
    private float scrollSpeed;
    private float scrollDistance;
    private int sessionSilver;
    private long nextSpawnMs;

    private final List<Entity> entities = new ArrayList<>();
    private final List<SurfBolt> bolts = new ArrayList<>();
    private final List<SurfOctopus> octopuses = new ArrayList<>();
    private final List<InkBubble> bubbles = new ArrayList<>();
    private final List<PickupFloat> pickupFloats = new ArrayList<>();

    private boolean ended;
    private boolean showSettlement;
    private String settlementLine;
    private long lastUpdateMs;
    private long tripleQiUntil;

    public void setScreenSize(int w, int h) {
        screenW = w;
        screenH = h;
        layoutClose();
        if (visible) {
            playerY = screenH * 0.82f;
            playerX = w * 0.5f;
        }
    }

    private void layoutClose() {
        int pad = 16;
        int sz = 44;
        closeButton.set(screenW - pad - sz, pad, screenW - pad, pad + sz);
    }

    public void show() {
        visible = true;
        ended = false;
        showSettlement = false;
        hearts = SurfRideSystem.MAX_HEARTS;
        sessionSilver = 0;
        scrollSpeed = 365f;
        scrollDistance = 0f;
        entities.clear();
        bolts.clear();
        octopuses.clear();
        bubbles.clear();
        pickupFloats.clear();
        moveLeft = false;
        moveRight = false;
        roundStartMs = System.currentTimeMillis();
        lastUpdateMs = roundStartMs;
        nextSpawnMs = roundStartMs + 600;
        invulnUntil = 0;
        tripleQiUntil = 0;
        playerY = screenH * 0.82f;
        playerX = screenW * 0.5f;
        layoutClose();
    }

    public void hide() {
        visible = false;
        moveLeft = false;
        moveRight = false;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isPlaying() {
        return visible && !ended;
    }

    public boolean isMoveLeft() {
        return moveLeft;
    }

    public boolean isMoveRight() {
        return moveRight;
    }

    public void applyDpad(boolean left, boolean right) {
        if (!isPlaying()) {
            return;
        }
        moveLeft = left;
        moveRight = right;
    }

    public void trySwordQiFromSkillButton() {
        if (!isPlaying()) {
            return;
        }
        int level = SkillSystem.getInstance().tryCastSwordQiForSurfOverlay();
        if (level <= 0) {
            return;
        }
        float spawnY = playerY - PLAYER_R - 8;
        long now = System.currentTimeMillis();
        if (now < tripleQiUntil) {
            spawnSurfBolt(playerX, spawnY, level, -STAR_QI_SPREAD_DEG);
            spawnSurfBolt(playerX, spawnY, level, 0f);
            spawnSurfBolt(playerX, spawnY, level, STAR_QI_SPREAD_DEG);
        } else {
            spawnSurfBolt(playerX, spawnY, level, 0f);
        }
    }

    /** @param angleDegFromUp 相对竖直向上的偏角，左负右正 */
    private void spawnSurfBolt(float x, float y, int level, float angleDegFromUp) {
        SurfBolt b = new SurfBolt();
        b.x = x;
        b.y = y;
        b.speed = 720f + level * 55f;
        b.level = level;
        b.pierce = level >= 10 ? 2 : (level >= 9 ? 1 : 0);
        double rad = Math.toRadians(angleDegFromUp);
        b.vx = (float) (Math.sin(rad) * b.speed);
        b.vy = (float) (-Math.cos(rad) * b.speed);
        bolts.add(b);
    }

    public void update() {
        if (!visible) {
            return;
        }
        if (showSettlement) {
            return;
        }
        if (ended) {
            return;
        }
        long now = System.currentTimeMillis();
        if (lastUpdateMs == 0) {
            lastUpdateMs = now;
        }
        long deltaMs = Math.min(50L, now - lastUpdateMs);
        lastUpdateMs = now;
        float dt = deltaMs / 1000f;
        if (now - roundStartMs >= SurfRideSystem.MAX_ROUND_MS) {
            finishRound(true);
            return;
        }

        scrollSpeed = Math.min(610f, 365f + scrollDistance * 0.024f);
        float scrollDy = scrollSpeed * dt;
        scrollDistance += scrollDy * 0.15f;

        float mx = (moveRight ? 1f : 0f) - (moveLeft ? 1f : 0f);
        playerX += mx * MOVE_SPEED * dt;
        float margin = 36f + PLAYER_R;
        playerX = Math.max(margin, Math.min(screenW - margin, playerX));

        if (now >= nextSpawnMs) {
            spawnEntity();
            float gap = 700f - scrollSpeed * 0.35f;
            nextSpawnMs = now + (long) Math.max(450, Math.min(1100, gap + random.nextInt(280)));
        }

        for (Entity e : entities) {
            e.y += scrollDy;
            if (e.kind == Kind.SHARK) {
                e.x += e.vx * dt;
                if (e.x < e.w || e.x > screenW - e.w) {
                    e.vx = -e.vx;
                }
            } else if (e.kind == Kind.BIRD) {
                steerEntityTowardPlayer(e, BIRD_CHARGE_SPEED, dt);
            }
        }

        Iterator<SurfBolt> bi = bolts.iterator();
        while (bi.hasNext()) {
            SurfBolt b = bi.next();
            if (!b.active) {
                bi.remove();
                continue;
            }
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.y < -40 || b.x < -40 || b.x > screenW + 40) {
                bi.remove();
            }
        }

        removeOffscreenEntities();
        updateOctopuses(now);
        updateBubbles(dt);
        updatePickupFloats();
        resolveBoltHits();
        if (now >= invulnUntil) {
            resolvePlayerHits();
            resolveBubbleHits();
        }

        if (hearts <= 0) {
            finishRound(false);
        }
    }

    private void spawnEntity() {
        float roll = random.nextFloat();
        Entity e = new Entity();
        e.gone = false;
        float laneX = 60f + random.nextFloat() * (screenW - 120f);
        e.x = laneX;
        e.y = -80f - random.nextFloat() * 60f;
        if (roll < 0.34f) {
            e.kind = Kind.ROCK;
            e.w = 72f + random.nextFloat() * 48f;
            e.h = 58f + random.nextFloat() * 42f;
        } else if (roll < 0.56f) {
            spawnOctopusEvent();
            return;
        } else if (roll < 0.68f) {
            e.kind = Kind.SHARK;
            e.w = 34f + random.nextFloat() * 10f;
            e.h = 112f + random.nextFloat() * 36f;
            e.hp = 2;
            e.vx = (random.nextBoolean() ? 1f : -1f) * (80f + random.nextFloat() * 60f);
        } else if (roll < 0.76f) {
            e.kind = Kind.BIRD;
            e.w = 56f;
            e.h = 40f;
            e.hp = 1;
        } else if (roll < 0.82f) {
            e.kind = Kind.STAR;
            e.w = 52f;
            e.h = 52f;
        } else if (roll < 0.92f) {
            e.kind = Kind.COIN;
            e.w = 40f;
            e.h = 40f;
            e.silver = 50;
        } else {
            e.kind = Kind.CHEST;
            e.w = 74f;
            e.h = 68f;
            e.silver = 300;
        }
        entities.add(e);
    }

    private void spawnOctopusEvent() {
        SurfOctopus o = new SurfOctopus();
        o.x = 70f + random.nextFloat() * Math.max(80f, screenW - 140f);
        o.y = Math.min(120f, screenH * 0.14f);
        o.shotsDone = 0;
        o.hp = 2;
        long now = System.currentTimeMillis();
        o.nextShotAt = now + 280;
        o.vanishAt = now + 2100;
        octopuses.add(o);
    }

    private void updateOctopuses(long now) {
        Iterator<SurfOctopus> it = octopuses.iterator();
        while (it.hasNext()) {
            SurfOctopus o = it.next();
            while (o.shotsDone < 3 && now >= o.nextShotAt) {
                fireOctopusBubble(o, o.shotsDone);
                o.shotsDone++;
                o.nextShotAt = now + 380;
            }
            if (now >= o.vanishAt || (o.shotsDone >= 3 && now >= o.nextShotAt)) {
                it.remove();
            }
        }
    }

    private void fireOctopusBubble(SurfOctopus o, int index) {
        float mouthY = o.y + 42f;
        float dx = playerX - o.x;
        float dy = playerY - mouthY;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        float baseAngle = dist > 1f ? (float) Math.atan2(dy, dx) : (float) (Math.PI / 2);
        float spread = (index - 1) * 0.22f;
        float angle = baseAngle + spread;
        float speed = 340f;
        InkBubble b = new InkBubble();
        b.x = o.x;
        b.y = mouthY;
        b.vx = (float) Math.cos(angle) * speed * 0.45f;
        b.vy = (float) Math.sin(angle) * speed;
        bubbles.add(b);
    }

    private void updateBubbles(float dt) {
        Iterator<InkBubble> it = bubbles.iterator();
        while (it.hasNext()) {
            InkBubble b = it.next();
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.y > screenH + 60 || b.y < -40 || b.x < -40 || b.x > screenW + 40) {
                it.remove();
            }
        }
    }

    private void resolveBubbleHits() {
        Iterator<InkBubble> it = bubbles.iterator();
        while (it.hasNext()) {
            InkBubble b = it.next();
            float dx = playerX - b.x;
            float dy = playerY - b.y;
            float reach = PLAYER_R + b.radius;
            if (dx * dx + dy * dy <= reach * reach) {
                takeHeartHit();
                it.remove();
            }
        }
    }

    private void steerEntityTowardPlayer(Entity e, float speed, float dt) {
        float dx = playerX - e.x;
        float dy = playerY - e.y;
        float distSq = dx * dx + dy * dy;
        if (distSq < 4f) {
            return;
        }
        float dist = (float) Math.sqrt(distSq);
        float step = speed * dt;
        e.x += dx / dist * step;
        e.y += dy / dist * step;
    }

    private void removeOffscreenEntities() {
        Iterator<Entity> it = entities.iterator();
        while (it.hasNext()) {
            Entity e = it.next();
            if (e.gone || e.y - e.h > screenH + 80) {
                it.remove();
            }
        }
    }

    private void resolveBoltHits() {
        final int boltHeartDamage = 1;
        for (SurfBolt b : bolts) {
            if (!b.active) {
                continue;
            }
            for (Entity e : entities) {
                if (e.gone || (e.kind != Kind.SHARK && e.kind != Kind.BIRD)) {
                    continue;
                }
                if (hitCircleRect(b.x, b.y, 14f, e)) {
                    e.hp -= boltHeartDamage;
                    if (e.hp <= 0) {
                        e.gone = true;
                        int killSilver = e.kind == Kind.BIRD ? 100 : 50;
                        awardSilverAt(e.x, e.y, killSilver, e.kind == Kind.BIRD);
                        if (b.pierce > 0) {
                            b.pierce--;
                        } else {
                            b.active = false;
                            break;
                        }
                    } else {
                        b.active = false;
                        break;
                    }
                }
            }
            if (!b.active) {
                continue;
            }
            Iterator<InkBubble> bubbleIt = bubbles.iterator();
            while (bubbleIt.hasNext()) {
                InkBubble bub = bubbleIt.next();
                float dx = b.x - bub.x;
                float dy = b.y - bub.y;
                float reach = 14f + bub.radius;
                if (dx * dx + dy * dy <= reach * reach) {
                    bubbleIt.remove();
                    if (b.pierce > 0) {
                        b.pierce--;
                    } else {
                        b.active = false;
                        break;
                    }
                }
            }
            if (!b.active) {
                continue;
            }
            Iterator<SurfOctopus> octIt = octopuses.iterator();
            while (octIt.hasNext()) {
                SurfOctopus o = octIt.next();
                float ox = o.x;
                float oy = o.y + 20f;
                float dx = b.x - ox;
                float dy = b.y - oy;
                float reach = 14f + 42f;
                if (dx * dx + dy * dy <= reach * reach) {
                    o.hp -= boltHeartDamage;
                    if (o.hp <= 0) {
                        octIt.remove();
                        awardSilverAt(ox, oy, 100, true);
                    }
                    if (b.pierce > 0) {
                        b.pierce--;
                    } else {
                        b.active = false;
                        break;
                    }
                }
            }
        }
    }

    private void awardSilverAt(float x, float y, int amount, boolean bigFloat) {
        sessionSilver += amount;
        spawnPickupFloat(x, y, "+" + amount + " 银", bigFloat);
    }

    private void activateStarTripleQi() {
        long now = System.currentTimeMillis();
        tripleQiUntil = now + STAR_TRIPLE_QI_MS;
        spawnPickupFloat(playerX, playerY - 28f, "三连剑气 10秒", true);
        GameEngine.getInstance().showCenterToast("海星赋能！10秒内剑气三分射", 1400);
    }

    private void resolvePlayerHits() {
        for (Entity e : entities) {
            if (e.gone) {
                continue;
            }
            if (e.kind == Kind.COIN || e.kind == Kind.CHEST) {
                if (hitCircleRect(playerX, playerY, PLAYER_R, e)) {
                    awardSilverAt(e.x, e.y, e.silver, e.kind == Kind.CHEST);
                    e.gone = true;
                }
                continue;
            }
            if (e.kind == Kind.STAR) {
                if (hitCircleRect(playerX, playerY, PLAYER_R, e)) {
                    activateStarTripleQi();
                    e.gone = true;
                }
                continue;
            }
            if (hitCircleRect(playerX, playerY, PLAYER_R, e)) {
                if (e.kind == Kind.SHARK || e.kind == Kind.BIRD) {
                    takeHeartHit();
                    e.gone = true;
                } else {
                    takeHeartHit();
                    if (e.kind == Kind.ROCK) {
                        e.gone = true;
                    }
                }
            }
        }
    }

    private void takeHeartHit() {
        hearts--;
        invulnUntil = System.currentTimeMillis() + 1400;
        GameEngine.getInstance().showCenterToast("受伤！-1 心", 800);
    }

    private boolean hitCircleRect(float cx, float cy, float r, Entity e) {
        float left = e.x - e.w * 0.5f;
        float right = e.x + e.w * 0.5f;
        float top = e.y - e.h * 0.5f;
        float bot = e.y + e.h * 0.5f;
        float nx = Math.max(left, Math.min(cx, right));
        float ny = Math.max(top, Math.min(cy, bot));
        float dx = cx - nx;
        float dy = cy - ny;
        return dx * dx + dy * dy <= r * r;
    }

    private void finishRound(boolean timeout) {
        if (ended) {
            return;
        }
        ended = true;
        int distM = Math.round(scrollDistance / 50f);
        SurfRideSystem.getInstance().onRoundFinished(distM, sessionSilver, timeout, hearts);
        settlementLine = (timeout ? "冲够三柱香时限，收板！" : "落水了……")
                + "  冲程 " + distM + " m  捞起 " + sessionSilver + " 银";
        showSettlement = true;
    }

    public void draw(Canvas canvas) {
        if (!visible) {
            return;
        }
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        LinearGradient grad = new LinearGradient(
                0, 0, 0, screenH,
                new int[]{
                        Color.rgb(105, 195, 245),
                        Color.rgb(55, 155, 220),
                        Color.rgb(30, 115, 185)
                },
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(grad);
        canvas.drawRect(0, 0, screenW, screenH, paint);
        paint.setShader(null);

        drawSeaWaves(canvas, paint);

        for (Entity e : entities) {
            if (e.gone) {
                continue;
            }
            drawEntity(canvas, paint, e);
        }

        for (SurfOctopus o : octopuses) {
            drawOctopus(canvas, paint, o);
        }
        for (InkBubble b : bubbles) {
            drawInkBubble(canvas, paint, b);
        }

        drawPickupFloats(canvas, paint);

        drawPlayer(canvas, paint);
        for (SurfBolt b : bolts) {
            if (!b.active) {
                continue;
            }
            drawBolt(canvas, paint, b);
        }

        drawHud(canvas, paint);
        drawClose(canvas, paint);

        if (showSettlement) {
            drawSettlement(canvas, paint);
        }
    }

    private void drawSeaWaves(Canvas canvas, Paint paint) {
        long t = System.currentTimeMillis();
        float flow = scrollDistance * 1.35f + t * 0.09f;

        paint.setStyle(Paint.Style.FILL);
        LinearGradient sun = new LinearGradient(
                0, 0, 0, screenH * 0.42f,
                new int[]{Color.argb(85, 255, 255, 255), Color.argb(0, 255, 255, 255)},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(sun);
        canvas.drawRect(0, 0, screenW, screenH * 0.42f, paint);
        paint.setShader(null);

        int waveBands = 8;
        float bandGap = (screenH + 160f) / waveBands;
        for (int i = 0; i < waveBands; i++) {
            float baseY = ((flow * 0.55f + i * bandGap) % (screenH + 160f)) - 80f;
            float phase = flow * 0.028f + i * 1.35f;
            float amp = 9f + (i % 3) * 5f;
            float crestDepth = 22f + (i % 2) * 10f;

            Path crest = new Path();
            crest.moveTo(0, baseY);
            for (float x = 0; x <= screenW + 1; x += 18f) {
                float y = baseY + (float) Math.sin((x / Math.max(1, screenW)) * Math.PI * 5.5 + phase) * amp;
                crest.lineTo(x, y);
            }
            float endY = baseY + crestDepth;
            crest.lineTo(screenW, endY);
            crest.lineTo(0, endY);
            crest.close();

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(28 + (i % 4) * 8, 235, 248, 255));
            canvas.drawPath(crest, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f + (i % 2));
            paint.setColor(Color.argb(55 + (i % 3) * 20, 255, 255, 255));
            paint.setStrokeCap(Paint.Cap.ROUND);
            Path line = new Path();
            line.moveTo(0, baseY);
            for (float x = 0; x <= screenW + 1; x += 12f) {
                float y = baseY + (float) Math.sin((x / Math.max(1, screenW)) * Math.PI * 5.5 + phase) * amp;
                line.lineTo(x, y);
            }
            canvas.drawPath(line, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            float y = ((flow * 0.85f + i * 165f) % (screenH + 200f)) - 100f;
            float phase = flow * 0.02f + i;
            Path foam = new Path();
            foam.moveTo(0, y);
            for (float x = 0; x <= screenW + 1; x += 20f) {
                float bump = (float) Math.sin((x / Math.max(1, screenW)) * Math.PI * 7 + phase) * 4f;
                foam.lineTo(x, y + bump);
            }
            foam.lineTo(screenW, y + 12);
            foam.lineTo(0, y + 12);
            foam.close();
            paint.setColor(Color.argb(38 + (i % 2) * 18, 255, 255, 255));
            canvas.drawPath(foam, paint);
        }

        paint.setColor(Color.argb(90, 255, 255, 255));
        for (int s = 0; s < 12; s++) {
            float sx = ((t * 0.04f + s * 137f) % (screenW + 40f)) - 20f;
            float sy = ((flow * 0.3f + s * 97f) % (screenH + 40f)) - 20f;
            float pulse = 0.45f + 0.55f * (float) Math.sin(t / 140.0 + s);
            canvas.drawCircle(sx, sy, 2f + pulse * 2.5f, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawEntity(Canvas canvas, Paint paint, Entity e) {
        paint.setStyle(Paint.Style.FILL);
        switch (e.kind) {
            case ROCK:
                drawRockHill(canvas, paint, e);
                break;
            case SHARK:
                drawSharkDown(canvas, paint, e);
                break;
            case BIRD:
                drawDiveBird(canvas, paint, e);
                break;
            case COIN:
                paint.setColor(Color.rgb(255, 210, 80));
                canvas.drawCircle(e.x, e.y, e.w * 0.5f, paint);
                break;
            case CHEST:
                drawTreasureChest(canvas, paint, e);
                break;
            case STAR:
                drawStarfish(canvas, paint, e);
                break;
            default:
                break;
        }
    }

    private void drawDiveBird(Canvas canvas, Paint paint, Entity e) {
        float cx = e.x;
        float cy = e.y;
        float dx = playerX - cx;
        float dy = playerY - cy;
        float angleDeg = (float) Math.toDegrees(Math.atan2(dx, dy));
        long t = System.currentTimeMillis();
        float flap = (float) Math.sin(t / 90.0) * 14f;

        canvas.save();
        canvas.rotate(angleDeg, cx, cy);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(Color.rgb(240, 245, 255));
        Path wingL = new Path();
        wingL.moveTo(cx - 8, cy);
        wingL.quadTo(cx - 34, cy - 20 - flap, cx - 28, cy + 6);
        wingL.close();
        Path wingR = new Path();
        wingR.moveTo(cx + 8, cy);
        wingR.quadTo(cx + 34, cy - 20 + flap, cx + 28, cy + 6);
        wingR.close();
        canvas.drawPath(wingL, paint);
        canvas.drawPath(wingR, paint);

        paint.setColor(Color.rgb(55, 95, 140));
        canvas.drawOval(cx - 12, cy - 10, cx + 12, cy + 14, paint);
        paint.setColor(Color.rgb(255, 180, 60));
        canvas.drawCircle(cx, cy + 8, 5, paint);

        paint.setColor(Color.rgb(20, 25, 35));
        canvas.drawCircle(cx + 4, cy - 2, 3, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(120, 255, 255, 255));
        canvas.drawOval(cx - 12, cy - 10, cx + 12, cy + 14, paint);
        canvas.restore();
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawStarfish(Canvas canvas, Paint paint, Entity e) {
        float cx = e.x;
        float cy = e.y;
        float r = e.w * 0.48f;
        long t = System.currentTimeMillis();
        float twinkle = 0.7f + 0.3f * (float) Math.sin(t / 260.0);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb((int) (80 * twinkle), 255, 200, 120));
        canvas.drawCircle(cx, cy, r * 1.35f, paint);
        paint.setColor(Color.rgb(255, 120, 140));
        Path star = new Path();
        for (int i = 0; i < 5; i++) {
            double outer = Math.toRadians(-90 + i * 72);
            double inner = Math.toRadians(-90 + i * 72 + 36);
            float ox = cx + (float) Math.cos(outer) * r;
            float oy = cy + (float) Math.sin(outer) * r;
            float ix = cx + (float) Math.cos(inner) * r * 0.42f;
            float iy = cy + (float) Math.sin(inner) * r * 0.42f;
            if (i == 0) {
                star.moveTo(ox, oy);
            } else {
                star.lineTo(ox, oy);
            }
            star.lineTo(ix, iy);
        }
        star.close();
        canvas.drawPath(star, paint);
        paint.setColor(Color.rgb(255, 220, 160));
        canvas.drawCircle(cx, cy, r * 0.22f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(200, 255, 255, 240));
        canvas.drawPath(star, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTreasureChest(Canvas canvas, Paint paint, Entity e) {
        float cx = e.x;
        float cy = e.y;
        float hw = e.w * 0.5f;
        float hh = e.h * 0.5f;
        long t = System.currentTimeMillis();
        float pulse = 0.65f + 0.35f * (float) Math.sin(t / 220.0);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb((int) (55 * pulse), 255, 220, 80));
        canvas.drawCircle(cx, cy, hw * 1.15f, paint);

        RectF box = new RectF(cx - hw, cy - hh * 0.35f, cx + hw, cy + hh);
        Shader old = paint.getShader();
        LinearGradient gold = new LinearGradient(cx - hw, cy, cx + hw, cy + hh,
                new int[]{Color.rgb(255, 225, 90), Color.rgb(200, 130, 35), Color.rgb(255, 200, 70)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        paint.setShader(gold);
        canvas.drawRoundRect(box, 10, 10, paint);
        paint.setShader(old);

        float lidBot = cy - hh * 0.35f;
        RectF lid = new RectF(cx - hw, cy - hh, cx + hw, lidBot);
        paint.setColor(Color.rgb(210, 145, 45));
        canvas.drawRoundRect(lid, 12, 12, paint);
        paint.setColor(Color.rgb(255, 240, 160));
        canvas.drawArc(lid, 180f, 180f, true, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(Color.rgb(120, 75, 20));
        canvas.drawRoundRect(box, 10, 10, paint);
        canvas.drawRoundRect(lid, 12, 12, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(90, 55, 15));
        float lockW = hw * 0.22f;
        canvas.drawRoundRect(cx - lockW, cy - hh * 0.2f, cx + lockW, cy + hh * 0.12f, 4, 4, paint);
        paint.setColor(Color.rgb(255, 248, 180));
        canvas.drawCircle(cx, cy - hh * 0.02f, hw * 0.12f, paint);

        paint.setColor(Color.argb((int) (200 * pulse), 255, 255, 220));
        float spark = (t % 800) / 800f;
        canvas.drawCircle(cx - hw * 0.55f, cy - hh * 0.55f + spark * hh * 0.3f, 5, paint);
        canvas.drawCircle(cx + hw * 0.5f, cy - hh * 0.15f - spark * hh * 0.25f, 4, paint);
        paint.setColor(Color.argb((int) (160 * pulse), 255, 255, 255));
        canvas.drawCircle(cx + hw * 0.35f, cy + hh * 0.25f, 3, paint);
    }

    private void drawOctopus(Canvas canvas, Paint paint, SurfOctopus o) {
        float cx = o.x;
        float cy = o.y;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(88, 55, 125));
        canvas.drawCircle(cx, cy, 38, paint);
        paint.setColor(Color.rgb(145, 95, 170));
        canvas.drawCircle(cx - 12, cy - 8, 9, paint);
        canvas.drawCircle(cx + 14, cy - 6, 8, paint);
        paint.setColor(Color.rgb(35, 25, 45));
        canvas.drawCircle(cx - 14, cy - 8, 4, paint);
        canvas.drawCircle(cx + 16, cy - 6, 4, paint);
        for (int i = -2; i <= 2; i++) {
            float tx = cx + i * 16;
            canvas.drawRect(tx - 4, cy + 18, tx + 4, cy + 52, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(160, 255, 255, 255));
        canvas.drawCircle(cx, cy, 38, paint);
        paint.setStyle(Paint.Style.FILL);

        if (o.hp > 1) {
            paint.setTextSize(20f);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(Color.rgb(200, 70, 70));
            canvas.drawText(String.valueOf(o.hp), cx + 44f, cy - 18f, paint);
        }
    }

    private void spawnPickupFloat(float x, float y, String label, boolean big) {
        PickupFloat p = new PickupFloat();
        p.x = x;
        p.y = y;
        p.label = label;
        p.bornMs = System.currentTimeMillis();
        p.big = big;
        pickupFloats.add(p);
    }

    private void updatePickupFloats() {
        long now = System.currentTimeMillis();
        Iterator<PickupFloat> it = pickupFloats.iterator();
        while (it.hasNext()) {
            PickupFloat p = it.next();
            if (now - p.bornMs > PICKUP_FLOAT_LIFE_MS) {
                it.remove();
            }
        }
    }

    private void drawPickupFloats(Canvas canvas, Paint paint) {
        long now = System.currentTimeMillis();
        for (PickupFloat p : pickupFloats) {
            float elapsed = now - p.bornMs;
            float t = Math.min(1f, elapsed / (float) PICKUP_FLOAT_LIFE_MS);
            float rise = -85f * t;
            int alpha = (int) (255 * (1f - t * 0.9f));
            float size = p.big ? 40f : 32f;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);
            paint.setColor(Color.argb(alpha, 0, 0, 0));
            canvas.drawText(p.label, p.x, p.y + rise, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(alpha, 255, 220, 60));
            canvas.drawText(p.label, p.x, p.y + rise - 2, paint);
        }
    }

    private void drawInkBubble(Canvas canvas, Paint paint, InkBubble b) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(140, 220, 235, 255));
        canvas.drawCircle(b.x, b.y, b.radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(180, 255, 255, 255));
        canvas.drawCircle(b.x, b.y, b.radius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(120, 255, 255, 255));
        canvas.drawCircle(b.x - 6, b.y - 6, 5, paint);
    }

    /** 礁石：露出水面的小山丘。 */
    private void drawRockHill(Canvas canvas, Paint paint, Entity e) {
        float cx = e.x;
        float cy = e.y;
        float halfW = e.w * 0.5f;
        float baseY = cy + e.h * 0.48f;
        float peakY = cy - e.h * 0.5f;

        Path main = new Path();
        main.moveTo(cx - halfW, baseY);
        main.lineTo(cx - halfW * 0.35f, cy - e.h * 0.08f);
        main.lineTo(cx - halfW * 0.08f, peakY + e.h * 0.12f);
        main.lineTo(cx, peakY);
        main.lineTo(cx + halfW * 0.22f, cy - e.h * 0.18f);
        main.lineTo(cx + halfW * 0.85f, baseY - e.h * 0.06f);
        main.lineTo(cx + halfW, baseY);
        main.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(92, 84, 76));
        canvas.drawPath(main, paint);

        Path sub = new Path();
        sub.moveTo(cx - halfW * 0.92f, baseY);
        sub.lineTo(cx - halfW * 0.55f, cy + e.h * 0.08f);
        sub.lineTo(cx - halfW * 0.15f, cy - e.h * 0.32f);
        sub.lineTo(cx + halfW * 0.08f, cy - e.h * 0.05f);
        sub.lineTo(cx + halfW * 0.5f, baseY);
        sub.close();
        paint.setColor(Color.rgb(108, 98, 88));
        canvas.drawPath(sub, paint);

        Path peakLight = new Path();
        peakLight.moveTo(cx - halfW * 0.05f, peakY + e.h * 0.08f);
        peakLight.lineTo(cx, peakY);
        peakLight.lineTo(cx + halfW * 0.12f, cy - e.h * 0.25f);
        peakLight.lineTo(cx - halfW * 0.08f, cy - e.h * 0.12f);
        peakLight.close();
        paint.setColor(Color.rgb(128, 118, 108));
        canvas.drawPath(peakLight, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(Color.rgb(65, 58, 52));
        canvas.drawPath(main, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(90, 40, 55, 75));
        canvas.drawRect(cx - halfW * 1.05f, baseY, cx + halfW * 1.05f, baseY + 6, paint);
    }

    /** 鲨鱼：细长鱼身朝下，尾在上、吻尖在下。 */
    private void drawSharkDown(Canvas canvas, Paint paint, Entity e) {
        float cx = e.x;
        float cy = e.y;
        float w = e.w;
        float h = e.h;
        float bodyW = w * 0.52f;

        float top = cy - h * 0.46f;
        float bottom = cy + h * 0.46f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(248, 250, 253));
        canvas.drawRoundRect(cx - bodyW, top + h * 0.06f, cx + bodyW, bottom - h * 0.04f,
                bodyW, bodyW, paint);

        Path snout = new Path();
        snout.moveTo(cx, bottom + h * 0.06f);
        snout.lineTo(cx - bodyW * 0.75f, bottom - h * 0.06f);
        snout.lineTo(cx + bodyW * 0.75f, bottom - h * 0.06f);
        snout.close();
        canvas.drawPath(snout, paint);

        Path tail = new Path();
        tail.moveTo(cx - bodyW * 0.65f, top + h * 0.08f);
        tail.lineTo(cx - bodyW * 1.05f, top - h * 0.1f);
        tail.lineTo(cx, top - h * 0.02f);
        tail.lineTo(cx + bodyW * 1.05f, top - h * 0.1f);
        tail.lineTo(cx + bodyW * 0.65f, top + h * 0.08f);
        tail.close();
        paint.setColor(Color.rgb(218, 224, 232));
        canvas.drawPath(tail, paint);

        Path dorsal = new Path();
        dorsal.moveTo(cx + bodyW * 0.15f, cy - h * 0.08f);
        dorsal.lineTo(cx + bodyW * 0.55f, cy - h * 0.22f);
        dorsal.lineTo(cx + bodyW * 0.2f, cy + h * 0.02f);
        dorsal.close();
        paint.setColor(Color.rgb(190, 198, 210));
        canvas.drawPath(dorsal, paint);

        paint.setColor(Color.argb(100, 130, 145, 165));
        canvas.drawRoundRect(cx - bodyW * 0.35f, top + h * 0.12f,
                cx + bodyW * 0.1f, bottom - h * 0.1f, bodyW * 0.3f, bodyW * 0.3f, paint);

        float eyeY = cy + h * 0.14f;
        paint.setColor(Color.rgb(22, 30, 38));
        canvas.drawCircle(cx - bodyW * 0.55f, eyeY, w * 0.12f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx - bodyW * 0.5f, eyeY - w * 0.04f, w * 0.045f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(Color.rgb(150, 162, 178));
        canvas.drawRoundRect(cx - bodyW, top + h * 0.06f, cx + bodyW, bottom - h * 0.04f,
                bodyW, bodyW, paint);
        paint.setStyle(Paint.Style.FILL);

        if (e.hp > 1) {
            paint.setTextSize(Math.max(18f, w * 0.38f));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(Color.rgb(200, 70, 70));
            canvas.drawText(String.valueOf(e.hp), cx + bodyW * 0.6f, cy, paint);
        }
    }

    private void drawPlayer(Canvas canvas, Paint paint) {
        Player player = GameEngine.getInstance().getPlayer();
        int steer = moveLeft ? -1 : (moveRight ? 1 : 0);
        boolean moving = moveLeft || moveRight;
        if (player != null) {
            player.drawSurfingPose(canvas, playerX, playerY + 8, steer, moving);
        }
        if (System.currentTimeMillis() < invulnUntil) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(Color.argb(180, 255, 255, 255));
            canvas.drawCircle(playerX, playerY, PLAYER_R + 10, paint);
        }
    }

    private void drawBolt(Canvas canvas, Paint paint, SurfBolt b) {
        EquipmentItem weapon = ItemSystem.getInstance().getEquippedItem(EquipmentItem.Slot.WEAPON);
        int accent = SwordLook.qiColor(weapon);
        float angleDeg = (float) Math.toDegrees(Math.atan2(b.vx, -b.vy));
        canvas.save();
        canvas.rotate(angleDeg, b.x, b.y);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        canvas.drawRoundRect(b.x - 6, b.y - 28, b.x + 6, b.y + 12, 4, 4, paint);
        paint.setColor(Color.WHITE);
        paint.setAlpha(160);
        canvas.drawRoundRect(b.x - 3, b.y - 22, b.x + 3, b.y + 4, 2, 2, paint);
        paint.setAlpha(255);
        canvas.restore();
    }

    private void drawHud(Canvas canvas, Paint paint) {
        long elapsed = System.currentTimeMillis() - roundStartMs;
        long remain = Math.max(0, SurfRideSystem.MAX_ROUND_MS - elapsed);
        int sec = (int) ((remain + 999) / 1000);
        int distM = Math.round(scrollDistance / 50f);

        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(28);
        paint.setColor(Color.WHITE);
        canvas.drawText("剩余 " + sec + " 秒", 24, 48, paint);
        canvas.drawText("冲程 " + distM + " m", 24, 82, paint);
        canvas.drawText("本局 +" + sessionSilver + " 银", 24, 116, paint);

        long now = System.currentTimeMillis();
        if (now < tripleQiUntil) {
            int buffSec = (int) ((tripleQiUntil - now + 999) / 1000);
            paint.setColor(Color.rgb(255, 200, 120));
            canvas.drawText("海星三连 " + buffSec + "s", 24, 150, paint);
        }

        float hx = 24;
        float hy = screenH - 120;
        for (int i = 0; i < SurfRideSystem.MAX_HEARTS; i++) {
            paint.setColor(i < hearts ? Color.rgb(255, 80, 100) : Color.argb(80, 60, 60, 60));
            canvas.drawCircle(hx + i * 34, hy, 13, paint);
        }
    }

    private void drawClose(Canvas canvas, Paint paint) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(200, 180, 70, 70));
        canvas.drawRoundRect(closeButton.left, closeButton.top, closeButton.right, closeButton.bottom, 8, 8, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(26);
        canvas.drawText("×", closeButton.centerX(), closeButton.centerY() + 9, paint);
    }

    private void drawSettlement(Canvas canvas, Paint paint) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(190, 0, 0, 0));
        canvas.drawRect(0, 0, screenW, screenH, paint);
        int bw = Math.min(560, screenW - 48);
        int bh = 200;
        int bx = (screenW - bw) / 2;
        int by = (screenH - bh) / 2;
        paint.setColor(Color.rgb(30, 55, 75));
        canvas.drawRoundRect(bx, by, bx + bw, by + bh, 16, 16, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(30);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("海上冲浪", screenW / 2f, by + 52, paint);
        paint.setTextSize(24);
        canvas.drawText(settlementLine != null ? settlementLine : "", screenW / 2f, by + 105, paint);
        paint.setTextSize(22);
        paint.setColor(Color.rgb(180, 220, 255));
        canvas.drawText("点「确定」返回", screenW / 2f, by + 155, paint);
    }

    public boolean handleTouch(MotionEvent event) {
        if (!visible) {
            return false;
        }
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (showSettlement) {
            if (action == MotionEvent.ACTION_UP) {
                hide();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP
                && TouchUtil.checkIsInTouchRectFloat(closeButton, x, y)) {
            if (isPlaying()) {
                finishRound(false);
            } else {
                hide();
            }
            return true;
        }
        return false;
    }
}