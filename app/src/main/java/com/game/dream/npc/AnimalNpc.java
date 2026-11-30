package com.game.dream.npc;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import com.game.dream.enums.NpcType;
import com.game.dream.system.MapSystem;

import java.util.List;
import java.util.Random;

public class AnimalNpc extends Npc{

    /** 村内小猫花色（仅 {@link NpcType#CAT} 使用） */
    public enum CatCoat {
        ORANGE_WHITE,
        TABBY_GREY_WHITE
    }

    private CatCoat catCoat = CatCoat.ORANGE_WHITE;

    /** 村内小狗花色（仅 {@link NpcType#DOG} 使用） */
    public enum DogCoat {
        TAN,
        FLOWER_WHITE
    }

    private DogCoat dogCoat = DogCoat.TAN;

    /** 鹦鹉品种（仅 {@link NpcType#PARROT} 使用） */
    public enum ParrotKind {
        SUN_CONURE,
        BUDGIE_WHITE
    }

    private ParrotKind parrotKind = ParrotKind.SUN_CONURE;

    // 漫步行为
    private float originX, originY;
    private float wanderTargetX, wanderTargetY;
    private boolean isPaused = true;
    private float pauseTimer = 0;
    private float wanderRadius = 300;
    private float walkSpeed = 30; // 像素/秒
    private Random wanderRand;

    // 动画状态
    private float animTime = 0;
    private boolean isMoving = false;
    private boolean facingLeft = false;

    // 障碍物缓存（避免每帧创建新列表）
    private List<Rect> cachedObstacles = null;
    private long lastObstacleCacheTime = 0;
    private boolean initialPosChecked = false;

    public AnimalNpc(int id, String name, NpcType type, float x, float y) {
        super(id, name, type, x, y);
        this.originX = x;
        this.originY = y;
        this.wanderTargetX = x;
        this.wanderTargetY = y;
        this.wanderRand = new Random(id * 31L + 7);

        // 根据类型设置不同的大小
        if (type == NpcType.COW || type == NpcType.HORSE) {
            this.size = 90; // 大型动物
        } else if (type == NpcType.SHEEP) {
            this.size = 65; // 中型动物
        } else if (type == NpcType.DOG) {
            this.size = 55; // 中型动物
        } else if (type == NpcType.PARROT) {
            this.size = 50; // 宠物鹦鹉（略大于猫鸡，便于辨认）
        } else if (type == NpcType.CHICKEN || type == NpcType.DUCK || type == NpcType.CAT) {
            this.size = 35; // 小型家禽 / 小猫
        } else {
            this.size = 70; // 标准人类
        }

        // 小型动物走快一点，大型动物慢一点
        if (this.size <= 35) {
            walkSpeed = 40;
        } else if (this.size >= 90) {
            walkSpeed = 20;
        }
        // 初始随机延迟，避免所有动物同时开始走
        pauseTimer = wanderRand.nextFloat() * 3000;
    }

    public void setCatCoat(CatCoat coat) {
        if (type == NpcType.CAT && coat != null) {
            this.catCoat = coat;
        }
    }

    public void setDogCoat(DogCoat coat) {
        if (type == NpcType.DOG && coat != null) {
            this.dogCoat = coat;
        }
    }

    public void setParrotKind(ParrotKind kind) {
        if (type == NpcType.PARROT && kind != null) {
            this.parrotKind = kind;
        }
    }

