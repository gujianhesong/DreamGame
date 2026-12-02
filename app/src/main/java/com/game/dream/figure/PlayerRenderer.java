package com.game.dream.figure;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.game.dream.bean.EquipItemInfo;
import com.game.dream.item.EquipmentItem;
import com.game.dream.system.ItemSystem;

/**
 * Renderer for player character - handles all drawing logic
 */
public class PlayerRenderer {

    /** 身形比例（相对原稿，×scale 像素） */
    private static final float FIG_LEG_TOP = 18f;
    private static final float FIG_LEG_BOTTOM = 30f;
    private static final float FIG_SHOE_TOP = 28f;
    private static final float FIG_SHOE_BOTTOM = 31f;
    private static final float FIG_ROBE_TOP = -11f;
    private static final float FIG_ROBE_BOTTOM = 22f;
    private static final float FIG_ROBE_HEM = 24f;
    private static final float FIG_ROBE_SHADOW_B = 23f;
    private static final float FIG_HEAD_CY = -17.5f;

    private Player player;

    public PlayerRenderer(Player player) {
        this.player = player;
    }

    public void draw(Canvas canvas, int offsetX, int offsetY) {
        // Check if should blink when invincible
        if (player.isCurrentlyInvincible()) {
            long currentTime = System.currentTimeMillis();
            long timeLeft = player.getInvincibleEndTime() - currentTime;

            // Blink rapidly in the first second, then slower
            int blinkInterval = timeLeft > 1000 ? 100 : 50;
            if ((currentTime / blinkInterval) % 2 == 0) {
                return; // Skip drawing this frame (blink effect)
            }
        }

        // Draw dash trail (afterimages) before the main player
        if (player.isDashing()) {
            drawDashTrail(canvas, offsetX, offsetY);
            // 冲刺无敌帧金色护盾
            if (player.isDashInvincible()) {
                drawDashIFrameShield(canvas, offsetX, offsetY);
            }
        }

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        float screenX = player.getX() + offsetX + player.getHitVibrationX();
        float screenY = player.getY() + offsetY + player.getHitVibrationY();
        float scale = player.getSize() / 40f;

        // Calculate animation parameters based on state
        boolean isMoving = player.isMoving();
        boolean isAttacking = player.isAttacking();
        int walkCycle = player.getWalkCycle();
        int facingDirection = player.getFacingDirection();
        int size = player.getSize();
        float attackProgress = player.getAttackAnimationProgress();

        float bobOffset, legOffset, armSwing, breathScale;

        if (isAttacking) {
            // Attack animation overrides walking
            bobOffset = 0;
            legOffset = 0;
            breathScale = 1.0f;

            // Arm swing based on attack phase
            if (attackProgress < 0.3f) {
                // Wind-up phase: pull arm back
                armSwing = -20 * scale * (attackProgress / 0.3f);
            } else if (attackProgress < 0.5f) {
                // Strike phase: swing forward quickly
                float strikeProgress = (attackProgress - 0.3f) / 0.2f;
                armSwing = -20 * scale + 60 * scale * strikeProgress;
            } else {
                // Recovery phase: return to normal
                float recoveryProgress = (attackProgress - 0.5f) / 0.5f;
                armSwing = 40 * scale * (1 - recoveryProgress);
            }
        } else if (isMoving) {
            // Walking animation
            bobOffset = (float) Math.sin(walkCycle * Math.PI / 30) * 2 * scale;
            legOffset = (float) Math.sin(walkCycle * Math.PI / 15) * 3 * scale;
            armSwing = (float) Math.sin(walkCycle * Math.PI / 15) * 4 * scale;
            breathScale = 1.0f;
        } else {
            // Idle animation - breathing effect
            bobOffset = (float) Math.sin(walkCycle * Math.PI / 60) * 1 * scale;
            legOffset = 0;
            armSwing = (float) Math.sin(walkCycle * Math.PI / 60) * 1.5f * scale;
            breathScale = 1.0f + (float) Math.sin(walkCycle * Math.PI / 60) * 0.02f;
        }

        // Draw mystical aura/glow around character (pulsing effect)
        float auraPulse = (float) Math.sin(walkCycle * Math.PI / 40) * 0.1f + 0.4f;
        paint.setColor(Color.argb((int) (auraPulse * 100), 100, 181, 246));
        canvas.drawCircle(screenX, screenY - 5 * scale + bobOffset * 0.5f, size * 0.65f * breathScale, paint);

        switch (facingDirection) {
            case 0: // Facing DOWN
                drawFacingDown(canvas, paint, screenX, screenY, scale, bobOffset, legOffset, armSwing, breathScale, isMoving, isAttacking, attackProgress);
                break;
            case 1: // Facing UP
                drawFacingUp(canvas, paint, screenX, screenY, scale, bobOffset, legOffset, armSwing, breathScale, isMoving, isAttacking, attackProgress);
                break;
            case 2: // Facing LEFT
                drawFacingLeft(canvas, paint, screenX, screenY, scale, bobOffset, legOffset, armSwing, breathScale, isMoving, isAttacking, attackProgress);
                break;
            case 3: // Facing RIGHT
                drawFacingRight(canvas, paint, screenX, screenY, scale, bobOffset, legOffset, armSwing, breathScale, isMoving, isAttacking, attackProgress);
                break;
        }

        // Draw attack effect (sword slash)
        if (isAttacking) {
            drawAttackEffect(canvas, paint, screenX, screenY, scale, facingDirection, attackProgress);
        }

        // Floating energy particles (always animated)
        drawEnergyParticles(canvas, paint, screenX, screenY, scale, isMoving);

        // Draw dash speed lines effect
        if (player.isDashing()) {
            drawDashSpeedLines(canvas, paint, screenX, screenY, scale);
        }
    }

    /**
     * Draw dash trail (afterimages)
     */
    private void drawDashTrail(Canvas canvas, int offsetX, int offsetY) {
        java.util.List<Player.DashTrailPoint> trail = player.getDashTrail();
        if (trail == null || trail.isEmpty()) return;

        Paint trailPaint = new Paint();
        trailPaint.setAntiAlias(true);

        long currentTime = System.currentTimeMillis();
        int size = player.getSize();
        boolean isIFrame = player.isDashInvincible();

        for (int i = 0; i < trail.size(); i++) {
            Player.DashTrailPoint point = trail.get(i);
            float trailX = point.x + offsetX;
            float trailY = point.y + offsetY;

            // Fade based on age and position in trail
            float ageRatio = (float)(currentTime - point.timestamp) / 300f; // 300ms fade
            float indexRatio = (float)(i + 1) / trail.size();
            int alpha = (int) (Math.max(0, 1.0f - ageRatio) * indexRatio * 120);

            if (alpha <= 0) continue;

            // 无敌帧时残影为金色，否则为蓝色
            if (isIFrame) {
                trailPaint.setColor(Color.argb(alpha, 255, 215, 0));
            } else {
                trailPaint.setColor(Color.argb(alpha, 100, 181, 246));
            }
            canvas.drawCircle(trailX, trailY - 5, size * 0.5f * indexRatio, trailPaint);

            // Inner glow
            if (isIFrame) {
                trailPaint.setColor(Color.argb(alpha / 2, 255, 245, 150));
            } else {
                trailPaint.setColor(Color.argb(alpha / 2, 200, 230, 255));
            }
            canvas.drawCircle(trailX, trailY - 5, size * 0.3f * indexRatio, trailPaint);
        }
    }

    /**
     * Draw golden shield effect during dash i-frames
     */
    private void drawDashIFrameShield(Canvas canvas, int offsetX, int offsetY) {
        float screenX = player.getX() + offsetX;
        float screenY = player.getY() + offsetY;
        float scale = player.getSize() / 40f;
        int size = player.getSize();

        Paint shieldPaint = new Paint();
        shieldPaint.setAntiAlias(true);

        // 金色脉冲护盾
        long time = System.currentTimeMillis();
        float pulse = 1.0f + 0.15f * (float) Math.sin(time / 80.0);

        shieldPaint.setColor(Color.argb(100, 255, 215, 0));
        shieldPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(screenX, screenY - 5, size * 0.7f * pulse, shieldPaint);

        // 外圈金色描边
        shieldPaint.setStyle(Paint.Style.STROKE);
        shieldPaint.setStrokeWidth(3 * scale);
        shieldPaint.setColor(Color.argb(180, 255, 235, 59));
        canvas.drawCircle(screenX, screenY - 5, size * 0.7f * pulse, shieldPaint);

        shieldPaint.setStyle(Paint.Style.FILL);
    }

    /**
     * Draw speed lines during dash
     */
    private void drawDashSpeedLines(Canvas canvas, Paint paint, float cx, float cy, float scale) {
        paint.setAntiAlias(true);
        int dashDirection = player.getFacingDirection();
        int walkCycle = player.getWalkCycle();

        // Draw 4 speed lines behind the player
        for (int i = 0; i < 4; i++) {
            float offset = (i - 1.5f) * 8 * scale;
            // Use walkCycle for deterministic animation
            float lineLength = (15 + ((walkCycle + i * 7) % 10)) * scale;
            int alpha = 100 + ((walkCycle + i * 13) % 80);

            paint.setColor(Color.argb(alpha, 200, 230, 255));
            paint.setStrokeWidth(2 * scale);

            float startX, startY, endX, endY;

            switch (dashDirection) {
                case 0: // Down - lines above
                    startX = cx + offset;
                    startY = cy - 20 * scale - i * 5 * scale;
                    endX = cx + offset;
                    endY = startY - lineLength;
                    break;
                case 1: // Up - lines below
                    startX = cx + offset;
                    startY = cy + 20 * scale + i * 5 * scale;
                    endX = cx + offset;
                    endY = startY + lineLength;
                    break;
                case 2: // Left - lines to right
                    startX = cx + 20 * scale + i * 5 * scale;
                    startY = cy + offset;
                    endX = startX + lineLength;
                    endY = cy + offset;
                    break;
                case 3: // Right - lines to left
                    startX = cx - 20 * scale - i * 5 * scale;
                    startY = cy + offset;
                    endX = startX - lineLength;
                    endY = cy + offset;
                    break;
                default:
                    continue;
            }

            canvas.drawLine(startX, startY, endX, endY, paint);
        }
        paint.setStrokeWidth(1);
    }

// ... existing code ...