    /**
     * 更新动物漫步行为
     */
    public void update(long deltaTime) {
        if (deltaTime <= 0) return;

        // 首次更新时检查初始位置是否与房屋重叠
        if (!initialPosChecked) {
            initialPosChecked = true;
            ensureSafeInitialPosition();
        }

        animTime += deltaTime;

        if (isPaused) {
            isMoving = false;
            pauseTimer -= deltaTime;
            if (pauseTimer <= 0) {
                // 选择新的漫步目标（在出生点附近，避开障碍物）
                pickSafeWanderTarget();
                isPaused = false;
            }
        } else {
            // 向目标移动
            float dx = wanderTargetX - x;
            float dy = wanderTargetY - y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);

            if (dist < 5) {
                // 到达目标，停下来休息
                isPaused = true;
                isMoving = false;
                pauseTimer = 1500 + wanderRand.nextFloat() * 3000; // 1.5~4.5秒
            } else {
                // 检查下一步位置是否撞障碍物
                float moveX = (dx / dist) * walkSpeed * deltaTime / 1000f;
                float moveY = (dy / dist) * walkSpeed * deltaTime / 1000f;
                float nextX = x + moveX;
                float nextY = y + moveY;

                if (overlapsObstacle(nextX + size / 2f, nextY + size / 2f)) {
                    // 撞墙了，停下来重新选目标
                    isPaused = true;
                    isMoving = false;
                    pauseTimer = 500 + wanderRand.nextFloat() * 1000;
                } else {
                    isMoving = true;
                    // 更新朝向
                    if (dx > 2) facingLeft = true;
                    else if (dx < -2) facingLeft = false;

                    x = nextX;
                    y = nextY;
                }
            }
        }
    }

    /**
     * 确保初始位置不与房屋重叠，如果重叠则移到附近安全位置
     */
    private void ensureSafeInitialPosition() {
        if (!overlapsObstacle(x + size / 2f, y + size / 2f)) {
            return; // 初始位置安全
        }
        // 在附近搜索安全位置
        for (float dist = 50; dist <= 400; dist += 50) {
            for (int angle = 0; angle < 360; angle += 30) {
                float rad = (float) Math.toRadians(angle);
                float tx = originX + (float) Math.cos(rad) * dist;
                float ty = originY + (float) Math.sin(rad) * dist;
                if (!overlapsObstacle(tx + size / 2f, ty + size / 2f)) {
                    x = tx;
                    y = ty;
                    originX = tx;
                    originY = ty;
                    return;
                }
            }
        }
    }

    /**
     * 选择一个不与障碍物重叠的漫步目标
     */
    private void pickSafeWanderTarget() {
        for (int attempt = 0; attempt < 8; attempt++) {
            float angle = wanderRand.nextFloat() * (float) Math.PI * 2;
            float dist = wanderRand.nextFloat() * wanderRadius;
            float tx = originX + (float) Math.cos(angle) * dist;
            float ty = originY + (float) Math.sin(angle) * dist;

            if (!overlapsObstacle(tx + size / 2f, ty + size / 2f)) {
                wanderTargetX = tx;
                wanderTargetY = ty;
                return;
            }
        }
        // 多次尝试失败，留在原地
        wanderTargetX = x;
        wanderTargetY = y;
    }

    /**
     * 检查给定中心点是否与任何村庄障碍物重叠
     */
    private boolean overlapsObstacle(float centerX, float centerY) {
        // 每 2 秒刷新一次障碍物缓存
        long now = System.currentTimeMillis();
        if (cachedObstacles == null || now - lastObstacleCacheTime > 2000) {
            cachedObstacles = MapSystem.getInstance().getAllVillageObstacles();
            lastObstacleCacheTime = now;
        }

        float halfSize = size * 0.4f; // 动物碰撞半径略小于显示半径
        for (Rect obs : cachedObstacles) {
            if (centerX + halfSize > obs.left && centerX - halfSize < obs.right &&
                    centerY + halfSize > obs.top && centerY - halfSize < obs.bottom) {
                return true;
            }
        }
        return false;
    }

    /**
     * 绘制动物 NPC - 采用真实的动物形态而非人形
     */
    public void draw(Canvas canvas, float cameraX, float cameraY) {
        paint.setAntiAlias(true);
        float cx = x + cameraX + size / 2f;
        float cy = y + cameraY + size / 2f;

        // 行走动画：身体上下起伏
        float bobOffset = isMoving ? (float) Math.sin(animTime * 0.012) * 2.5f : 0;

        // 1. 阴影
        paint.setColor(Color.argb(40, 0, 0, 0));
        canvas.drawOval(cx - size * 0.5f, cy + size * 0.2f, cx + size * 0.5f, cy + size * 0.8f, paint);

        // 2. 根据朝向翻转绘制身体
        float walkPhase = (float) Math.sin(animTime * 0.01);
        canvas.save();
        if (facingLeft) {
            canvas.scale(-1, 1, cx, cy);
        }
        drawAnimalBody(canvas, paint, cx, cy + bobOffset, walkPhase);
        canvas.restore();

        // 3. 行走尘土效果
        if (isMoving) {
            float dustPhase = (animTime * 0.008f) % (float) Math.PI;
            float dustAlpha = 40 + 30 * (float) Math.sin(dustPhase);
            paint.setColor(Color.argb((int) dustAlpha, 160, 140, 100));
            float dustOff1 = (animTime * 0.03f) % 12;
            float dustOff2 = (animTime * 0.03f + 6) % 12;
            canvas.drawCircle(cx - 8 + dustOff1, cy + size * 0.55f, 2, paint);
            canvas.drawCircle(cx + 5 + dustOff2, cy + size * 0.6f, 1.5f, paint);
            canvas.drawCircle(cx - 3 + dustOff2, cy + size * 0.65f, 1.5f, paint);
        }

        // 4. 名字 (绘制在脚下)
        paint.setColor(Color.WHITE);
        paint.setTextSize(28);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setShadowLayer(3, 0, 0, Color.BLACK);
        canvas.drawText(name, cx, cy + size * 1.2f, paint);
        paint.clearShadowLayer();

        // 5. 任务提示
        if (hasQuest && !isInteracting) {
            paint.setColor(Color.YELLOW);
            paint.setTextSize(35);
            canvas.drawText("!", cx, cy - size * 1.2f, paint);
        }
    }

    /**
     * 绘制动物的完整身体形态（包含头、身体、四肢等）
     */
    private void drawAnimalBody(Canvas canvas, Paint paint, float cx, float cy, float walkPhase) {
        switch (type) {
            case CHICKEN:
                drawChicken(canvas, paint, cx, cy, walkPhase);
                break;
            case DUCK:
                drawDuck(canvas, paint, cx, cy, walkPhase);
                break;
            case DOG:
                if (dogCoat == DogCoat.FLOWER_WHITE) {
                    drawFlowerWhiteDog(canvas, paint, cx, cy, walkPhase);
                } else {
                    drawTanDog(canvas, paint, cx, cy, walkPhase);
                }
                break;
            case CAT:
                if (catCoat == CatCoat.TABBY_GREY_WHITE) {
                    drawTabbyCat(canvas, paint, cx, cy, walkPhase);
                } else {
                    drawOrangeWhiteCat(canvas, paint, cx, cy, walkPhase);
                }
                break;
            case SHEEP:
                drawSheep(canvas, paint, cx, cy, walkPhase);
                break;
            case COW:
                drawCow(canvas, paint, cx, cy, walkPhase);
                break;
            case HORSE:
                drawHorse(canvas, paint, cx, cy, walkPhase);
                break;
            case PARROT:
                if (parrotKind == ParrotKind.BUDGIE_WHITE) {
                    drawWhiteBudgie(canvas, paint, cx, cy, walkPhase);
                } else {
                    drawSunConure(canvas, paint, cx, cy, walkPhase);
                }
                break;
        }
    }

    /**
     * 绘制小太阳鹦鹉 - 橙黄头胸、黄腹、绿翅、长尾
     */
    private void drawSunConure(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bob = wp * 2;
        int orange = Color.rgb(245, 118, 38);
        int yellow = Color.rgb(255, 208, 64);
        int green = Color.rgb(58, 140, 72);
        int beak = Color.rgb(40, 32, 28);

        paint.setColor(green);
        canvas.drawOval(cx - size * 0.22f, cy - size * 0.08f + bob, cx + size * 0.18f, cy + size * 0.22f + bob, paint);

        paint.setColor(yellow);
        canvas.drawOval(cx - size * 0.2f, cy - size * 0.12f + bob, cx + size * 0.05f, cy + size * 0.15f + bob, paint);

        float headR = size * 0.22f;
        float headX = cx - size * 0.1f;
        float headY = cy - size * 0.22f + bob;
        paint.setColor(orange);
        canvas.drawCircle(headX, headY, headR, paint);

        paint.setColor(beak);
        canvas.drawOval(headX - headR * 1.05f, headY - headR * 0.05f,
                headX - headR * 0.55f, headY + headR * 0.35f, paint);

        paint.setColor(Color.BLACK);
        canvas.drawCircle(headX + headR * 0.15f, headY - headR * 0.1f, 2f, paint);

        paint.setColor(orange);
        paint.setStrokeWidth(2.5f);
        canvas.drawLine(cx + size * 0.1f, cy + bob, cx + size * 0.42f, cy + size * 0.08f + bob, paint);
        canvas.drawLine(cx + size * 0.42f, cy + size * 0.08f + bob, cx + size * 0.48f, cy - size * 0.18f + bob, paint);
        paint.setColor(yellow);
        canvas.drawLine(cx + size * 0.42f, cy + size * 0.08f + bob, cx + size * 0.5f, cy + size * 0.18f + bob, paint);

        paint.setColor(Color.rgb(180, 60, 30));
        canvas.drawLine(cx - size * 0.05f, cy + size * 0.18f + bob, cx - size * 0.05f + wp * 3, cy + size * 0.35f, paint);
        canvas.drawLine(cx + size * 0.05f, cy + size * 0.18f + bob, cx + size * 0.05f - wp * 3, cy + size * 0.35f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /**
     * 绘制白色虎皮鹦鹉 - 白羽、淡蓝颊斑、黄嘴、尾端淡蓝
     */
    private void drawWhiteBudgie(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bob = wp * 2;
        int white = Color.rgb(252, 250, 248);
        int cheek = Color.rgb(168, 210, 235);
        int tail = Color.rgb(200, 218, 232);
        int beak = Color.rgb(255, 196, 72);

        paint.setColor(white);
        canvas.drawOval(cx - size * 0.2f, cy - size * 0.06f + bob, cx + size * 0.12f, cy + size * 0.16f + bob, paint);

        float headR = size * 0.19f;
        float headX = cx - size * 0.02f;
        float headY = cy - size * 0.2f + bob;
        canvas.drawCircle(headX, headY, headR, paint);

        paint.setColor(cheek);
        canvas.drawCircle(headX - headR * 0.35f, headY + headR * 0.15f, headR * 0.22f, paint);
        canvas.drawCircle(headX + headR * 0.25f, headY + headR * 0.12f, headR * 0.18f, paint);

        paint.setColor(beak);
        canvas.drawOval(headX + headR * 0.55f, headY - headR * 0.05f,
                headX + headR * 1.05f, headY + headR * 0.28f, paint);

        paint.setColor(Color.BLACK);
        canvas.drawCircle(headX + headR * 0.35f, headY - headR * 0.05f, 1.8f, paint);

        paint.setColor(Color.rgb(96, 96, 104));
        paint.setStrokeWidth(2f);
        canvas.drawLine(cx - size * 0.05f, cy + size * 0.02f + bob, cx - size * 0.12f, cy + size * 0.14f + bob, paint);

        paint.setColor(tail);
        canvas.drawLine(cx + size * 0.05f, cy + size * 0.08f + bob, cx + size * 0.28f, cy + size * 0.02f + bob, paint);
        canvas.drawLine(cx + size * 0.28f, cy + size * 0.02f + bob, cx + size * 0.32f, cy + size * 0.14f + bob, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(white);
        canvas.drawLine(cx - size * 0.02f, cy + size * 0.14f + bob, cx - size * 0.02f + wp * 2, cy + size * 0.32f, paint);
        canvas.drawLine(cx + size * 0.04f, cy + size * 0.14f + bob, cx + size * 0.04f - wp * 2, cy + size * 0.32f, paint);
    }

    /**
     * 绘制公鸡 - 椭圆形身体 + 鸡冠 + 尖嘴 + 爪子
     */
    private void drawChicken(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.7f;
        float bodyH = size * 0.8f;
        float legSwing = wp * 5;

        // 身体（白色椭圆）
        paint.setColor(Color.WHITE);
        canvas.drawOval(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/2, paint);

        // 头部（小圆圈）
        float headR = size * 0.3f;
        canvas.drawCircle(cx, cy - bodyH/2 - headR/2, headR, paint);

        // 鸡冠（红色锯齿状）
        paint.setColor(Color.RED);
        android.graphics.Path comb = new android.graphics.Path();
        comb.moveTo(cx - headR/2, cy - bodyH/2 - headR);
        comb.lineTo(cx - headR/4, cy - bodyH/2 - headR * 1.5f);
        comb.lineTo(cx, cy - bodyH/2 - headR);
        comb.lineTo(cx + headR/4, cy - bodyH/2 - headR * 1.5f);
        comb.lineTo(cx + headR/2, cy - bodyH/2 - headR);
        canvas.drawPath(comb, paint);

        // 眼睛（小黑点）
        paint.setColor(Color.BLACK);
        canvas.drawCircle(cx - headR/3, cy - bodyH/2 - headR/2, 2, paint);
        canvas.drawCircle(cx + headR/3, cy - bodyH/2 - headR/2, 2, paint);

        // 嘴巴（橙色三角形）
        paint.setColor(Color.rgb(255, 165, 0));
        android.graphics.Path beak = new android.graphics.Path();
        beak.moveTo(cx - 3, cy - bodyH/2);
        beak.lineTo(cx + 3, cy - bodyH/2);
        beak.lineTo(cx, cy - bodyH/2 + 8);
        canvas.drawPath(beak, paint);

        // 爪子（交替迈步）
        paint.setStrokeWidth(2);
        canvas.drawLine(cx - 5 + legSwing, cy + bodyH/2, cx - 10 + legSwing, cy + bodyH/2 + 8, paint);
        canvas.drawLine(cx + 5 - legSwing, cy + bodyH/2, cx + 10 - legSwing, cy + bodyH/2 + 8, paint);

        // 尾巴（几根羽毛）
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(3);
        canvas.drawLine(cx + bodyW/2, cy - 5, cx + bodyW/2 + 10, cy - 15, paint);
        canvas.drawLine(cx + bodyW/2, cy, cx + bodyW/2 + 12, cy - 8, paint);
    }

    /**
     * 绘制鸭子 - 黄色椭圆身体 + 扁嘴
     */
    private void drawDuck(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.8f;
        float bodyH = size * 0.7f;
        float legSwing = wp * 4;

        // 身体（黄色椭圆）
        paint.setColor(Color.YELLOW);
        canvas.drawOval(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/2, paint);

        // 头部
        float headR = size * 0.3f;
        canvas.drawCircle(cx, cy - bodyH/2 - headR/3, headR, paint);

        // 扁嘴（橙色椭圆）
        paint.setColor(Color.rgb(255, 165, 0));
        canvas.drawOval(cx - 8, cy - bodyH/2, cx + 8, cy - bodyH/2 + 6, paint);

        // 眼睛
        paint.setColor(Color.BLACK);
        canvas.drawCircle(cx - headR/3, cy - bodyH/2 - headR/3, 2, paint);
        canvas.drawCircle(cx + headR/3, cy - bodyH/2 - headR/3, 2, paint);

        // 脚蹼（橙色，交替迈步）
        paint.setStrokeWidth(3);
        canvas.drawLine(cx - 6 + legSwing, cy + bodyH/2, cx - 12 + legSwing, cy + bodyH/2 + 6, paint);
        canvas.drawLine(cx + 6 - legSwing, cy + bodyH/2, cx + 12 - legSwing, cy + bodyH/2 + 6, paint);
    }

    /**
     * 绘制狗 - 黄褐色，四足站立姿态
     */
    private void drawTanDog(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.8f;
        float bodyH = size * 0.6f;
        float legSwing = wp * 5;

        // 身体（黄褐色圆角矩形，横向）
        paint.setColor(Color.rgb(210, 180, 140));
        canvas.drawRoundRect(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/3, 10, 10, paint);

        // 头部（圆形）
        float headR = size * 0.3f;
        canvas.drawCircle(cx - bodyW/2 - headR/3, cy - bodyH/2, headR, paint);

        // 耳朵（下垂的三角形）
        paint.setColor(Color.rgb(180, 140, 100));
        drawTriangle(canvas, cx - bodyW/2 - headR, cy - bodyH/2 - headR/2,
                cx - bodyW/2 - headR + 5, cy - bodyH/2 + 5,
                cx - bodyW/2 - headR + 10, cy - bodyH/2 - headR/2, paint);

        // 眼睛
        paint.setColor(Color.BLACK);
        canvas.drawCircle(cx - bodyW/2 - headR/2, cy - bodyH/2 - 2, 3, paint);

        // 鼻子
        canvas.drawOval(cx - bodyW/2 - headR - 3, cy - bodyH/2 + 2,
                cx - bodyW/2 - headR + 3, cy - bodyH/2 + 6, paint);

        // 四条腿（交替迈步）
        paint.setColor(Color.rgb(210, 180, 140));
        canvas.drawRect(cx - bodyW/2 - 5 + legSwing, cy + bodyH/3, cx - bodyW/2 + 5 + legSwing, cy + bodyH/2 + 8, paint);
        canvas.drawRect(cx - bodyW/4 - legSwing, cy + bodyH/3, cx - bodyW/4 + 8 - legSwing, cy + bodyH/2 + 8, paint);
        canvas.drawRect(cx + bodyW/4 - 5 + legSwing, cy + bodyH/3, cx + bodyW/4 + 5 + legSwing, cy + bodyH/2 + 8, paint);
        canvas.drawRect(cx + bodyW/2 - 10 - legSwing, cy + bodyH/3, cx + bodyW/2 - legSwing, cy + bodyH/2 + 8, paint);

        // 尾巴（翘起）
        paint.setStrokeWidth(4);
        canvas.drawLine(cx + bodyW/2, cy - bodyH/4, cx + bodyW/2 + 10, cy - bodyH/2, paint);
    }

    /**
     * 绘制花白狗 - 白底、浅褐斑块、四足站立姿态
     */
    private void drawFlowerWhiteDog(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.8f;
        float bodyH = size * 0.6f;
        float legSwing = wp * 5;
        int white = Color.rgb(248, 246, 242);
        int patch = Color.rgb(185, 145, 110);
        int patchDark = Color.rgb(150, 115, 85);

        paint.setColor(white);
        canvas.drawRoundRect(cx - bodyW / 2, cy - bodyH / 2, cx + bodyW / 2, cy + bodyH / 3, 10, 10, paint);

        paint.setColor(patch);
        canvas.drawOval(cx - bodyW / 4, cy - bodyH / 3, cx + bodyW / 3, cy + bodyH / 8, paint);
        canvas.drawOval(cx + bodyW / 8, cy - bodyH / 5, cx + bodyW / 2 - 4, cy + bodyH / 6, paint);

        float headR = size * 0.3f;
        float headX = cx - bodyW / 2 - headR / 3;
        float headY = cy - bodyH / 2;
        paint.setColor(white);
        canvas.drawCircle(headX, headY, headR, paint);

        paint.setColor(patch);
        canvas.drawArc(headX - headR * 0.55f, headY - headR * 0.55f,
                headX + headR * 0.2f, headY + headR * 0.15f, 200, 110, true, paint);
        paint.setColor(patchDark);
        drawTriangle(canvas, headX - headR, headY - headR / 2,
                headX - headR + 5, headY - headR / 2 + 8,
                headX - headR + 10, headY - headR / 2, paint);

        paint.setColor(Color.BLACK);
        canvas.drawCircle(headX - headR / 2, headY - 2, 3, paint);
        canvas.drawOval(headX - headR - 3, headY + 2,
                headX - headR + 3, headY + 6, paint);

        paint.setColor(white);
        canvas.drawRect(cx - bodyW / 2 - 5 + legSwing, cy + bodyH / 3, cx - bodyW / 2 + 5 + legSwing, cy + bodyH / 2 + 8, paint);
        canvas.drawRect(cx - bodyW / 4 - legSwing, cy + bodyH / 3, cx - bodyW / 4 + 8 - legSwing, cy + bodyH / 2 + 8, paint);
        canvas.drawRect(cx + bodyW / 4 - 5 + legSwing, cy + bodyH / 3, cx + bodyW / 4 + 5 + legSwing, cy + bodyH / 2 + 8, paint);
        canvas.drawRect(cx + bodyW / 2 - 10 - legSwing, cy + bodyH / 3, cx + bodyW / 2 - legSwing, cy + bodyH / 2 + 8, paint);
        paint.setColor(patch);
        canvas.drawRect(cx - bodyW / 4 - legSwing, cy + bodyH / 2, cx - bodyW / 4 + 4 - legSwing, cy + bodyH / 2 + 8, paint);
        canvas.drawRect(cx + bodyW / 2 - 8 - legSwing, cy + bodyH / 2, cx + bodyW / 2 - 4 - legSwing, cy + bodyH / 2 + 8, paint);

        paint.setColor(patchDark);
        paint.setStrokeWidth(4);
        canvas.drawLine(cx + bodyW / 2, cy - bodyH / 4, cx + bodyW / 2 + 10, cy - bodyH / 2, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx + bodyW / 2 + 10, cy - bodyH / 2, 3, paint);
    }

    /**
     * 绘制橘白猫 - 橘色主色、白胸白爪、竖耳、翘尾
     */
    private void drawOrangeWhiteCat(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.75f;
        float bodyH = size * 0.5f;
        float legSwing = wp * 4;
        int orange = Color.rgb(232, 140, 50);
        int darkOrange = Color.rgb(196, 96, 28);
        int white = Color.rgb(252, 248, 240);

        paint.setColor(orange);
        canvas.drawRoundRect(cx - bodyW / 2, cy - bodyH / 2, cx + bodyW / 2, cy + bodyH / 3, 8, 8, paint);

        paint.setColor(white);
        canvas.drawOval(cx - bodyW / 4, cy - bodyH / 6, cx + bodyW / 5, cy + bodyH / 4, paint);

        float headR = size * 0.28f;
        float headX = cx - bodyW / 2 - headR / 4;
        float headY = cy - bodyH / 2;
        paint.setColor(orange);
        canvas.drawCircle(headX, headY, headR, paint);
        paint.setColor(white);
        canvas.drawOval(headX - headR * 0.35f, headY + headR * 0.05f, headX + headR * 0.5f, headY + headR * 0.55f, paint);

        paint.setColor(darkOrange);
        drawTriangle(canvas, headX - headR * 0.7f, headY - headR * 0.2f,
                headX - headR * 0.15f, headY - headR * 0.2f,
                headX - headR * 0.45f, headY - headR * 1.15f, paint);
        drawTriangle(canvas, headX + headR * 0.05f, headY - headR * 0.2f,
                headX + headR * 0.7f, headY - headR * 0.2f,
                headX + headR * 0.4f, headY - headR * 1.15f, paint);

        paint.setColor(Color.BLACK);
        canvas.drawCircle(headX - headR * 0.25f, headY - 2, 2.2f, paint);
        canvas.drawCircle(headX + headR * 0.2f, headY - 2, 2.2f, paint);
        canvas.drawCircle(headX, headY + headR * 0.25f, 1.8f, paint);

        paint.setColor(orange);
        canvas.drawRect(cx - bodyW / 2 - 2 + legSwing, cy + bodyH / 4, cx - bodyW / 2 + 5 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx - bodyW / 6 - legSwing, cy + bodyH / 4, cx - bodyW / 6 + 6 - legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 8 + legSwing, cy + bodyH / 4, cx + bodyW / 8 + 6 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 2 - 8 - legSwing, cy + bodyH / 4, cx + bodyW / 2 - 2 - legSwing, cy + bodyH / 2 + 6, paint);
        paint.setColor(white);
        canvas.drawRect(cx - bodyW / 2 + 1 + legSwing, cy + bodyH / 2 + 1, cx - bodyW / 2 + 4 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 2 - 6 - legSwing, cy + bodyH / 2 + 1, cx + bodyW / 2 - 3 - legSwing, cy + bodyH / 2 + 6, paint);

        paint.setColor(darkOrange);
        paint.setStrokeWidth(3);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(cx + bodyW / 2 - 2, cy - bodyH / 5, cx + bodyW / 2 + 10, cy - bodyH / 2 - 4, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /**
     * 绘制灰白狸花猫 - 灰褐条纹、白胸白爪、竖耳、翘尾
     */
    private void drawTabbyCat(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.75f;
        float bodyH = size * 0.5f;
        float legSwing = wp * 4;
        int grey = Color.rgb(120, 115, 108);
        int darkGrey = Color.rgb(72, 68, 62);
        int white = Color.rgb(248, 246, 242);

        paint.setColor(grey);
        canvas.drawRoundRect(cx - bodyW / 2, cy - bodyH / 2, cx + bodyW / 2, cy + bodyH / 3, 8, 8, paint);

        paint.setColor(white);
        canvas.drawOval(cx - bodyW / 4, cy - bodyH / 6, cx + bodyW / 5, cy + bodyH / 4, paint);

        paint.setColor(darkGrey);
        paint.setStrokeWidth(2);
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            float stripeX = cx - bodyW / 4 + i * bodyW / 5;
            canvas.drawLine(stripeX, cy - bodyH / 3, stripeX + 2, cy + bodyH / 5, paint);
        }
        paint.setStyle(Paint.Style.FILL);

        float headR = size * 0.28f;
        float headX = cx - bodyW / 2 - headR / 4;
        float headY = cy - bodyH / 2;
        paint.setColor(grey);
        canvas.drawCircle(headX, headY, headR, paint);
        paint.setColor(white);
        canvas.drawOval(headX - headR * 0.3f, headY + headR * 0.08f, headX + headR * 0.45f, headY + headR * 0.52f, paint);

        paint.setColor(darkGrey);
        paint.setStrokeWidth(1.5f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(headX - headR * 0.5f, headY - headR * 0.35f, headX - headR * 0.15f, headY - headR * 0.5f, paint);
        canvas.drawLine(headX + headR * 0.1f, headY - headR * 0.5f, headX + headR * 0.45f, headY - headR * 0.35f, paint);
        paint.setStyle(Paint.Style.FILL);

        drawTriangle(canvas, headX - headR * 0.7f, headY - headR * 0.2f,
                headX - headR * 0.15f, headY - headR * 0.2f,
                headX - headR * 0.45f, headY - headR * 1.15f, paint);
        drawTriangle(canvas, headX + headR * 0.05f, headY - headR * 0.2f,
                headX + headR * 0.7f, headY - headR * 0.2f,
                headX + headR * 0.4f, headY - headR * 1.15f, paint);

        paint.setColor(Color.BLACK);
        canvas.drawCircle(headX - headR * 0.25f, headY - 2, 2.2f, paint);
        canvas.drawCircle(headX + headR * 0.2f, headY - 2, 2.2f, paint);
        canvas.drawCircle(headX, headY + headR * 0.25f, 1.8f, paint);

        paint.setColor(grey);
        canvas.drawRect(cx - bodyW / 2 - 2 + legSwing, cy + bodyH / 4, cx - bodyW / 2 + 5 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx - bodyW / 6 - legSwing, cy + bodyH / 4, cx - bodyW / 6 + 6 - legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 8 + legSwing, cy + bodyH / 4, cx + bodyW / 8 + 6 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 2 - 8 - legSwing, cy + bodyH / 4, cx + bodyW / 2 - 2 - legSwing, cy + bodyH / 2 + 6, paint);
        paint.setColor(white);
        canvas.drawRect(cx - bodyW / 2 + 1 + legSwing, cy + bodyH / 2 + 1, cx - bodyW / 2 + 4 + legSwing, cy + bodyH / 2 + 6, paint);
        canvas.drawRect(cx + bodyW / 2 - 6 - legSwing, cy + bodyH / 2 + 1, cx + bodyW / 2 - 3 - legSwing, cy + bodyH / 2 + 6, paint);

        paint.setColor(darkGrey);
        paint.setStrokeWidth(3);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(cx + bodyW / 2 - 2, cy - bodyH / 5, cx + bodyW / 2 + 10, cy - bodyH / 2 - 4, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /**
     * 绘制羊 - 蓬松的白色卷毛，体型调整为比狗更大
     */
    private void drawSheep(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        // 身体主体（白色椭圆）- 增加宽度和高度以匹配新的 size
        float bodyW = size * 0.7f;
        float bodyH = size * 0.5f;
        float legSwing = wp * 4;

        paint.setColor(Color.WHITE);
        canvas.drawOval(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/2, paint);

        // 增加前后的蓬松感（用较大的圆圈修饰边缘，体现厚羊毛）
        canvas.drawCircle(cx - bodyW/2 + 8, cy, bodyH * 0.7f, paint);
        canvas.drawCircle(cx + bodyW/2 - 8, cy, bodyH * 0.7f, paint);
        // 顶部再加一团毛，显得更高大
        canvas.drawCircle(cx, cy - bodyH/2 + 5, bodyH * 0.6f, paint);

        // 头部（黑色或灰色）
        paint.setColor(Color.rgb(50, 50, 50));
        float headR = size * 0.23f; // 头部也相应调大
        float headX = cx - bodyW/2 - headR/2;
        float headY = cy - bodyH/4;
        canvas.drawCircle(headX, headY, headR, paint);

        // 羊角
        paint.setColor(Color.rgb(139, 69, 19));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3); // 加粗羊角
        canvas.drawArc(headX - headR - 5, headY - headR - 3,
                headX - headR + 7, headY - headR + 7, 0, 180, false, paint);
        canvas.drawArc(headX + headR - 10, headY - headR - 3,
                headX + headR - 2, headY - headR + 7, 0, 180, false, paint);
        paint.setStyle(Paint.Style.FILL);

        // 眼睛
        paint.setColor(Color.WHITE);
        canvas.drawCircle(headX - 4, headY - 2, 2, paint);

        // 四条腿（黑色，交替迈步）
        paint.setColor(Color.BLACK);
        float legH = size * 0.28f;
        float legW = size * 0.08f;
        canvas.drawRect(cx - bodyW/3 + legSwing, cy + bodyH/2 - 5, cx - bodyW/3 + legW + legSwing, cy + bodyH/2 + legH, paint);
        canvas.drawRect(cx - bodyW/6 - legSwing, cy + bodyH/2 - 5, cx - bodyW/6 + legW - legSwing, cy + bodyH/2 + legH, paint);
        canvas.drawRect(cx + bodyW/6 + legSwing, cy + bodyH/2 - 5, cx + bodyW/6 + legW + legSwing, cy + bodyH/2 + legH, paint);
        canvas.drawRect(cx + bodyW/3 - legW - legSwing, cy + bodyH/2 - 5, cx + bodyW/3 - legSwing, cy + bodyH/2 + legH, paint);
    }

    /**
     * 绘制牛 - 黑白花色 + 牛角
     */
    private void drawCow(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.75f;
        float bodyH = size * 0.55f;
        float legSwing = wp * 3.5f;

        // 身体（白色圆角矩形）
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/2, 15, 15, paint);

        // 黑色斑点
        paint.setColor(Color.BLACK);
        canvas.drawOval(cx - bodyW/4, cy - bodyH/4, cx, cy, paint);
        canvas.drawCircle(cx + bodyW/3, cy + bodyH/4, size * 0.08f, paint);

        // 头部
        paint.setColor(Color.WHITE);
        float headR = size * 0.28f;
        canvas.drawCircle(cx - bodyW/2 - headR/2, cy - bodyH/4, headR, paint);

        // 牛角（白色弯曲）
        paint.setColor(Color.rgb(240, 240, 200));
        canvas.drawArc(cx - bodyW/2 - headR - 8, cy - bodyH/4 - headR,
                cx - bodyW/2 - headR + 8, cy - bodyH/4 - headR + 15, 30, 120, false, paint);
        canvas.drawArc(cx - bodyW/2 - headR/2 - 8, cy - bodyH/4 - headR,
                cx - bodyW/2 - headR/2 + 8, cy - bodyH/4 - headR + 15, 30, 120, false, paint);

        // 鼻子（粉色）
        paint.setColor(Color.rgb(255, 180, 180));
        canvas.drawOval(cx - bodyW/2 - headR - 5, cy - bodyH/4 + 5,
                cx - bodyW/2 - headR + 5, cy - bodyH/4 + 12, paint);

        // 眼睛
        paint.setColor(Color.BLACK);
        canvas.drawCircle(cx - bodyW/2 - headR/2 - 3, cy - bodyH/4 - 3, 3, paint);

        // 四条腿（交替迈步）
        paint.setColor(Color.WHITE);
        canvas.drawRect(cx - bodyW/2 - 5 + legSwing, cy + bodyH/2, cx - bodyW/2 + 8 + legSwing, cy + bodyH/2 + 15, paint);
        canvas.drawRect(cx - bodyW/4 - legSwing, cy + bodyH/2, cx - bodyW/4 + 10 - legSwing, cy + bodyH/2 + 15, paint);
        canvas.drawRect(cx + bodyW/4 - 8 + legSwing, cy + bodyH/2, cx + bodyW/4 + 5 + legSwing, cy + bodyH/2 + 15, paint);
        canvas.drawRect(cx + bodyW/2 - 10 - legSwing, cy + bodyH/2, cx + bodyW/2 - legSwing, cy + bodyH/2 + 15, paint);

        // 尾巴
        paint.setStrokeWidth(3);
        canvas.drawLine(cx + bodyW/2, cy, cx + bodyW/2 + 12, cy + 10, paint);
    }

    /**
     * 绘制马 - 棕色身体 + 鬃毛 + 长脸
     */
    private void drawHorse(Canvas canvas, Paint paint, float cx, float cy, float wp) {
        float bodyW = size * 0.8f;
        float bodyH = size * 0.5f;
        float legSwing = wp * 4.5f;

        // 身体（棕色圆角矩形）
        paint.setColor(Color.rgb(139, 69, 19));
        canvas.drawRoundRect(cx - bodyW/2, cy - bodyH/2, cx + bodyW/2, cy + bodyH/2, 12, 12, paint);

        // 【重新设计】头部 - 使用 Path 绘制更真实的马头侧面轮廓
        float headCenterX = cx - bodyW/2 - size * 0.15f;
        float headCenterY = cy - bodyH/2 - size * 0.05f;
        float headScale = size * 0.35f;

        paint.setColor(Color.rgb(139, 69, 19));
        android.graphics.Path horseHead = new android.graphics.Path();

        // 马头侧面轮廓（从后脑勺到鼻尖）
        horseHead.moveTo(headCenterX - headScale * 0.3f, headCenterY - headScale * 0.4f); // 后脑勺顶部
        horseHead.lineTo(headCenterX + headScale * 0.5f, headCenterY - headScale * 0.6f); // 头顶
        horseHead.lineTo(headCenterX + headScale * 0.9f, headCenterY - headScale * 0.3f); // 前额
        horseHead.lineTo(headCenterX + headScale * 1.1f, headCenterY + headScale * 0.1f); // 鼻梁
        horseHead.lineTo(headCenterX + headScale * 1.0f, headCenterY + headScale * 0.4f); // 鼻尖
        horseHead.lineTo(headCenterX + headScale * 0.7f, headCenterY + headScale * 0.5f); // 嘴部
        horseHead.lineTo(headCenterX + headScale * 0.3f, headCenterY + headScale * 0.45f); // 下颚
        horseHead.lineTo(headCenterX - headScale * 0.2f, headCenterY + headScale * 0.3f); // 喉咙
        horseHead.lineTo(headCenterX - headScale * 0.3f, headCenterY - headScale * 0.2f); // 颈部连接
        horseHead.close();

        canvas.drawPath(horseHead, paint);

        // 【修正】鬃毛 - 从头顶到颈部的长发
        paint.setColor(Color.BLACK);
        paint.setStrokeWidth(3);
        for (int i = 0; i < 5; i++) {
            float startX = headCenterX + headScale * 0.1f + i * 3;
            float startY = headCenterY - headScale * 0.3f + i * 8;
            float endX = startX - 8;
            float endY = startY + 15;
            canvas.drawLine(startX, startY, endX, endY, paint);
        }

        // 【修正】耳朵 - 竖立在头顶
        paint.setColor(Color.rgb(139, 69, 19));
        paint.setStyle(Paint.Style.FILL);
        // 左耳（靠近观察者）
        android.graphics.Path ear1 = new android.graphics.Path();
        ear1.moveTo(headCenterX + headScale * 0.2f, headCenterY - headScale * 0.5f);
        ear1.lineTo(headCenterX + headScale * 0.25f, headCenterY - headScale * 0.85f);
        ear1.lineTo(headCenterX + headScale * 0.35f, headCenterY - headScale * 0.5f);
        canvas.drawPath(ear1, paint);

        // 右耳（远侧）
        android.graphics.Path ear2 = new android.graphics.Path();
        ear2.moveTo(headCenterX + headScale * 0.45f, headCenterY - headScale * 0.55f);
        ear2.lineTo(headCenterX + headScale * 0.5f, headCenterY - headScale * 0.85f);
        ear2.lineTo(headCenterX + headScale * 0.6f, headCenterY - headScale * 0.55f);
        canvas.drawPath(ear2, paint);

        // 【修正】眼睛 - 大而明亮
        paint.setColor(Color.BLACK);
        canvas.drawCircle(headCenterX + headScale * 0.55f, headCenterY - headScale * 0.15f, 3, paint);
        // 眼睛高光
        paint.setColor(Color.WHITE);
        canvas.drawCircle(headCenterX + headScale * 0.57f, headCenterY - headScale * 0.17f, 1, paint);

        // 【修正】鼻孔
        paint.setColor(Color.BLACK);
        canvas.drawCircle(headCenterX + headScale * 0.95f, headCenterY + headScale * 0.15f, 2, paint);

        // 【修正】嘴巴线条
        paint.setStrokeWidth(2);
        canvas.drawLine(headCenterX + headScale * 0.7f, headCenterY + headScale * 0.35f,
                headCenterX + headScale * 0.95f, headCenterY + headScale * 0.38f, paint);

        // 四条腿（修长，交替迈步）
        paint.setColor(Color.rgb(139, 69, 19));
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(1);
        canvas.drawRect(cx - bodyW/2 - 5 + legSwing, cy + bodyH/2, cx - bodyW/2 + 6 + legSwing, cy + bodyH/2 + 18, paint);
        canvas.drawRect(cx - bodyW/4 - legSwing, cy + bodyH/2, cx - bodyW/4 + 8 - legSwing, cy + bodyH/2 + 18, paint);
        canvas.drawRect(cx + bodyW/4 - 6 + legSwing, cy + bodyH/2, cx + bodyW/4 + 5 + legSwing, cy + bodyH/2 + 18, paint);
        canvas.drawRect(cx + bodyW/2 - 8 - legSwing, cy + bodyH/2, cx + bodyW/2 - legSwing, cy + bodyH/2 + 18, paint);

        // 尾巴 - 更飘逸的长发
        paint.setStrokeWidth(4);
        canvas.drawLine(cx + bodyW/2, cy - bodyH/4, cx + bodyW/2 + 15, cy + bodyH/4, paint);
        paint.setStrokeWidth(3);
        canvas.drawLine(cx + bodyW/2 + 2, cy - bodyH/4 + 5, cx + bodyW/2 + 18, cy + bodyH/4 + 5, paint);
        paint.setStrokeWidth(2);
        canvas.drawLine(cx + bodyW/2 + 4, cy - bodyH/4 + 10, cx + bodyW/2 + 20, cy + bodyH/4 + 10, paint);
    }

    // 辅助方法：画三角形
    private void drawTriangle(Canvas canvas, float x1, float y1, float x2, float y2, float x3, float y3, Paint paint) {
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        canvas.drawPath(path, paint);
    }

    /**
     * 检测触摸点是否命中 NPC
     */
    public boolean isTouched(float touchWorldX, float touchWorldY) {
        float dx = touchWorldX - (x + size / 2f);
        float dy = touchWorldY - (y + size / 2f);
        return Math.sqrt(dx * dx + dy * dy) < size;
    }
}