    private void drawFacingDown(Canvas canvas, Paint paint, float cx, float cy, float scale,
                                float bobOffset, float legOffset, float armSwing, float breathScale,
                                boolean isMoving, boolean isAttacking, float attackProgress) {
        // Reset paint to ensure clean state
        paint.reset();
        paint.setAntiAlias(true);

        // === LEGS ===
        if (isMoving && !isAttacking) {
            // Walking - legs move
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset + legOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset - legOffset, paint);

            // Shoes
            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset + legOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset + legOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset - legOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset - legOffset,
                    2 * scale, 2 * scale, paint);
        } else {
            // Idle or attacking - standing still
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);

            // Shoes
            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
        }

        // === BODY (Robes) with breathing effect ===
        Path robeBody = new Path();
        robeBody.moveTo(cx - 12 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 12 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 14 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.quadTo(cx, cy + FIG_ROBE_HEM * scale + bobOffset, cx - 14 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.close();

        paint.setColor(Color.rgb(255, 255, 255));
        canvas.drawPath(robeBody, paint);

        // Robe shadow
        Path robeShadow = new Path();
        robeShadow.moveTo(cx - 12 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeShadow.lineTo(cx, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeShadow.lineTo(cx, cy + FIG_ROBE_SHADOW_B * scale + bobOffset);
        robeShadow.lineTo(cx - 14 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeShadow.close();

        paint.setColor(Color.argb(30, 0, 0, 100));
        canvas.drawPath(robeShadow, paint);

        // Blue sash/belt
        paint.setColor(Color.rgb(30, 136, 229));
        canvas.drawRect(cx - 13 * scale * breathScale, cy + 2 * scale + bobOffset,
                cx + 13 * scale * breathScale, cy + 5 * scale + bobOffset, paint);

        // Sash knot
        paint.setColor(Color.rgb(25, 118, 210));
        canvas.drawCircle(cx, cy + 3.5f * scale + bobOffset, 2.5f * scale, paint);

        // === ARMS with attack animation ===
        if (isAttacking) {
            // Attack pose - arms extended forward
            float rightArmExtend = 0;
            if (attackProgress >= 0.3f && attackProgress <= 0.5f) {
                // Strike phase - extend arm forward
                float strikeProgress = (attackProgress - 0.3f) / 0.2f;
                rightArmExtend = 15 * scale * strikeProgress;
            } else if (attackProgress > 0.5f) {
                // Recovery - return arm
                float recoveryProgress = (attackProgress - 0.5f) / 0.5f;
                rightArmExtend = 15 * scale * (1 - recoveryProgress);
            }

            // Left arm (slightly back for balance)
            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 16 * scale, cy + 2 * scale + bobOffset,
                    cx - 14 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 11 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            // Right arm (attacking arm)
            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 18 * scale + rightArmExtend, cy + 2 * scale + bobOffset,
                    cx + 16 * scale + rightArmExtend, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 13 * scale + rightArmExtend, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 14 * scale, cy + 2 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            drawSwordInHand(canvas, paint, cx + 14 * scale + rightArmExtend, cy + 8 * scale + bobOffset, scale, isAttacking ? attackProgress : 0.5f);
        } else if (isMoving) {
            // Walking - arms swing
            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 18 * scale + armSwing, cy + 5 * scale + bobOffset,
                    cx - 15 * scale + armSwing * 0.5f, cy + 12 * scale + bobOffset);
            leftArm.lineTo(cx - 12 * scale + armSwing * 0.5f, cy + 11 * scale + bobOffset);
            leftArm.quadTo(cx - 13 * scale, cy + 5 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 18 * scale - armSwing, cy + 5 * scale + bobOffset,
                    cx + 15 * scale - armSwing * 0.5f, cy + 12 * scale + bobOffset);
            rightArm.lineTo(cx + 12 * scale - armSwing * 0.5f, cy + 11 * scale + bobOffset);
            rightArm.quadTo(cx + 13 * scale, cy + 5 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 15 * scale - armSwing * 0.5f;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Idle pose
        } else {
            // Idle - arms at sides with gentle sway
            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 16 * scale, cy + 2 * scale + bobOffset + armSwing * 0.3f,
                    cx - 14 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 11 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 16 * scale, cy + 2 * scale + bobOffset - armSwing * 0.3f,
                    cx + 14 * scale, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 11 * scale, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 12 * scale, cy + 2 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 14 * scale - armSwing * 0.3f;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Idle pose
        }

        // === HEAD（沿用改版前正面造型）===
        Path hair = new Path();
        hair.moveTo(cx - 9 * scale * breathScale, cy - 17 * scale + bobOffset * 0.5f);
        hair.quadTo(cx - 11 * scale, cy - 23 * scale + bobOffset * 0.3f, cx - 7 * scale, cy - 25 * scale + bobOffset * 0.3f);
        hair.quadTo(cx, cy - 27 * scale + bobOffset * 0.3f, cx + 7 * scale, cy - 25 * scale + bobOffset * 0.3f);
        hair.quadTo(cx + 11 * scale, cy - 23 * scale + bobOffset * 0.3f, cx + 9 * scale * breathScale, cy - 17 * scale + bobOffset * 0.5f);
        hair.quadTo(cx + 8 * scale, cy - 14 * scale + bobOffset * 0.5f, cx + 7 * scale, cy - 12 * scale + bobOffset * 0.5f);
        hair.lineTo(cx + 6 * scale, cy - 14 * scale + bobOffset * 0.5f);
        hair.quadTo(cx + 4 * scale, cy - 16 * scale + bobOffset * 0.3f, cx, cy - 16 * scale + bobOffset * 0.3f);
        hair.quadTo(cx - 4 * scale, cy - 16 * scale + bobOffset * 0.3f, cx - 6 * scale, cy - 14 * scale + bobOffset * 0.5f);
        hair.lineTo(cx - 7 * scale, cy - 12 * scale + bobOffset * 0.5f);
        hair.quadTo(cx - 8 * scale, cy - 14 * scale + bobOffset * 0.5f, cx - 9 * scale * breathScale, cy - 17 * scale + bobOffset * 0.5f);
        hair.close();

        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(Color.rgb(33, 33, 33));
        canvas.drawPath(hair, paint);

        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(Color.rgb(255, 224, 178));
        canvas.drawCircle(cx, cy - 15 * scale + bobOffset * 0.5f, 9 * scale * breathScale, paint);

        Path hairHighlight = new Path();
        hairHighlight.moveTo(cx - 5 * scale, cy - 23 * scale + bobOffset * 0.3f);
        hairHighlight.quadTo(cx, cy - 25 * scale + bobOffset * 0.3f, cx + 5 * scale, cy - 23 * scale + bobOffset * 0.3f);
        hairHighlight.quadTo(cx, cy - 22 * scale + bobOffset * 0.3f, cx - 5 * scale, cy - 23 * scale + bobOffset * 0.3f);

        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(Color.argb(80, 255, 255, 255));
        canvas.drawPath(hairHighlight, paint);

        int walkCycle = player.getWalkCycle();
        if (!isMoving && !isAttacking && (walkCycle % 120 < 115)) {
            paint.setColor(Color.rgb(33, 33, 33));
            canvas.drawCircle(cx - 3.5f * scale, cy - 15 * scale + bobOffset * 0.5f, 1.5f * scale, paint);
            canvas.drawCircle(cx + 3.5f * scale, cy - 15 * scale + bobOffset * 0.5f, 1.5f * scale, paint);

            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx - 3 * scale, cy - 15.5f * scale + bobOffset * 0.5f, 0.7f * scale, paint);
            canvas.drawCircle(cx + 4 * scale, cy - 15.5f * scale + bobOffset * 0.5f, 0.7f * scale, paint);
        } else if (!isMoving && !isAttacking) {
            paint.setStrokeWidth(1.5f * scale);
            paint.setColor(Color.rgb(33, 33, 33));
            canvas.drawLine(cx - 5 * scale, cy - 15 * scale + bobOffset * 0.5f,
                    cx - 2 * scale, cy - 15 * scale + bobOffset * 0.5f, paint);
            canvas.drawLine(cx + 2 * scale, cy - 15 * scale + bobOffset * 0.5f,
                    cx + 5 * scale, cy - 15 * scale + bobOffset * 0.5f, paint);
            paint.setStrokeWidth(1);
        } else {
            paint.setColor(Color.rgb(33, 33, 33));
            canvas.drawCircle(cx - 3.5f * scale, cy - 15 * scale + bobOffset * 0.5f, 1.5f * scale, paint);
            canvas.drawCircle(cx + 3.5f * scale, cy - 15 * scale + bobOffset * 0.5f, 1.5f * scale, paint);

            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx - 3 * scale, cy - 15.5f * scale + bobOffset * 0.5f, 0.7f * scale, paint);
            canvas.drawCircle(cx + 4 * scale, cy - 15.5f * scale + bobOffset * 0.5f, 0.7f * scale, paint);
        }

        paint.setStrokeWidth(1.5f * scale);
        paint.setColor(Color.rgb(33, 33, 33));
        canvas.drawLine(cx - 5 * scale, cy - 17.5f * scale + bobOffset * 0.5f,
                cx - 2 * scale, cy - 18 * scale + bobOffset * 0.5f, paint);
        canvas.drawLine(cx + 2 * scale, cy - 18 * scale + bobOffset * 0.5f,
                cx + 5 * scale, cy - 17.5f * scale + bobOffset * 0.5f, paint);
        paint.setStrokeWidth(1);

        paint.setStrokeWidth(1.2f * scale);
        paint.setColor(Color.rgb(200, 100, 100));
        canvas.drawArc(cx - 3 * scale, cy - 12 * scale + bobOffset * 0.5f,
                cx + 3 * scale, cy - 9 * scale + bobOffset * 0.5f,
                200, 140, false, paint);
        paint.setStrokeWidth(1);

        paint.setColor(Color.rgb(76, 175, 80));
        canvas.drawCircle(cx + 8.5f * scale, cy - 18.5f * scale + bobOffset * 0.3f, 1.5f * scale, paint);
    }

// ... existing code ...

    private void drawFacingUp(Canvas canvas, Paint paint, float cx, float cy, float scale,
                              float bobOffset, float legOffset, float armSwing, float breathScale,
                              boolean isMoving, boolean isAttacking, float attackProgress) {
        // Reset paint to ensure clean state
        paint.reset();
        paint.setAntiAlias(true);

        // Similar structure - implement idle animations for back view
        if (isMoving && !isAttacking) {
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset + legOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset - legOffset, paint);

            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset + legOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset + legOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset - legOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset - legOffset,
                    2 * scale, 2 * scale, paint);
        } else {
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);

            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
        }

        // Body with breathing
        Path robeBody = new Path();
        robeBody.moveTo(cx - 12 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 12 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 14 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.quadTo(cx, cy + FIG_ROBE_HEM * scale + bobOffset, cx - 14 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.close();

        paint.setColor(Color.rgb(255, 255, 255));
        canvas.drawPath(robeBody, paint);

        // Back detail
        paint.setColor(Color.argb(20, 0, 0, 100));
        canvas.drawLine(cx, cy + FIG_ROBE_TOP * scale + bobOffset, cx, cy + FIG_ROBE_BOTTOM * scale + bobOffset, paint);

        // Blue sash
        paint.setColor(Color.rgb(30, 136, 229));
        canvas.drawRect(cx - 13 * scale * breathScale, cy + 2 * scale + bobOffset,
                cx + 13 * scale * breathScale, cy + 5 * scale + bobOffset, paint);

        paint.setColor(Color.rgb(25, 118, 210));
        canvas.drawCircle(cx, cy + 3.5f * scale + bobOffset, 2.5f * scale, paint);

        // Arms with attack animation
        if (isAttacking) {
            float rightArmExtend = 0;
            if (attackProgress >= 0.3f && attackProgress <= 0.5f) {
                float strikeProgress = (attackProgress - 0.3f) / 0.2f;
                rightArmExtend = 15 * scale * strikeProgress;
            } else if (attackProgress > 0.5f) {
                float recoveryProgress = (attackProgress - 0.5f) / 0.5f;
                rightArmExtend = 15 * scale * (1 - recoveryProgress);
            }

            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 16 * scale, cy + 2 * scale + bobOffset,
                    cx - 14 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 11 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 18 * scale + rightArmExtend, cy + 2 * scale + bobOffset,
                    cx + 16 * scale + rightArmExtend, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 13 * scale + rightArmExtend, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 14 * scale, cy + 2 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            drawSwordInHand(canvas, paint, cx + 14 * scale + rightArmExtend, cy + 8 * scale + bobOffset, scale, isAttacking ? attackProgress : 0.5f);
        } else if (isMoving) {
            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 18 * scale + armSwing, cy + 5 * scale + bobOffset,
                    cx - 15 * scale + armSwing * 0.5f, cy + 12 * scale + bobOffset);
            leftArm.lineTo(cx - 12 * scale + armSwing * 0.5f, cy + 11 * scale + bobOffset);
            leftArm.quadTo(cx - 13 * scale, cy + 5 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 18 * scale - armSwing, cy + 5 * scale + bobOffset,
                    cx + 15 * scale - armSwing * 0.5f, cy + 12 * scale + bobOffset);
            rightArm.lineTo(cx + 12 * scale - armSwing * 0.5f, cy + 11 * scale + bobOffset);
            rightArm.quadTo(cx + 13 * scale, cy + 5 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 15 * scale - armSwing * 0.5f;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Walking pose
        } else {
            Path leftArm = new Path();
            leftArm.moveTo(cx - 12 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 16 * scale, cy + 2 * scale + bobOffset + armSwing * 0.3f,
                    cx - 14 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 11 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset,
                    cx - 10 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 12 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 16 * scale, cy + 2 * scale + bobOffset - armSwing * 0.3f,
                    cx + 14 * scale, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 11 * scale, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 12 * scale, cy + 2 * scale + bobOffset,
                    cx + 10 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 14 * scale;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Idle pose
        }

        // Head (back view)：后脑勺整片头发，避免露出头皮
        float headCy = cy + FIG_HEAD_CY * scale + bobOffset * 0.5f;
        float headR = 9 * scale * breathScale;
        float hairBob = bobOffset * 0.3f;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(33, 33, 33));

        canvas.drawCircle(cx, headCy, headR * 1.02f, paint);

        Path hair = new Path();
        hair.moveTo(cx - headR * 1.2f, headCy - headR * 0.35f + hairBob);
        hair.quadTo(cx, headCy - headR * 1.65f + hairBob, cx + headR * 1.2f, headCy - headR * 0.35f + hairBob);
        hair.lineTo(cx + headR * 1.22f, headCy + headR * 1.15f + hairBob);
        hair.quadTo(cx, headCy + headR * 0.95f + hairBob, cx - headR * 1.22f, headCy + headR * 1.15f + hairBob);
        hair.close();
        canvas.drawPath(hair, paint);

        paint.setStrokeWidth(3 * scale);
        canvas.drawLine(cx - headR * 0.55f, headCy - headR * 0.05f + hairBob,
                cx - headR * 0.65f, headCy + headR * 1.05f + hairBob, paint);
        canvas.drawLine(cx, headCy - headR * 0.05f + hairBob,
                cx, headCy + headR * 1.2f + hairBob, paint);
        canvas.drawLine(cx + headR * 0.55f, headCy - headR * 0.05f + hairBob,
                cx + headR * 0.65f, headCy + headR * 1.05f + hairBob, paint);
        paint.setStrokeWidth(1);
    }

// ... existing code ...

    private void drawFacingLeft(Canvas canvas, Paint paint, float cx, float cy, float scale,
                                float bobOffset, float legOffset, float armSwing, float breathScale,
                                boolean isMoving, boolean isAttacking, float attackProgress) {
        canvas.save();
        canvas.scale(-1, 1, cx, cy);
        drawFacingRight(canvas, paint, cx, cy, scale, bobOffset, legOffset, armSwing, breathScale, isMoving, isAttacking, attackProgress);
        canvas.restore();
    }

    private void drawFacingRight(Canvas canvas, Paint paint, float cx, float cy, float scale,
                                 float bobOffset, float legOffset, float armSwing, float breathScale,
                                 boolean isMoving, boolean isAttacking, float attackProgress) {
        // Reset paint to ensure clean state
        paint.reset();
        paint.setAntiAlias(true);

        // Legs
        if (isMoving && !isAttacking) {
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset + legOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset - legOffset, paint);

            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset + legOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset + legOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset - legOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset - legOffset,
                    2 * scale, 2 * scale, paint);
        } else {
            paint.setColor(Color.rgb(240, 240, 240));
            canvas.drawRect(cx - 7 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx - 1 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);
            canvas.drawRect(cx + 1 * scale, cy + FIG_LEG_TOP * scale + bobOffset,
                    cx + 7 * scale, cy + FIG_LEG_BOTTOM * scale + bobOffset, paint);

            paint.setColor(Color.rgb(62, 39, 35));
            canvas.drawRoundRect(cx - 8 * scale, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
            canvas.drawRoundRect(cx, cy + FIG_SHOE_TOP * scale + bobOffset,
                    cx + 8 * scale, cy + FIG_SHOE_BOTTOM * scale + bobOffset,
                    2 * scale, 2 * scale, paint);
        }

        // Body
        Path robeBody = new Path();
        robeBody.moveTo(cx - 10 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 10 * scale * breathScale, cy + FIG_ROBE_TOP * scale + bobOffset);
        robeBody.lineTo(cx + 12 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.quadTo(cx, cy + FIG_ROBE_HEM * scale + bobOffset, cx - 12 * scale * breathScale, cy + FIG_ROBE_BOTTOM * scale + bobOffset);
        robeBody.close();

        paint.setColor(Color.rgb(255, 255, 255));
        canvas.drawPath(robeBody, paint);

        // Side shadow
        paint.setColor(Color.argb(20, 0, 0, 100));
        canvas.drawLine(cx, cy + FIG_ROBE_TOP * scale + bobOffset, cx, cy + FIG_ROBE_BOTTOM * scale + bobOffset, paint);

        // Blue sash
        paint.setColor(Color.rgb(30, 136, 229));
        canvas.drawRect(cx - 11 * scale * breathScale, cy + 2 * scale + bobOffset,
                cx + 11 * scale * breathScale, cy + 5 * scale + bobOffset, paint);

        paint.setColor(Color.rgb(25, 118, 210));
        canvas.drawCircle(cx, cy + 3.5f * scale + bobOffset, 2.5f * scale, paint);

        // Arms with attack animation
        if (isAttacking) {
            float rightArmExtend = 0;
            if (attackProgress >= 0.3f && attackProgress <= 0.5f) {
                float strikeProgress = (attackProgress - 0.3f) / 0.2f;
                rightArmExtend = 15 * scale * strikeProgress;
            } else if (attackProgress > 0.5f) {
                float recoveryProgress = (attackProgress - 0.5f) / 0.5f;
                rightArmExtend = 15 * scale * (1 - recoveryProgress);
            }

            Path leftArm = new Path();
            leftArm.moveTo(cx - 8 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset,
                    cx - 10 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 7 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 8 * scale, cy + 2 * scale + bobOffset,
                    cx - 6 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 10 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 16 * scale + rightArmExtend, cy + 2 * scale + bobOffset,
                    cx + 14 * scale + rightArmExtend, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 11 * scale + rightArmExtend, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 12 * scale, cy + 2 * scale + bobOffset,
                    cx + 8 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            drawSwordInHand(canvas, paint, cx + 12 * scale + rightArmExtend, cy + 8 * scale + bobOffset, scale, isAttacking ? attackProgress : 0.5f);
        } else if (isMoving) {
            Path leftArm = new Path();
            leftArm.moveTo(cx - 8 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale + armSwing * 0.5f, cy + 2 * scale + bobOffset,
                    cx - 10 * scale + armSwing * 0.3f, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 7 * scale + armSwing * 0.3f, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 8 * scale, cy + 2 * scale + bobOffset,
                    cx - 6 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 10 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 14 * scale - armSwing * 0.5f, cy + 2 * scale + bobOffset,
                    cx + 12 * scale - armSwing * 0.3f, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 9 * scale - armSwing * 0.3f, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 10 * scale, cy + 2 * scale + bobOffset,
                    cx + 8 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 12 * scale - armSwing * 0.3f;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Walking pose
        } else {
            Path leftArm = new Path();
            leftArm.moveTo(cx - 8 * scale, cy - 5 * scale + bobOffset);
            leftArm.quadTo(cx - 12 * scale, cy + 2 * scale + bobOffset + armSwing * 0.3f,
                    cx - 10 * scale, cy + 10 * scale + bobOffset);
            leftArm.lineTo(cx - 7 * scale, cy + 9 * scale + bobOffset);
            leftArm.quadTo(cx - 8 * scale, cy + 2 * scale + bobOffset,
                    cx - 6 * scale, cy - 3 * scale + bobOffset);
            leftArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(leftArm, paint);

            Path rightArm = new Path();
            rightArm.moveTo(cx + 10 * scale, cy - 5 * scale + bobOffset);
            rightArm.quadTo(cx + 14 * scale, cy + 2 * scale + bobOffset - armSwing * 0.3f,
                    cx + 12 * scale, cy + 10 * scale + bobOffset);
            rightArm.lineTo(cx + 9 * scale, cy + 9 * scale + bobOffset);
            rightArm.quadTo(cx + 10 * scale, cy + 2 * scale + bobOffset,
                    cx + 8 * scale, cy - 3 * scale + bobOffset);
            rightArm.close();

            paint.setColor(Color.rgb(255, 255, 255));
            canvas.drawPath(rightArm, paint);

            // Draw sword in hand (always visible)
            float handX = cx + 12 * scale;
            float handY = cy + 10 * scale + bobOffset;
            drawSwordInHand(canvas, paint, handX, handY, scale, 0.5f); // Idle pose
        }

        // Head (side profile)：先发后发再脸，避免露出头皮
        float headCx = cx + 2 * scale;
        float headCy = cy + FIG_HEAD_CY * scale + bobOffset * 0.5f;
        float headR = 9 * scale * breathScale;
        float hairBob = bobOffset * 0.3f;

        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(33, 33, 33));

        Path hairCap = new Path();
        hairCap.moveTo(headCx - headR * 1.25f, headCy + headR * 0.2f);
        hairCap.quadTo(headCx - headR * 0.55f, headCy - headR * 1.6f, headCx + headR * 0.45f, headCy - headR * 1.38f);
        hairCap.quadTo(headCx + headR * 1.2f, headCy - headR * 0.9f, headCx + headR * 1.08f, headCy + headR * 0.42f);
        hairCap.quadTo(headCx + headR * 0.15f, headCy + headR * 0.55f, headCx - headR * 1.0f, headCy + headR * 0.48f);
        hairCap.close();
        canvas.drawPath(hairCap, paint);

        paint.setColor(Color.rgb(255, 224, 178));
        canvas.drawCircle(headCx, headCy, headR, paint);

        // 脸圆会盖住后发，再铺一层后脑勺发片（朝右时后脑在左侧）
        Path hairBackOver = new Path();
        RectF headOval = new RectF(
                headCx - headR, headCy - headR, headCx + headR, headCy + headR);
        hairBackOver.arcTo(headOval, 95f, 175f, true);
        hairBackOver.lineTo(headCx, headCy);
        hairBackOver.close();
        paint.setColor(Color.rgb(33, 33, 33));
        canvas.drawPath(hairBackOver, paint);

        Path hairBackFill = new Path();
        hairBackFill.moveTo(headCx - headR * 1.18f, headCy - headR * 0.95f + hairBob);
        hairBackFill.quadTo(headCx - headR * 0.55f, headCy - headR * 1.5f + hairBob, headCx - headR * 0.15f, headCy - headR * 0.85f + hairBob);
        hairBackFill.quadTo(headCx - headR * 1.05f, headCy - headR * 0.2f + hairBob, headCx - headR * 1.22f, headCy + headR * 0.55f + hairBob);
        hairBackFill.quadTo(headCx - headR * 0.95f, headCy + headR * 0.35f + hairBob, headCx - headR * 1.18f, headCy - headR * 0.95f + hairBob);
        hairBackFill.close();
        canvas.drawPath(hairBackFill, paint);

        Path hairFront = new Path();
        hairFront.moveTo(headCx - headR * 0.9f, headCy - headR * 0.05f + hairBob * 0.2f);
        hairFront.quadTo(headCx + headR * 0.1f, headCy - headR * 1.42f + hairBob, headCx + headR * 1.05f, headCy - headR * 0.72f + hairBob);
        hairFront.lineTo(headCx + headR * 1.06f, headCy - headR * 0.08f + hairBob);
        hairFront.quadTo(headCx + headR * 0.12f, headCy - headR * 0.38f + hairBob, headCx - headR * 0.5f, headCy - headR * 0.12f + hairBob);
        hairFront.close();
        paint.setColor(Color.rgb(33, 33, 33));
        canvas.drawPath(hairFront, paint);

        paint.setStrokeWidth(2.5f * scale);
        canvas.drawLine(headCx - headR * 0.55f, headCy - headR * 0.15f + hairBob,
                headCx - headR * 1.15f, headCy + headR * 0.75f + hairBob, paint);
        canvas.drawLine(headCx - headR * 0.45f, headCy - headR * 0.05f + hairBob,
                headCx - headR * 1.0f, headCy + headR * 0.95f + hairBob, paint);
        paint.setStrokeWidth(1);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(33, 33, 33));
        canvas.drawCircle(headCx + headR * 0.35f, headCy + headR * 0.02f, 1.5f * scale, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * scale);
        canvas.drawLine(headCx + headR * 0.1f, headCy - headR * 0.28f + hairBob * 0.5f,
                headCx + headR * 0.5f, headCy - headR * 0.22f + hairBob * 0.5f, paint);
        paint.setStrokeWidth(1);
        paint.setStyle(Paint.Style.FILL);

        // Sword on back (side view)
        if (!isAttacking || attackProgress < 0.2f || attackProgress > 0.6f) {
            //drawSwordOnSide(canvas, paint, cx, cy, scale, bobOffset);
        }
    }

    /**
     * Draw sword in hand during attack animation
     */
    private void drawSwordInHand(Canvas canvas, Paint paint, float handX, float handY,
                                 float scale, float attackProgress) {
        EquipmentItem weapon = ItemSystem.getInstance().getEquippedItem(EquipmentItem.Slot.WEAPON);
        if (weapon == null) {
            return;
        }
        int weaponLevel = 1;
        if (weapon.getEquipItemInfo() != null) {
            weaponLevel = Math.max(1, weapon.getEquipItemInfo().getLevel());
        }

        // Calculate sword length based on level (longer for higher levels)
        float baseLength = 30 * scale;
        float lengthBonus = (weaponLevel / 10) * 3 * scale; // Every 10 levels adds 3px
        float swordLength = baseLength + Math.min(lengthBonus, 30 * scale); // Cap at +30px (max 60px)

        // Calculate sword angle based on attack progress
        float angle;
        if (attackProgress < 0.35f) {
            // Wind-up: sword behind
            angle = -60;
        } else if (attackProgress < 0.45f) {
            // Strike: sword swings through
            float strikeProgress = (attackProgress - 0.35f) / 0.1f;
            angle = -60 + 150 * strikeProgress; // -60 to +90 degrees
        } else if (attackProgress > 0.6f) {
            // Recovery: sword returns
            float recoveryProgress = (attackProgress - 0.45f) / 0.15f;
            angle = 90 - 60 * recoveryProgress;
        } else {
            // Idle/Walking pose: sword pointing down-right at 45 degrees
            angle = 45;
        }

        canvas.save();
        canvas.rotate(angle, handX, handY);

        // Sword blade color based on level (every 10 levels)
        int bladeColor;
        int glowColor;
        if (weaponLevel >= 100) {
            // Mythic (rainbow gold)
            bladeColor = Color.rgb(255, 215, 0);
            glowColor = Color.argb(120, 255, 200, 0);
        } else if (weaponLevel >= 80) {
            // Legendary (orange/gold)
            bladeColor = Color.rgb(255, 165, 0);
            glowColor = Color.argb(110, 255, 180, 0);
        } else if (weaponLevel >= 60) {
            // Epic (purple)
            bladeColor = Color.rgb(200, 150, 255);
            glowColor = Color.argb(100, 180, 100, 255);
        } else if (weaponLevel >= 40) {
            // Rare (blue)
            bladeColor = Color.rgb(100, 200, 255);
            glowColor = Color.argb(90, 80, 180, 255);
        } else if (weaponLevel >= 20) {
            // Uncommon (green-tinted silver)
            bladeColor = Color.rgb(180, 230, 200);
            glowColor = Color.argb(80, 150, 220, 180);
        } else {
            // Common (silver)
            bladeColor = Color.rgb(220, 220, 240);
            glowColor = Color.argb(70, 200, 200, 255);
        }

        // Blade width increases slightly with level
        float bladeWidth = 2 * scale + weaponLevel * 0.05f * scale;

        // Draw blade glow (with pointed tip)
        Path glowPath = new Path();
        glowPath.moveTo(handX, handY - swordLength - 12 * scale); // Much sharper and longer tip
        glowPath.lineTo(handX - bladeWidth * 2.5f, handY - swordLength + 8 * scale);
        glowPath.lineTo(handX - bladeWidth * 1.5f, handY + 5 * scale);
        glowPath.lineTo(handX + bladeWidth * 1.5f, handY + 5 * scale);
        glowPath.lineTo(handX + bladeWidth * 2.5f, handY - swordLength + 8 * scale);
        glowPath.close();
        paint.setColor(glowColor);
        canvas.drawPath(glowPath, paint);

        // Sword blade (with pointed tip)
        Path bladePath = new Path();
        bladePath.moveTo(handX, handY - swordLength - 3 * scale); // Pointed tip
        bladePath.lineTo(handX - bladeWidth, handY - swordLength);
        bladePath.lineTo(handX - bladeWidth, handY + 5 * scale);
        bladePath.lineTo(handX + bladeWidth, handY + 5 * scale);
        bladePath.lineTo(handX + bladeWidth, handY - swordLength);
        bladePath.close();
        paint.setColor(bladeColor);
        canvas.drawPath(bladePath, paint);

        // Sword edge highlight (brighter center line, tapered to tip)
        Path highlightPath = new Path();
        highlightPath.moveTo(handX, handY - swordLength - 2 * scale); // Tapered tip
        highlightPath.lineTo(handX - bladeWidth * 0.3f, handY - swordLength);
        highlightPath.lineTo(handX - bladeWidth * 0.3f, handY + 5 * scale);
        highlightPath.lineTo(handX + bladeWidth * 0.3f, handY + 5 * scale);
        highlightPath.lineTo(handX + bladeWidth * 0.3f, handY - swordLength);
        highlightPath.close();
        paint.setColor(Color.WHITE);
        canvas.drawPath(highlightPath, paint);

        // For high-level weapons, add decorative patterns (every 20 levels)
        if (weaponLevel >= 40) {
            paint.setColor(Color.argb(150, 255, 255, 255));
            float patternSpacing = 8 * scale;
            for (float y = handY - swordLength + patternSpacing; y < handY; y += patternSpacing) {
                canvas.drawLine(handX - bladeWidth, y, handX + bladeWidth, y, paint);
            }
        }

        // Sword hilt (more ornate for higher levels, every 20 levels)
        if (weaponLevel >= 80) {
            // Mythic hilt with double guard and gem
            paint.setColor(Color.rgb(255, 215, 0));
            canvas.drawRect(handX - 7 * scale, handY + 2 * scale,
                    handX + 7 * scale, handY + 9 * scale, paint);
            // Two gems
            paint.setColor(Color.rgb(255, 50, 50));
            canvas.drawCircle(handX - 2.5f * scale, handY + 5.5f * scale, 2 * scale, paint);
            paint.setColor(Color.rgb(50, 150, 255));
            canvas.drawCircle(handX + 2.5f * scale, handY + 5.5f * scale, 2 * scale, paint);
        } else if (weaponLevel >= 60) {
            // Legendary hilt with guard and gem
            paint.setColor(Color.rgb(255, 215, 0));
            canvas.drawRect(handX - 6 * scale, handY + 3 * scale,
                    handX + 6 * scale, handY + 8 * scale, paint);
            // Gem in hilt
            paint.setColor(Color.rgb(255, 50, 50));
            canvas.drawCircle(handX, handY + 5.5f * scale, 2 * scale, paint);
        } else if (weaponLevel >= 40) {
            // Epic hilt with simple guard
            paint.setColor(Color.rgb(200, 180, 100));
            canvas.drawRect(handX - 5 * scale, handY + 3 * scale,
                    handX + 5 * scale, handY + 7 * scale, paint);
        } else {
            // Simple hilt
            paint.setColor(Color.rgb(139, 69, 19));
            canvas.drawRect(handX - 4 * scale, handY + 3 * scale,
                    handX + 4 * scale, handY + 6 * scale, paint);
        }

        canvas.restore();
    }

    /**
     * Draw sword on back - varies by weapon level
     * @param isBackView true for back/up view, false for front/down view
     */
    private void drawSwordOnBack(Canvas canvas, Paint paint, float cx, float cy, float scale, float bobOffset, boolean isBackView) {
        EquipmentItem weapon = ItemSystem.getInstance().getEquippedItem(EquipmentItem.Slot.WEAPON);
        if (weapon == null) {
            return;
        }
        int weaponLevel = 1;
        if (weapon.getEquipItemInfo() != null) {
            weaponLevel = Math.max(1, weapon.getEquipItemInfo().getLevel());
        }

        // Scabbard color based on level
        int scabbardColor;
        int decorationColor;
        if (weaponLevel >= 100) {
            // Mythic - gold with bright accents
            scabbardColor = Color.rgb(180, 140, 20);
            decorationColor = Color.rgb(255, 255, 100);
        } else if (weaponLevel >= 80) {
            // Legendary - dark gold
            scabbardColor = Color.rgb(160, 120, 20);
            decorationColor = Color.rgb(255, 215, 0);
        } else if (weaponLevel >= 60) {
            // Epic - purple-tinted brown
            scabbardColor = Color.rgb(120, 80, 60);
            decorationColor = Color.rgb(200, 150, 255);
        } else if (weaponLevel >= 40) {
            // Rare - blue-tinted brown
            scabbardColor = Color.rgb(100, 80, 100);
            decorationColor = Color.rgb(100, 200, 255);
        } else if (weaponLevel >= 20) {
            // Uncommon - greenish brown
            scabbardColor = Color.rgb(120, 100, 60);
            decorationColor = Color.rgb(180, 230, 200);
        } else {
            // Common - basic brown
            scabbardColor = Color.rgb(139, 69, 19);
            decorationColor = Color.rgb(255, 215, 0);
        }

        // Draw scabbard body (different positions for front vs back view)
        // Scabbard length varies by weapon level
        float scabbardLengthBonus = (weaponLevel / 10) * 2 * scale; // Every 10 levels adds 2px to scabbard
        Path scabbard = new Path();
        if (isBackView) {
            // Back view - centered on back
            scabbard.moveTo(cx + 2 * scale, cy - 18 * scale + bobOffset * 0.3f);
            scabbard.lineTo(cx + 5 * scale, cy - 16 * scale + bobOffset * 0.3f);
            scabbard.lineTo(cx - scabbardLengthBonus * 0.3f, cy + 8 * scale + bobOffset * 0.3f + scabbardLengthBonus);
            scabbard.lineTo(cx - 3 * scale - scabbardLengthBonus * 0.3f, cy + 6 * scale + bobOffset * 0.3f + scabbardLengthBonus);
        } else {
            // Front view - on right side
            scabbard.moveTo(cx + 7 * scale, cy - 18 * scale + bobOffset * 0.3f);
            scabbard.lineTo(cx + 10 * scale, cy - 16 * scale + bobOffset * 0.3f);
            scabbard.lineTo(cx + 5 * scale - scabbardLengthBonus * 0.2f, cy + 8 * scale + bobOffset * 0.3f + scabbardLengthBonus);
            scabbard.lineTo(cx + 2 * scale - scabbardLengthBonus * 0.2f, cy + 6 * scale + bobOffset * 0.3f + scabbardLengthBonus);
        }
        scabbard.close();

        paint.setColor(scabbardColor);
        canvas.drawPath(scabbard, paint);

        // Scabbard decorations (more ornate for higher levels)
        float decoOffsetX = isBackView ? 0.5f : 5.5f;
        float decoOffsetX2 = isBackView ? 0f : 5f;
        if (weaponLevel >= 60) {
            // Multiple decorative bands
            paint.setColor(decorationColor);
            canvas.drawRect(cx + decoOffsetX * scale, cy - 12 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX + 2) * scale, cy - 10 * scale + bobOffset * 0.3f, paint);
            canvas.drawRect(cx + decoOffsetX2 * scale, cy - 6 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX2 + 2) * scale, cy - 4 * scale + bobOffset * 0.3f, paint);
            canvas.drawRect(cx + (decoOffsetX2 - 0.5f) * scale, cy + 0 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX2 + 1.5f) * scale, cy + 2 * scale + bobOffset * 0.3f, paint);
        } else if (weaponLevel >= 30) {
            // Two decorative bands
            paint.setColor(decorationColor);
            canvas.drawRect(cx + decoOffsetX * scale, cy - 10 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX + 2) * scale, cy - 8 * scale + bobOffset * 0.3f, paint);
            canvas.drawRect(cx + decoOffsetX2 * scale, cy - 2 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX2 + 2) * scale, cy + 0 * scale + bobOffset * 0.3f, paint);
        } else {
            // Single decoration
            paint.setColor(decorationColor);
            canvas.drawRect(cx + decoOffsetX * scale, cy - 10 * scale + bobOffset * 0.3f,
                    cx + (decoOffsetX + 2) * scale, cy - 8 * scale + bobOffset * 0.3f, paint);
        }

        // Sword hilt (varies by level)
        float hiltOffsetX = isBackView ? 1.5f : 6.5f;
        float hiltWidth = isBackView ? 4.5f : 4.5f;
        if (weaponLevel >= 80) {
            // Ornate hilt with wider guard
            paint.setColor(decorationColor);
            canvas.drawRect(cx + (hiltOffsetX - 0.5f) * scale, cy - 19.5f * scale + bobOffset * 0.3f,
                    cx + (hiltOffsetX + hiltWidth + 1) * scale, cy - 17f * scale + bobOffset * 0.3f, paint);
            // Gem on hilt
            paint.setColor(Color.rgb(255, 50, 50));
            float gemX = isBackView ? cx + 3.5f * scale : cx + 8.5f * scale;
            canvas.drawCircle(gemX, cy - 18.5f * scale + bobOffset * 0.3f, 1.5f * scale, paint);
        } else if (weaponLevel >= 50) {
            // Enhanced hilt
            paint.setColor(decorationColor);
            canvas.drawRect(cx + hiltOffsetX * scale, cy - 19 * scale + bobOffset * 0.3f,
                    cx + (hiltOffsetX + hiltWidth) * scale, cy - 17.5f * scale + bobOffset * 0.3f, paint);
        } else {
            // Simple hilt
            paint.setColor(Color.rgb(255, 215, 0));
            canvas.drawRect(cx + hiltOffsetX * scale, cy - 19 * scale + bobOffset * 0.3f,
                    cx + (hiltOffsetX + hiltWidth) * scale, cy - 17.5f * scale + bobOffset * 0.3f, paint);
        }
    }

    /**
     * Draw sword on side (for left/right view)
     */
    private void drawSwordOnSide(Canvas canvas, Paint paint, float cx, float cy, float scale, float bobOffset) {
        Path scabbard = new Path();
        scabbard.moveTo(cx + 7 * scale, cy - 18 * scale + bobOffset * 0.3f);
        scabbard.lineTo(cx + 10 * scale, cy - 16 * scale + bobOffset * 0.3f);
        scabbard.lineTo(cx + 5 * scale, cy + 8 * scale + bobOffset * 0.3f);
        scabbard.lineTo(cx + 2 * scale, cy + 6 * scale + bobOffset * 0.3f);
        scabbard.close();

        paint.setColor(Color.rgb(139, 69, 19));
        canvas.drawPath(scabbard, paint);

        // Scabbard decoration
        paint.setColor(Color.rgb(255, 215, 0));
        canvas.drawRect(cx + 5.5f * scale, cy - 10 * scale + bobOffset * 0.3f,
                cx + 7.5f * scale, cy - 8 * scale + bobOffset * 0.3f, paint);

        // Sword hilt
        paint.setColor(Color.rgb(255, 215, 0));
        canvas.drawRect(cx + 6.5f * scale, cy - 19 * scale + bobOffset * 0.3f,
                cx + 11 * scale, cy - 17.5f * scale + bobOffset * 0.3f, paint);
    }

    /**
     * Draw attack effect (sword slash)
     */
    private void drawAttackEffect(Canvas canvas, Paint paint, float cx, float cy, float scale,
                                  int facingDirection, float progress) {
        // Only show effect during strike phase (30%-50%)
        if (progress < 0.3f || progress > 0.6f) return;

        float effectAlpha = 1.0f;
        if (progress < 0.35f) {
            effectAlpha = (progress - 0.3f) / 0.05f; // Fade in
        } else if (progress > 0.5f) {
            effectAlpha = 1.0f - (progress - 0.5f) / 0.1f; // Fade out
        }

        int alpha = (int)(effectAlpha * 200);

        // Slash color (white with blue tint)
        paint.setColor(Color.argb(alpha, 200, 230, 255));
        paint.setStrokeWidth(4 * scale);
        paint.setStyle(Paint.Style.STROKE);

        float slashLength = 50 * scale;
        float startX, startY, endX, endY;

        switch (facingDirection) {
            case 0: // Down - horizontal slash
                startX = cx - slashLength / 2;
                startY = cy + 20 * scale;
                endX = cx + slashLength / 2;
                endY = cy + 20 * scale;
                break;
            case 1: // Up - horizontal slash above
                startX = cx - slashLength / 2;
                startY = cy - 30 * scale;
                endX = cx + slashLength / 2;
                endY = cy - 30 * scale;
                break;
            case 2: // Left - vertical slash
                startX = cx - 25 * scale;
                startY = cy - slashLength / 2;
                endX = cx - 25 * scale;
                endY = cy + slashLength / 2;
                break;
            case 3: // Right - vertical slash
                startX = cx + 25 * scale;
                startY = cy - slashLength / 2;
                endX = cx + 25 * scale;
                endY = cy + slashLength / 2;
                break;
            default:
                return;
        }

        // Draw slash line with arc effect
        Path slashPath = new Path();
        slashPath.moveTo(startX, startY);

        // Add slight curve to the slash
        float controlX = (startX + endX) / 2 + (facingDirection == 0 || facingDirection == 1 ? 0 : 15 * scale);
        float controlY = (startY + endY) / 2 + (facingDirection == 2 || facingDirection == 3 ? 0 : 15 * scale);
        slashPath.quadTo(controlX, controlY, endX, endY);

        canvas.drawPath(slashPath, paint);

        // Draw glow effect
        paint.setColor(Color.argb(alpha / 2, 100, 200, 255));
        paint.setStrokeWidth(8 * scale);
        canvas.drawPath(slashPath, paint);

        paint.setStrokeWidth(1);
        paint.setStyle(Paint.Style.FILL);
    }

// ... existing code ...

    private void drawEnergyParticles(Canvas canvas, Paint paint, float cx, float cy, float scale, boolean isMoving) {
        // More active particles when moving, calmer when idle
        int particleCount = isMoving ? 5 : 3;
        float particleSpeed = isMoving ? 4 : 3;

        int walkCycle = player.getWalkCycle();
        int size = player.getSize();

        paint.setColor(Color.argb(150, 255, 235, 59));
        for (int i = 0; i < particleCount; i++) {
            float angle = (walkCycle * particleSpeed + i * 72) * (float) Math.PI / 180;
            float radius = isMoving ? size * 0.6f : size * 0.5f;
            float particleX = cx + (float) Math.cos(angle) * radius;
            float particleY = cy - 5 * scale + (float) Math.sin(angle) * (radius * 0.8f);
            float particleSize = isMoving ? 1.5f * scale : 1.2f * scale;
            canvas.drawCircle(particleX, particleY, particleSize, paint);
        }

        // Qi/energy aura lines
        paint.setStrokeWidth(1.5f * scale);
        paint.setColor(Color.argb(80, 66, 165, 245));
        int lineCount = isMoving ? 3 : 2;
        float lineSpeed = isMoving ? 3 : 1.5f;

        for (int i = 0; i < lineCount; i++) {
            float angle = (walkCycle * lineSpeed + i * 120) * (float) Math.PI / 180;
            float startRadius = isMoving ? size * 0.5f : size * 0.45f;
            float endRadius = isMoving ? size * 0.8f : size * 0.65f;
            float startX = cx + (float) Math.cos(angle) * startRadius;
            float startY = cy - 5 * scale + (float) Math.sin(angle) * startRadius;
            float endX = cx + (float) Math.cos(angle) * endRadius;
            float endY = cy - 5 * scale + (float) Math.sin(angle) * endRadius;
            canvas.drawLine(startX, startY, endX, endY, paint);
        }
        paint.setStrokeWidth(1);
    }

    /**
     * 冲浪小游戏专用：冲浪板 + 面朝上角色（往屏幕上方）。
     *
     * @param steer -1=左倾, 0, 1=右倾
     */
    public void drawSurfingMini(Canvas canvas, float screenX, float screenY, int steer, boolean moving) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        float scale = player.getSize() / 40f * 0.82f;
        long t = System.currentTimeMillis();
        float bob = (float) Math.sin(t / 180.0) * 2.2f * scale;
        float leanX = steer * 5f * scale;

        // 竖向冲浪板（窄长、尖头朝上，与冲刺方向一致）
        float boardW = 16f * scale;
        float boardTop = screenY - 18f * scale;
        float boardBot = screenY + 42f * scale;
        float bx = screenX + leanX * 0.4f;
        float boardL = bx - boardW * 0.5f;
        float boardR = bx + boardW * 0.5f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(205, 125, 65));
        canvas.drawRoundRect(boardL, boardTop, boardR, boardBot, boardW * 0.45f, boardW * 0.45f, paint);
        paint.setColor(Color.argb(210, 80, 200, 245));
        canvas.drawRoundRect(boardL + 3f * scale, boardTop + 8f * scale,
                boardR - 3f * scale, boardBot - 6f * scale, boardW * 0.35f, boardW * 0.35f, paint);
        paint.setColor(Color.rgb(255, 240, 200));
        float tipY = boardTop - 4f * scale;
        Path nose = new Path();
        nose.moveTo(bx, tipY);
        nose.lineTo(bx - boardW * 0.35f, boardTop + 6f * scale);
        nose.lineTo(bx + boardW * 0.35f, boardTop + 6f * scale);
        nose.close();
        canvas.drawPath(nose, paint);

        float legOffset = moving ? (float) Math.sin(t / 130.0) * 2.5f * scale : 0f;
        float armSwing = (float) Math.sin(t / 150.0) * 3f * scale;
        drawFacingUp(canvas, paint, bx, screenY - 10f * scale + bob, scale,
                bob, legOffset, armSwing, 1f, moving, false, 0f);
    }
}
