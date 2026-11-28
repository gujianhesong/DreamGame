package com.game.dream.enemy;

import static com.game.dream.common.Constants.TILE_SIZE;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.game.dream.GameEngine;
import com.game.dream.figure.Character;
import com.game.dream.figure.Player;
import com.game.dream.item.EquipCreator;
import com.game.dream.item.ItemCreator;
import com.game.dream.map.MapGenerator;
import com.game.dream.map.MazeGenerator;
import com.game.dream.system.MapSystem;
import com.game.dream.utils.LogUtil;
import com.game.dream.utils.ProssibleDropsUtil;
import com.game.dream.item.Item;
import com.game.dream.item.ItemStack;
import com.game.dream.utils.Utils;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class for all enemies
 */
public abstract class Enemy extends Character {
    // AI state
    public enum State {
        IDLE,
        CHASING,
        ATTACKING
    }

    public enum EnemyLevel {
        NORMAL,
        LEADER,
        ELITE,
        BOSS,
        /** 关卡守关者。击败后才能离开当前关卡。 */
        STAGE_BOSS,
    }

    protected int health;
    protected int maxHealth;
    protected int attackDamage;
    protected int magicDamage;
    protected int defense;
    protected int mana;
    protected int speed;

    // 战宠系统: 是否为玩家战宠 + 基础属性缓存(用于战宠等级缩放/归一化)
    protected boolean isPet = false;
    protected int baseSize;
    protected int baseMaxHealth;
    protected int baseAttackDamage;
    protected int baseDefense;
    protected int baseSpeed;
    protected int baseMana;
    // 战宠捕捉起始等级: 作为等级成长基准。捕捉时 steps=0 → 属性=野生基线(不放大); 之后每升一级从该基准成长
    protected int petBaseLevel = 1;
    // 仅在首次 setProperty(子类基础属性)时缓存 base*，避免 resetPropertyWithLevel 的等级倍率污染基线
    private boolean baseStatsCached = false;
    /** 捕捉失败后短时不可再抓 */
    private long captureLockUntil = 0;

    public class EnemyPropertyExtra{
        // Detection and attack ranges
        protected float detectionRange;
        protected float attackRange;

        // Experience reward when killed
        protected int rewardExp;
        protected int rewardMoney;
    }

    protected State currentState;
    protected EnemyLevel enemyLevel;

    // Movement
    protected float targetX, targetY;
    protected long stateTimer;

    protected EnemyPropertyExtra propertyExtra;

    // Aggro timer - how long enemy stays aggressive after being damaged
    protected long aggroEndTime;
    protected boolean isAggroed;

    // Possible drops
    protected List<Item> possibleDrops = new ArrayList<>();

    protected boolean isCastingSpell;

    // 法术前摇与通用火球冷却
    protected static final int SPELL_NONE = 0;
    protected static final int SPELL_GENERIC_FIREBALL = 1;
    protected static final int SPELL_FOX_CHARM = 2;
    protected static final int SPELL_WATER_BOLT = 3;
    protected static final int SPELL_DRAGON_LIGHTNING = 4;
    protected static final int SPELL_SEA_SEAL = 5;

    protected boolean isSpellWindingUp = false;
    protected long spellWindUpStartTime = 0;
    protected long spellWindUpDuration = 500;
    protected int pendingSpellAfterWindUp = SPELL_NONE;
    protected long lastGenericSpellTime = 0;
    protected long genericSpellCooldown = 3500;
    protected long lastSpellCastRollTime = 0;
    protected static final long SPELL_CAST_CHECK_INTERVAL = 800;

    // 关卡 BOSS / 野生 BOSS：受击攒够就后撤，半血进入二阶段
    private int bossHitCount = 0;
    private long bossHitWindowStart = 0;
    private boolean pendingBossRetreat = false;
    private boolean bossRetreating = false;
    private long bossRetreatEndTime = 0;
    private float bossRetreatDx = 0f;
    private float bossRetreatDy = 1f;
    private boolean bossPhaseTwo = false;
    private boolean pendingPhaseTwoMechanic = false;
    private boolean bossEnraged = false;
    private boolean pendingPostRetreatFireball = false;
    private boolean pendingForceGapClose = false;
    private boolean phaseTwoMinion = false;
    private long meleeStickMs = 0;

    /** A/B/C：风筝压制 */
    private long kiteChaseFarSince = 0;
    private long lastChasePressureSpellTime = 0;
    private long antiKiteSpeedBoostUntil = 0;
    private boolean pendingChaseGapClose = false;
    private static final float CHASE_MELEE_RATIO = 1.05f;
    private static final float CHASE_MID_MAX_RATIO = 1.85f;
    private static final long KITE_PUNISH_MS_ELITE = 4800;
    private static final long KITE_PUNISH_MS_BOSS = 3600;

    // Attack wind-up (攻击前摇)
    protected boolean isWindingUp = false;
    protected long windUpStartTime = 0;
    protected long windUpDuration = 400; // 前摇时长(ms)
    protected boolean attackJustFired = false; // 前摇结束后攻击已触发标记

    // 攻击类型系统
    public enum AttackType {
        /** 靠近普通攻击: 原地前摇后近战伤害 */
        MELEE,
        /** 猛扑: 固定高速扑向玩家，碰撞触发伤害，命中后随机方向撤退 */
        POUNCE,
        /** 冲击: 锁定方向直线冲锋，撞到玩家触发伤害，持续800ms */
        CHARGE,
        /** 连续爪击: 短时间内多次近战攻击，每击独立判定伤害 */
        COMBO,
        /** 吸血撕咬: 近战攻击命中后回复自身生命 */
        DRAIN_BITE,
        /** 毒击: 近战前摇攻击，命中可对玩家施加中毒（见 GameEngine + Player.tryApplyPoisonDebuff） */
        POISON_STRIKE,
        /** 环绕斩击: 原地旋转持续多段伤害，范围内所有方向均判定 */
        SPIN_ATTACK,
        /** 闪现突击: 短暂前摇后高速闪现到玩家身边攻击 */
        BLINK_STRIKE,
        /** 跳跃砸击: 蓄力后跳向玩家位置，落地造成大范围伤害 */
        LEAP_SLAM
    }
    protected List<AttackType> availableAttackTypes = new ArrayList<>();
    protected AttackType currentAttackType = AttackType.MELEE;
    protected AttackType lastSelectedAttackType = null;

    // 冲击(Charge)攻击相关
    protected boolean isCharging = false;
    protected long chargeStartTime = 0;
    protected float chargeDirectionX = 0;
    protected float chargeDirectionY = 0;
    protected float chargeSpeedMultiplier = 3.5f;

    // 猛扑(Pounce)攻击相关
    protected float pounceFixedSpeed = 1000f; // 猛扑固定速度(传入moveToTargetWithSpeed的参数)，实际约600px/s
    protected boolean isPounceRetreating = false;
    protected long pounceRetreatStartTime = 0;
    protected float pounceRetreatAngle = 0;
    protected float pounceRetreatSpeedMultiplier = 2.5f;

    // 连续爪击(Combo)攻击相关
    protected int comboHitCount = 3;        // 总连击数
    protected int comboCurrentHit = 0;      // 当前第几击(0-based)
    protected long comboHitStartTime = 0;   // 当前击的前摇开始时间
    protected long comboHitInterval = 200;  // 每击前摇时长(ms)

    // 吸血撕咬(Drain Bite)攻击相关
    protected float drainHealPercent = 0.5f; // 吸血比例: 造成伤害的50%转化为治疗
    protected int pendingDrainHeal = 0;      // 待处理的吸血回复量

    // 环绕斩击(Spin Attack)攻击相关
    protected boolean isSpinning = false;
    protected long spinStartTime = 0;
    protected long spinDuration = 1500;     // 旋转总时长(ms)
    protected long spinHitInterval = 300;   // 每段伤害间隔(ms)
    protected long spinLastHitTime = 0;     // 上次造成伤害的时间

    // 闪现突击(Blink Strike)攻击相关
    protected boolean isBlinkDashing = false;
    protected float blinkTargetX = 0;        // 闪现目标位置(锁定玩家当时的位置)
    protected float blinkTargetY = 0;
    protected float blinkDashSpeed = 2000f;  // 闪现移动速度(传入moveToTargetWithSpeed的参数)

    // 跳跃砸击(Leap Slam)攻击相关
    protected boolean isSlamLeaping = false;
    protected float slamTargetX = 0;          // 砸击目标位置(锁定玩家当时的位置)
    protected float slamTargetY = 0;
    protected float slamLeapSpeed = 1500f;    // 跳跃移动速度(传入moveToTargetWithSpeed的参数)
    protected float slamLandRange = 150;      // 落地砸击伤害范围(比attackRange大)

    // BOSS召唤小弟相关
    protected boolean hasSummonedMinions = false; // 是否已召唤过小弟
    protected boolean pendingSummon = false;      // 待处理召唤(通知GameEngine生成小弟)

    // 灼烧(DOT)相关
    protected int burnDamagePerSecond = 0;   // 灼烧每秒伤害
    protected long burnEndTime = 0;          // 灼烧结束时间
    protected long burnLastTickTime = 0;     // 上次灼烧伤害时间

    // Attack range shape (攻击范围形状)
    public enum AttackShape { CIRCLE, ARC, RECT }
    protected AttackShape attackShape = AttackShape.CIRCLE;

    /** 万妖台展示：站桩、不移动、不攻击 */
    protected boolean exhibitionMode = false;
    /** 阎罗王、龙王等只有 BOSS 形态的种类，名字不加 BOSS 后缀 */
    protected boolean uniqueBossSpecies = false;

    public Enemy(float x, float y, int size) {
        super(x, y, size);
        this.baseSize = size;

        this.currentState = State.IDLE;
        this.enemyLevel = EnemyLevel.NORMAL;
        this.targetX = x;
        this.targetY = y;
        this.stateTimer = System.currentTimeMillis();

        propertyExtra = new EnemyPropertyExtra();
        propertyExtra.detectionRange = 400;
        propertyExtra.attackRange = 200;
        propertyExtra.rewardExp = 300;
        propertyExtra.rewardMoney = 100;

        this.attackCooldown = 2000;
        this.lastAttackTime = 0;

        this.aggroEndTime = 0;
        this.isAggroed = false;

        this.possibleDrops = new ArrayList<>();

        this.isCastingSpell = false;
    }

    public void setProperty(int maxHealth, int attackDamage, int defense, int speed, int mana){
        int health = Utils.getWaveValueInt(maxHealth, 0.2f);
        this.maxHealth = health;
        this.health = health;
        this.attackDamage = Utils.getWaveValueInt(attackDamage, 0.2f);
        this.defense = Utils.getWaveValueInt(defense, 0.2f);
        this.speed = Utils.getWaveValueInt(speed, 0.2f);
        this.mana = Utils.getWaveValueInt(mana, 0.2f);

        // 缓存基础属性(仅首次, 即子类构造器的原始属性)，供战宠归一化与等级缩放使用
        if (!baseStatsCached) {
            this.baseMaxHealth = this.maxHealth;
            this.baseAttackDamage = this.attackDamage;
            this.baseDefense = this.defense;
            this.baseSpeed = this.speed;
            this.baseMana = this.mana;
            this.baseStatsCached = true;
        }
    }

    public void resetPropertyWithLevel() {
        // 等级分布
        if (Math.random() < 0.02) {
            enemyLevel = EnemyLevel.BOSS;
            size = size * 3;
            setProperty(maxHealth * 40, attackDamage * 5, defense * 6, speed * 6, mana * 5);
        } else if (Math.random() < 0.07) {
            enemyLevel = EnemyLevel.ELITE;
            size = size * 2;
            setProperty(maxHealth * 8, attackDamage * 3, defense * 4, speed * 4, mana * 3);
        } else if (Math.random() < 0.30) {
            enemyLevel = EnemyLevel.LEADER;
            size = (int) (size * 1.3f);
            setProperty(maxHealth * 3, (int) (attackDamage * 1.5), (int) (defense * 2), (int) (speed * 2), (int) (mana * 1.5));
        }
    }

    /**
     * 战宠: 将实体归一化为 NORMAL 级基础形态, 并把 level 记为成长基准(petBaseLevel)。
     * 反射重建的战宠可能随机到 LEADER/ELITE/BOSS，此方法确保战宠从统一野生基线起步:
     * 捕捉时属性即野生基线(steps=0, 不按等级放大), 之后每升一级才从该基准成长。
     */
    public void resetAsPet(int level) {
        this.enemyLevel = EnemyLevel.NORMAL;
        this.size = baseSize;
        this.petBaseLevel = Math.max(1, level);
        applyPetLevelStats(level);
    }

    /**
     * 战宠: 按“相对捕捉等级”的步数从野生基线线性缩放并回满血。
     * steps = level - petBaseLevel; 捕捉时 steps=0 → 属性=野生基线(不放大)。
     * 主属性(气血/攻击/防御/灵力)每级 +6%; 速度单独每级 +1.2%(低成长, 避免高速宠物后期速度失控)。
     */
    public void applyPetLevelStats(int level) {
        int steps = Math.max(0, level - petBaseLevel);
        float m = 1f + 0.06f * steps;    // 主属性倍率
        float ms = 1f + 0.012f * steps;  // 速度倍率(单独低成长)
        this.maxHealth = Math.max(1, (int) (baseMaxHealth * m));
        this.attackDamage = Math.max(1, (int) (baseAttackDamage * m));
        this.defense = (int) (baseDefense * m);
        this.speed = Math.max(1, (int) (baseSpeed * ms));
        this.mana = (int) (baseMana * m);
        this.health = this.maxHealth;
    }

    public void setPet(boolean pet) {
        this.isPet = pet;
    }

    public boolean isPet() {
        return isPet;
    }

    /** 野生 BOSS 与关卡 BOSS 共用首领级战斗规则（火球、召唤、掉落、经验）。 */
    public boolean isBossTier() {
        return enemyLevel == EnemyLevel.BOSS || enemyLevel == EnemyLevel.STAGE_BOSS;
    }

    /** 精英与 BOSS：启用追击压制与反风筝（头领保持原 AI）。 */
    public boolean isThreatenedCombatTier() {
        return isBossTier() || enemyLevel == EnemyLevel.ELITE;
    }

    /**
     * 战宠跟随玩家移动(不进入攻击态，避免误伤玩家)。
     */
    public void petMoveTowards(float tx, float ty, float deltaSeconds) {
        this.targetX = tx;
        this.targetY = ty;
        moveToTargetWithSpeed(deltaSeconds, speed);
        updateAnimation(System.currentTimeMillis());
    }

    /**
     * 战宠: 原地待命时推进动画帧(不移动), 避免静止时卡在某一帧。
     */
    public void petIdleTick() {
        updateAnimation(System.currentTimeMillis());
    }

    public void setState(State state) {
        this.currentState = state;
    }

    /**
     * 幻境挑战：在现有属性上按关卡倍率强化
     */
    public void applyIllusionChallengeStats(float multiplier) {
        if (multiplier <= 1f) {
            return;
        }
        maxHealth = Math.max(1, (int) (maxHealth * multiplier));
        health = maxHealth;
        attackDamage = Math.max(1, (int) (attackDamage * multiplier));
        defense = Math.max(0, (int) (defense * multiplier));
        speed = Math.max(1, (int) (speed * multiplier));
        propertyExtra.detectionRange *= 1.15f;
    }

    public void setPropertyExtra(EnemyPropertyExtra enemyPropertyExtra){
        this.propertyExtra = enemyPropertyExtra;
    }

    /**
     * Update enemy behavior - template method
     */
    public void update(long deltaTime, float playerX, float playerY, int[][] map, int mapWidth, int mapHeight) {
        if (!isAlive()) return;

        // Update CC state first (clears expired effects)
        updateCCState();

        // 灼烧DOT伤害
        if (burnDamagePerSecond > 0 && System.currentTimeMillis() < burnEndTime) {
            long currentTime2 = System.currentTimeMillis();
            if (currentTime2 - burnLastTickTime >= 1000) { // 每秒跳一次
                health -= burnDamagePerSecond;
                burnLastTickTime = currentTime2;
                if (health <= 0) health = 0;
            }
        } else {
            burnDamagePerSecond = 0;
        }

        // Handle knockback movement FIRST (overrides everything, including stun)
        if (isBeingKnockedBack()) {
            float[] kbMove = updateKnockback(deltaTime);
            if (kbMove != null) {
                float newX = x + kbMove[0];
                float newY = y + kbMove[1];
                // Clamp to map bounds
                newX = Math.max(size, Math.min(newX, mapWidth - size));
                newY = Math.max(size, Math.min(newY, mapHeight - size));
                x = newX;
                y = newY;
            }
            // Still update animation during knockback
            updateAnimation(System.currentTimeMillis());
            return;
        }

        // If stunned or frozen, skip all AI logic
        if (isStunned() || isFrozen()) {
            cancelSpellCasting();
            return;
        }

        long currentTime = System.currentTimeMillis();
        float deltaSeconds = deltaTime / 1000f;

        if (advanceBossRetreat(deltaSeconds, mapWidth, mapHeight, currentTime)) {
            return;
        }

        // Calculate distance to player
        float dx = playerX - x;
        float dy = playerY - y;
        float distanceToPlayer = (float) Math.sqrt(dx * dx + dy * dy);

        if (isBossTier()) {
            if (distanceToPlayer < propertyExtra.attackRange) {
                meleeStickMs = Math.min(4000, meleeStickMs + deltaTime);
            } else {
                meleeStickMs = Math.max(0, meleeStickMs - deltaTime * 2);
            }
        }

        // Check if aggro has expired
        if (isAggroed && currentTime > aggroEndTime) {
            isAggroed = false;
        }

        // State machine
        switch (currentState) {
            case IDLE:
                updateIdle(deltaTime, deltaSeconds, map, mapWidth, mapHeight);

                if (!MapSystem.getInstance().isLocationSafe(playerX, playerY) && distanceToPlayer < propertyExtra.detectionRange) {
                    currentState = State.CHASING;
                    stateTimer = currentTime;
                }
                break;

            case CHASING:
                updateChasing(deltaSeconds, playerX, playerY, map, mapWidth, mapHeight);

                if (isThreatenedCombatTier()) {
                    if (distanceToPlayer > propertyExtra.attackRange * 1.12f) {
                        if (kiteChaseFarSince == 0) {
                            kiteChaseFarSince = currentTime;
                        }
                    } else {
                        kiteChaseFarSince = 0;
                    }
                    long kiteMs = isBossTier() ? KITE_PUNISH_MS_BOSS : KITE_PUNISH_MS_ELITE;
                    if (kiteChaseFarSince > 0 && currentTime - kiteChaseFarSince >= kiteMs) {
                        applyAntiKitePunish(distanceToPlayer, currentTime);
                        kiteChaseFarSince = currentTime;
                    }
                    if (pendingChaseGapClose) {
                        pendingChaseGapClose = false;
                        beginGapCloseAttack(distanceToPlayer, currentTime);
                    }
                }

                // Only return to idle if not aggroed AND player is far away
                if (!isAggroed && distanceToPlayer > propertyExtra.detectionRange * 1.5f || MapSystem.getInstance().isLocationSafe(playerX, playerY)) {
                    currentState = State.IDLE;
                    stateTimer = currentTime;
                    kiteChaseFarSince = 0;
                } else if (currentState == State.CHASING && shouldBeginAttacking(distanceToPlayer, currentTime)) {
                    currentState = State.ATTACKING;
                    stateTimer = currentTime;
                    selectCurrentAttackType(distanceToPlayer);
                    // 开始攻击前摇
                    isWindingUp = true;
                    windUpStartTime = currentTime;
                }
                break;

            case ATTACKING:
                switch (currentAttackType) {
                    case POUNCE:
                        if (isPounceRetreating) {
                            // === 猛扑后撤退: 向随机方向跑开 ===
                            targetX = x + (float) Math.cos(pounceRetreatAngle) * 500;
                            targetY = y + (float) Math.sin(pounceRetreatAngle) * 500;
                            moveToTargetWithSpeed(deltaSeconds, speed * pounceRetreatSpeedMultiplier);

                            long retreatDuration = (long) (attackCooldown * 1.5f);
                            if (currentTime - pounceRetreatStartTime >= retreatDuration) {
                                // 撤退结束，重置攻击计时，确保追击一段时间后才能再次猛扑
                                isPounceRetreating = false;
                                lastAttackTime = currentTime;
                                currentState = State.CHASING;
                                stateTimer = currentTime;
                            }
                        } else if (isWindingUp) {
                            // 猛扑: 前摇期间以固定速度扑向玩家
                            targetX = playerX;
                            targetY = playerY;
                            moveToTargetWithSpeed(deltaSeconds, pounceFixedSpeed);

                            // 碰撞检测: 扑击过程中撞到玩家提前触发攻击
                            if (distanceToPlayer <= size * 0.6f) {
                                isWindingUp = false;
                                attackJustFired = true;
                                lastAttackTime = currentTime;
                            }

                            if (isWindingUp && currentTime - windUpStartTime >= windUpDuration) {
                                // 前摇时间结束，猛扑冲完了，不管有没有碰到都进入撤退
                                isWindingUp = false;
                            }
                        } else {
                            // 猛扑结束，进入撤退阶段
                            isPounceRetreating = true;
                            pounceRetreatStartTime = currentTime;
                            // 随机撤退角度: 360度随机方向
                            pounceRetreatAngle = (float) (Math.random() * Math.PI * 2);
                        }
                        break;

                    case CHARGE:
                        if (isWindingUp) {
                            // 冲击前摇: 锁定玩家方向
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                // 前摇结束，开始直线冲击
                                isWindingUp = false;
                                isCharging = true;
                                chargeStartTime = currentTime;
                                float cdx = playerX - x;
                                float cdy = playerY - y;
                                float cdist = (float) Math.sqrt(cdx * cdx + cdy * cdy);
                                if (cdist > 0) {
                                    chargeDirectionX = cdx / cdist;
                                    chargeDirectionY = cdy / cdist;
                                }
                            }
                        } else if (isCharging) {
                            // 直线冲击阶段
                            float chargeSpd = speed * chargeSpeedMultiplier;
                            x += chargeDirectionX * chargeSpd * deltaSeconds;
                            y += chargeDirectionY * chargeSpd * deltaSeconds;
                            x = Math.max(size, Math.min(x, mapWidth - size));
                            y = Math.max(size, Math.min(y, mapHeight - size));

                            // 冲击碰撞检测: 撞到玩家触发攻击，但不中断冲击
                            if (distanceToPlayer <= size * 0.7f && !attackJustFired) {
                                attackJustFired = true;
                                lastAttackTime = currentTime;
                            }

                            // 冲击超时结束(800ms)
                            if (currentTime - chargeStartTime >= 800) {
                                isCharging = false;
                                currentState = State.CHASING;
                                stateTimer = currentTime;
                            }
                        }
                        break;

                    case COMBO:
                        if (isWindingUp) {
                            // 连击期间缓慢靠近玩家
                            targetX = playerX;
                            targetY = playerY;
                            moveToTargetWithSpeed(deltaSeconds, speed * 0.5f);

                            if (currentTime - comboHitStartTime >= comboHitInterval) {
                                // 当前击触发
                                if (distanceToPlayer < propertyExtra.attackRange * 1.2f) {
                                    attackJustFired = true;
                                    lastAttackTime = currentTime;
                                }
                                comboCurrentHit++;
                                if (comboCurrentHit >= comboHitCount) {
                                    // 连击结束
                                    isWindingUp = false;
                                    currentState = State.CHASING;
                                    stateTimer = currentTime;
                                } else {
                                    // 开始下一击前摇
                                    comboHitStartTime = currentTime;
                                }
                            }
                        }
                        break;

                    case DRAIN_BITE:
                        if (isWindingUp) {
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                if (distanceToPlayer < propertyExtra.attackRange * 1.2f) {
                                    attackJustFired = true;
                                    pendingDrainHeal = (int) (attackDamage * drainHealPercent);
                                    lastAttackTime = currentTime;
                                }
                            }
                        } else {
                            updateAttacking(deltaSeconds, playerX, playerY);

                            if (currentTime - lastAttackTime >= attackCooldown) {
                                if (distanceToPlayer < propertyExtra.attackRange) {
                                    isWindingUp = true;
                                    windUpStartTime = currentTime;
                                } else {
                                    currentState = State.CHASING;
                                    stateTimer = currentTime;
                                }
                            }
                        }
                        break;

                    case POISON_STRIKE:
                        if (isWindingUp) {
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                if (distanceToPlayer < propertyExtra.attackRange * 1.2f) {
                                    attackJustFired = true;
                                    onPoisonStrikeLanded();
                                    lastAttackTime = currentTime;
                                }
                            }
                        } else {
                            updateAttacking(deltaSeconds, playerX, playerY);

                            if (currentTime - lastAttackTime >= attackCooldown) {
                                if (distanceToPlayer < propertyExtra.attackRange) {
                                    isWindingUp = true;
                                    windUpStartTime = currentTime;
                                } else {
                                    currentState = State.CHASING;
                                    stateTimer = currentTime;
                                }
                            }
                        }
                        break;

                    case SPIN_ATTACK:
                        if (isWindingUp) {
                            // 短暂前摇: 蓄力准备旋转
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                isSpinning = true;
                                spinStartTime = currentTime;
                                spinLastHitTime = currentTime;
                            }
                        } else if (isSpinning) {
                            // 旋转中: 原地旋转，每段间隔触发伤害
                            // 面向玩家方向旋转
                            targetX = x + (playerX - x);
                            targetY = y + (playerY - y);

                            if (currentTime - spinLastHitTime >= spinHitInterval) {
                                if (distanceToPlayer < propertyExtra.attackRange) {
                                    attackJustFired = true;
                                    lastAttackTime = currentTime;
                                }
                                spinLastHitTime = currentTime;
                            }

                            if (currentTime - spinStartTime >= spinDuration) {
                                // 旋转结束
                                isSpinning = false;
                                currentState = State.CHASING;
                                stateTimer = currentTime;
                            }
                        }
                        break;

                    case BLINK_STRIKE:
                        if (isWindingUp) {
                            // 前摇: 原地蓄力面向玩家
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                isBlinkDashing = true;
                                // 锁定玩家当前位置作为闪现目标
                                blinkTargetX = playerX;
                                blinkTargetY = playerY;
                            }
                        } else if (isBlinkDashing) {
                            // 闪现: 高速冲向锁定位置
                            targetX = blinkTargetX;
                            targetY = blinkTargetY;
                            moveToTargetWithSpeed(deltaSeconds, blinkDashSpeed);

                            float distToTarget = (float) Math.sqrt(
                                    (x - blinkTargetX) * (x - blinkTargetX) +
                                    (y - blinkTargetY) * (y - blinkTargetY));

                            // 到达目标位置或碰到玩家，触发攻击
                            if (distToTarget <= size * 0.5f || distanceToPlayer <= size * 0.7f) {
                                isBlinkDashing = false;
                                if (distanceToPlayer < propertyExtra.attackRange * 1.2f) {
                                    attackJustFired = true;
                                    lastAttackTime = currentTime;
                                }
                            }
                        } else {
                            // 闪现结束，切回追击
                            currentState = State.CHASING;
                            stateTimer = currentTime;
                        }
                        break;

                    case LEAP_SLAM:
                        if (isWindingUp) {
                            // 前摇: 蓄力起跳，面向玩家
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                isSlamLeaping = true;
                                // 锁定玩家当前位置作为砸击目标
                                slamTargetX = playerX;
                                slamTargetY = playerY;
                            }
                        } else if (isSlamLeaping) {
                            // 跳跃: 高速冲向锁定位置
                            targetX = slamTargetX;
                            targetY = slamTargetY;
                            moveToTargetWithSpeed(deltaSeconds, slamLeapSpeed);

                            float distToTarget = (float) Math.sqrt(
                                    (x - slamTargetX) * (x - slamTargetX) +
                                    (y - slamTargetY) * (y - slamTargetY));

                            // 到达目标位置，落地砸击
                            if (distToTarget <= size * 0.5f) {
                                isSlamLeaping = false;
                                // 落地伤害: 砸击范围内判定
                                if (distanceToPlayer < slamLandRange) {
                                    attackJustFired = true;
                                    lastAttackTime = currentTime;
                                }
                            }
                        } else {
                            // 砸击结束，切回追击
                            currentState = State.CHASING;
                            stateTimer = currentTime;
                        }
                        break;

                    default: // MELEE
                        if (isWindingUp) {
                            targetX = playerX;
                            targetY = playerY;

                            if (currentTime - windUpStartTime >= windUpDuration) {
                                isWindingUp = false;
                                if (distanceToPlayer < propertyExtra.attackRange) {
                                    attackJustFired = true;
                                    lastAttackTime = currentTime;
                                }
                            }
                        } else {
                            updateAttacking(deltaSeconds, playerX, playerY);

                            if (currentTime - lastAttackTime >= attackCooldown) {
                                if (distanceToPlayer < propertyExtra.attackRange) {
                                    isWindingUp = true;
                                    windUpStartTime = currentTime;
                                } else {
                                    currentState = State.CHASING;
                                    stateTimer = currentTime;
                                }
                            }
                        }
                        break;
                }

                if (!isCharging && !isSpinning && !isBlinkDashing && !isSlamLeaping && distanceToPlayer > propertyExtra.attackRange * 1.5f) {
                    currentState = State.CHASING;
                    isWindingUp = false;
                    isCharging = false;
                    isPounceRetreating = false;
                    comboCurrentHit = 0;
                    isSpinning = false;
                    isBlinkDashing = false;
                    isSlamLeaping = false;
                    stateTimer = currentTime;
                }
                break;
        }

        if (pendingBossRetreat && isBossTier() && !isCastingSpell && !isSpellWindingUp && !isPounceRetreating
                && !(currentAttackType == AttackType.POUNCE && isWindingUp)) {
            beginBossRetreat(playerX, playerY, currentTime);
        }

        // Update animation
        updateAnimation(currentTime);
    }

    public int getAttackDamage() {
        return attackDamage;
    }

    public int getMagicDamage() {
        return magicDamage;
    }

    public int getDefense() {
        return defense;
    }

    public float getSpeed() {
        return speed;
    }

    public int getMana() {
        return mana;
    }

    public float getAttackRange() {
        return propertyExtra.attackRange;
    }

    /**
     * Update idle behavior
     */
    protected void updateIdle(long deltaTime, float deltaSeconds, int[][] map, int mapWidth, int mapHeight) {
        long currentTime = System.currentTimeMillis();

        // Tigers are more active - change direction every 2-5 seconds
        if (currentTime - stateTimer > 2000 + (int) (Math.random() * 3000)) {
            // Pick a random nearby position
            float angle = (float) (Math.random() * Math.PI * 2);
            float distance = 80 + (float) (Math.random() * 150);

            targetX = x + (float) Math.cos(angle) * distance;
            targetY = y + (float) Math.sin(angle) * distance;

            // Clamp to map bounds
            targetX = Math.max(size, Math.min(targetX, mapWidth - size));
            targetY = Math.max(size, Math.min(targetY, mapHeight - size));

            if (MapSystem.getInstance().isLocationSafe(targetX, targetY)) {
                return;
            }

            stateTimer = currentTime;
        }

        // Move towards target
        moveToTarget(deltaSeconds);
    }

    /**
     * Update chasing behavior - common implementation
     */
    protected void updateChasing(float deltaSeconds, float playerX, float playerY,
                                 int[][] map, int mapWidth, int mapHeight) {
        targetX = playerX;
        targetY = playerY;

        long currentTime = System.currentTimeMillis();
        float dx = playerX - x;
        float dy = playerY - y;
        float distanceToPlayer = (float) Math.sqrt(dx * dx + dy * dy);

        tickSpellWindUp(currentTime, playerX, playerY);

        // If rooted, do not move
        if (isRooted()) {
            return;
        }

        // 法术前摇期间原地蓄力
        if (isSpellWindingUp) {
            return;
        }

        if (isThreatenedCombatTier()) {
            updateChaseDistancePressure(distanceToPlayer, currentTime);
        }

        tryCastGenericSpell(distanceToPlayer, currentTime);

        float chaseSpeed = speed * 1.1f;
        if (isThreatenedCombatTier()) {
            if (currentTime < antiKiteSpeedBoostUntil) {
                chaseSpeed *= 1.48f;
            } else {
                float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
                if (rangeRatio > 1.25f) {
                    chaseSpeed *= 1.14f;
                }
            }
        }
        moveToTargetWithSpeed(deltaSeconds, chaseSpeed);
    }

    /**
     * B 分层交战 + A 追击保底施压（法术 / 突进）。
     */
    protected void updateChaseDistancePressure(float distanceToPlayer, long currentTime) {
        if (distanceToPlayer > propertyExtra.detectionRange) {
            return;
        }
        if (isSpellWindingUp || isCastingSpell || isPounceRetreating) {
            return;
        }

        float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
        long interval = getChasePressureIntervalMs();
        if (currentTime - lastChasePressureSpellTime < interval) {
            return;
        }

        boolean acted = false;
        long spellCd = getChasePressureSpellCooldown();
        if (rangeRatio >= CHASE_MELEE_RATIO && usesGenericFireball()
                && currentTime - lastGenericSpellTime >= spellCd
                && currentTime - lastAttackTime >= 700) {
            beginSpellWindUp(SPELL_GENERIC_FIREBALL);
            lastChasePressureSpellTime = currentTime;
            acted = true;
        }

        if (!acted && rangeRatio >= 1.12f && rangeRatio <= CHASE_MID_MAX_RATIO
                && hasGapCloserAttack()
                && currentTime - lastAttackTime >= (long) (attackCooldown * 0.5f)) {
            pendingChaseGapClose = true;
            lastChasePressureSpellTime = currentTime;
        }
    }

    private long getChasePressureIntervalMs() {
        if (isBossTier()) {
            return 1850;
        }
        if (enemyLevel == EnemyLevel.ELITE) {
            return 2350;
        }
        return 2900;
    }

    private long getChasePressureSpellCooldown() {
        if (isBossTier()) {
            return 1550;
        }
        if (enemyLevel == EnemyLevel.ELITE) {
            return 1950;
        }
        return 2400;
    }

    /** C：长时间风筝触发突进 / 强法术 / 短追加速。 */
    protected void applyAntiKitePunish(float distanceToPlayer, long currentTime) {
        if (hasGapCloserAttack() && currentTime - lastAttackTime >= (long) (attackCooldown * 0.45f)) {
            beginGapCloseAttack(distanceToPlayer, currentTime);
            return;
        }
        if (usesGenericFireball() && currentTime - lastGenericSpellTime >= 900) {
            beginSpellWindUp(SPELL_GENERIC_FIREBALL);
            lastChasePressureSpellTime = currentTime;
            requestGapClose();
            return;
        }
        antiKiteSpeedBoostUntil = currentTime + 2000;
        pendingForceGapClose = true;
    }

    protected void beginGapCloseAttack(float distanceToPlayer, long currentTime) {
        if (currentState != State.CHASING) {
            return;
        }
        pendingForceGapClose = true;
        currentState = State.ATTACKING;
        stateTimer = currentTime;
        selectCurrentAttackType(distanceToPlayer);
        isWindingUp = true;
        windUpStartTime = currentTime;
        attackJustFired = false;
    }

    /**
     * 是否使用通用火球（狐狸精、小青龙等有专属法术的怪物应返回 false）
     */
    public boolean usesGenericFireball() {
        return canCastSpell();
    }

    /**
     * 通用火球数量：首领1颗、精英2颗、BOSS3颗
     */
    public int getGenericFireballCount() {
        if (isBossTier()) {
            return 3;
        } else if (enemyLevel == EnemyLevel.ELITE) {
            return 2;
        } else if (enemyLevel == EnemyLevel.LEADER) {
            return 1;
        }
        return 0;
    }

    /**
     * 根据距离与血量计算通用法术触发概率
     */
    protected float calculateGenericSpellCastChance(float rangeRatio, float hpRatio) {
        float chance;
        if (rangeRatio < 0.45f) {
            chance = 0.05f;
        } else if (rangeRatio < 0.75f) {
            chance = 0.14f;
        } else if (rangeRatio <= 1.3f) {
            chance = 0.38f;
        } else if (rangeRatio <= 2.5f) {
            chance = 0.24f;
        } else {
            chance = 0.07f;
        }

        if (isBossTier()) {
            chance *= 1.25f;
        } else if (enemyLevel == EnemyLevel.ELITE) {
            chance *= 1.22f;
        }
        if (isThreatenedCombatTier() && rangeRatio >= 1.05f && rangeRatio <= CHASE_MID_MAX_RATIO) {
            chance *= 1.35f;
        }
        if (bossPhaseTwo) {
            chance *= 1.6f;
            return Math.min(chance, 0.70f);
        }
        if (hpRatio <= 0.5f) {
            chance *= 1.15f;
        }
        return Math.min(chance, 0.45f);
    }

    /**
     * 近战命中时是否改用火球（概率低于追击施法）
     */
    public boolean rollMeleeSpellSubstitution(float distanceToPlayer) {
        if (!usesGenericFireball()) {
            return false;
        }
        float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
        float hpRatio = maxHealth > 0 ? (float) health / maxHealth : 1f;
        return Math.random() < calculateGenericSpellCastChance(rangeRatio, hpRatio) * 0.35f;
    }

    protected void tryCastGenericSpell(float distanceToPlayer, long currentTime) {
        if (!usesGenericFireball()) {
            return;
        }
        if (isSpellWindingUp || isCastingSpell) {
            return;
        }
        if (currentState != State.CHASING) {
            return;
        }
        if (distanceToPlayer > propertyExtra.detectionRange) {
            return;
        }
        if (currentTime - lastGenericSpellTime < genericSpellCooldown) {
            return;
        }
        if (currentTime - lastAttackTime < 1200) {
            return;
        }
        if (currentTime - lastSpellCastRollTime < SPELL_CAST_CHECK_INTERVAL) {
            return;
        }
        lastSpellCastRollTime = currentTime;

        float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
        float hpRatio = maxHealth > 0 ? (float) health / maxHealth : 1f;
        if (Math.random() >= calculateGenericSpellCastChance(rangeRatio, hpRatio)) {
            return;
        }

        beginSpellWindUp(SPELL_GENERIC_FIREBALL);
        LogUtil.d("Enemy", getName() + " 开始吟唱火球术");
    }

    protected void beginSpellWindUp(int spellId) {
        isSpellWindingUp = true;
        spellWindUpStartTime = System.currentTimeMillis();
        pendingSpellAfterWindUp = spellId;
    }

    protected void tickSpellWindUp(long currentTime, float playerX, float playerY) {
        if (!isSpellWindingUp) {
            return;
        }
        targetX = playerX;
        targetY = playerY;
        if (currentTime - spellWindUpStartTime >= spellWindUpDuration) {
            finishSpellWindUp(currentTime);
        }
    }

    protected void finishSpellWindUp(long currentTime) {
        isSpellWindingUp = false;
        int spellId = pendingSpellAfterWindUp;
        pendingSpellAfterWindUp = SPELL_NONE;

        if (spellId == SPELL_GENERIC_FIREBALL) {
            isCastingSpell = true;
            lastGenericSpellTime = currentTime;
        } else {
            onSpecialSpellWindUpComplete(spellId, currentTime);
        }
    }

    /**
     * 专属法术前摇结束（由子类实现）
     */
    protected void onSpecialSpellWindUpComplete(int spellId, long currentTime) {
        // 子类覆盖
    }

    public void cancelSpellCasting() {
        isSpellWindingUp = false;
        isCastingSpell = false;
        pendingSpellAfterWindUp = SPELL_NONE;
    }

    public boolean isSpellWindingUp() {
        return isSpellWindingUp;
    }

    public float getSpellWindUpProgress() {
        if (!isSpellWindingUp) {
            return 0f;
        }
        long elapsed = System.currentTimeMillis() - spellWindUpStartTime;
        return Math.min(1.0f, (float) elapsed / spellWindUpDuration);
    }

    /**
     * Update attacking behavior - common implementation
     */
    protected void updateAttacking(float deltaSeconds, float playerX, float playerY) {
        targetX = playerX;
        targetY = playerY;

        float dx = playerX - x;
        float dy = playerY - y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            float optimalDistance = propertyExtra.attackRange * 0.7f;
            if (distance > optimalDistance) {
                float moveX = (dx / distance) * speed * 0.5f * deltaSeconds;
                float moveY = (dy / distance) * speed * 0.5f * deltaSeconds;

                x += moveX;
                y += moveY;
            }
        }

        /*long currentTime = System.currentTimeMillis();
        if (currentTime - lastAttackTime > attackCooldown) {
            performAttack();
            lastAttackTime = currentTime;
        }*/
    }

    /**
     * Move towards target position
     */
    protected void moveToTarget(float deltaSeconds) {
        moveToTargetWithSpeed(deltaSeconds, speed);
    }

    /**
     * Move towards target with specific speed
     */
    protected void moveToTargetWithSpeed(float deltaSeconds, float speed) {
        float dx = targetX - x;
        float dy = targetY - y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        float moveSpeed = (130 + speed * 0.8f);
        float speedRatio = 1f;
        if (isSlowed()) {
            speedRatio = 0.5f;
        }

        if (distance > 5) {
            float moveX = (dx / distance) * moveSpeed * deltaSeconds * speedRatio;
            float moveY = (dy / distance) * moveSpeed * deltaSeconds * speedRatio;

            float newX = x + moveX;
            float newY = y + moveY;

            // 地形检测
            int tileSize = TILE_SIZE;
            int[][] map = MapSystem.getInstance().getCurMapInfo().getMapData();
            if (map != null) {
                int gridX = (int) (newX / tileSize);
                int gridY = (int) (newY / tileSize);
                if (gridX >= 0 && gridX < map[0].length && gridY >= 0 && gridY < map.length) {
                    int terrain = map[gridY][gridX];
                    // 检查是否可通行（精英/BOSS不受迷宫围墙阻挡）
                    boolean blocked = (terrain == MapGenerator.LAKE || terrain == MapGenerator.SCENIC_POND || terrain == MapGenerator.LAVA
                            || terrain == MapGenerator.VILLAGE_NO_PASS
                            || (terrain == MazeGenerator.MAZE_WALL && !ignoresMazeWall())
                            || terrain == MapGenerator.RIVER || terrain == MapGenerator.MOUNTAIN
                            || terrain == MapGenerator.CITY_WALL);
                    if (!blocked) {
                        x = newX;
                        y = newY;
                    }
                } else {
                    x = newX;
                    y = newY;
                }
            } else {
                x = newX;
                y = newY;
            }
        }
    }

    /**
     * Perform attack - can be overridden by subclass
     */
    protected void performAttack() {
        // Default attack - can be customized by subclasses
    }

    /**
     * Update animation frame
     */
    protected void updateAnimation(long currentTime) {
        if (currentTime - lastAnimUpdate > 150) {
            animFrame = (animFrame + 1) % 4;
            lastAnimUpdate = currentTime;

            bobOffset = (float) Math.sin(animFrame * Math.PI / 2) * 3;
        }
    }

    // Getters
    public State getState() {
        return currentState;
    }

    /**
     * Add available attack type for this enemy
     */
    protected void addAvailableAttackType(AttackType type) {
        availableAttackTypes.add(type);
    }

    /**
     * 根据距离、血量与上次招式加权选择攻击类型
     */
    protected void selectCurrentAttackType(float distanceToPlayer) {
        if (availableAttackTypes.isEmpty()) {
            currentAttackType = AttackType.MELEE;
            lastSelectedAttackType = AttackType.MELEE;
            resetAttackSelectionState();
            return;
        }

        float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
        float hpRatio = maxHealth > 0 ? (float) health / maxHealth : 1f;

        List<AttackType> candidates = new ArrayList<>(availableAttackTypes);
        if (candidates.size() > 1) {
            boolean bossPunish = false;
            boolean meleeStuck = false;
            if (isBossTier()) {
                Player player = GameEngine.getInstance().getPlayer();
                if (player != null && (player.isChanneling() || player.isRecentlyHealing() || player.isDashing())) {
                    bossPunish = true;
                }
                meleeStuck = meleeStickMs >= 2500;
            }

            if (isThreatenedCombatTier() && (pendingForceGapClose || rangeRatio > 1.08f || bossPunish)) {
                pendingForceGapClose = false;
                List<AttackType> gapClosers = filterGapCloserAttacks(availableAttackTypes);
                if (!gapClosers.isEmpty()) {
                    candidates = gapClosers;
                }
            } else if ((isBossTier() || enemyLevel == EnemyLevel.ELITE) && rangeRatio > CHASE_MID_MAX_RATIO
                    && hasGapCloserAttack()) {
                List<AttackType> gapClosers = filterGapCloserAttacks(candidates);
                if (!gapClosers.isEmpty()) {
                    candidates = gapClosers;
                }
            } else if (isBossTier() && meleeStuck) {
                List<AttackType> finishers = filterFinisherAttacks(availableAttackTypes);
                if (!finishers.isEmpty()) {
                    candidates = finishers;
                    meleeStickMs = 0;
                }
            } else if (rangeRatio > 0.85f) {
                List<AttackType> gapClosers = filterGapCloserAttacks(candidates);
                if (!gapClosers.isEmpty()) {
                    candidates = gapClosers;
                }
            } else if (rangeRatio < 0.45f) {
                List<AttackType> meleeTypes = filterMeleeAttacks(candidates);
                if (!meleeTypes.isEmpty()) {
                    candidates = meleeTypes;
                }
            }

            // BOSS 低血量：优先使用高威胁招式
            if (isBossTier() && hpRatio <= 0.5f && !bossPunish) {
                List<AttackType> finisherTypes = filterFinisherAttacks(candidates);
                if (!finisherTypes.isEmpty()) {
                    candidates = finisherTypes;
                }
            }
        }

        currentAttackType = pickWeightedAttack(candidates, rangeRatio, hpRatio);
        lastSelectedAttackType = currentAttackType;
        resetAttackSelectionState();
    }

    /**
     * 是否进入攻击状态（突进类技能允许在略远距离开手）
     */
    protected boolean shouldBeginAttacking(float distanceToPlayer, long currentTime) {
        if (currentAttackType == AttackType.POUNCE && currentTime - lastAttackTime < attackCooldown) {
            return false;
        }
        float rangeRatio = distanceToPlayer / Math.max(propertyExtra.attackRange, 1f);
        if (distanceToPlayer < propertyExtra.attackRange) {
            return true;
        }
        if (isThreatenedCombatTier()) {
            if (rangeRatio <= CHASE_MELEE_RATIO) {
                return true;
            }
            if (hasGapCloserAttack() && rangeRatio <= 1.38f
                    && currentTime - lastAttackTime >= (long) (attackCooldown * 0.55f)) {
                return true;
            }
        }
        if (distanceToPlayer < propertyExtra.attackRange * 1.2f && hasGapCloserAttack()) {
            return rangeRatio >= 0.75f;
        }
        return false;
    }

    protected boolean hasGapCloserAttack() {
        for (AttackType type : availableAttackTypes) {
            if (isGapCloserAttack(type)) {
                return true;
            }
        }
        return false;
    }

    protected boolean isGapCloserAttack(AttackType type) {
        return type == AttackType.POUNCE
                || type == AttackType.CHARGE
                || type == AttackType.BLINK_STRIKE
                || type == AttackType.LEAP_SLAM;
    }

    protected boolean isMeleeAttack(AttackType type) {
        return type == AttackType.MELEE
                || type == AttackType.COMBO
                || type == AttackType.DRAIN_BITE
                || type == AttackType.POISON_STRIKE
                || type == AttackType.SPIN_ATTACK;
    }

    /** 该攻击类型命中时是否尝试对玩家施加中毒 */
    public static boolean causesPoisonOnHit(AttackType type) {
        return type == AttackType.POISON_STRIKE;
    }

    /** 当前攻击命中时的中毒触发概率（仅 {@link #causesPoisonOnHit} 为 true 时有效） */
    public float getPoisonHitChance() {
        return causesPoisonOnHit(currentAttackType) ? 1f : 0f;
    }

    /** 毒击前摇结束且判定命中时回调，子类可附加吸血等效果 */
    protected void onPoisonStrikeLanded() {
    }

    protected boolean isFinisherAttack(AttackType type) {
        return type == AttackType.LEAP_SLAM
                || type == AttackType.POUNCE
                || type == AttackType.BLINK_STRIKE
                || type == AttackType.CHARGE
                || type == AttackType.SPIN_ATTACK;
    }

    protected List<AttackType> filterGapCloserAttacks(List<AttackType> types) {
        List<AttackType> filtered = new ArrayList<>();
        for (AttackType type : types) {
            if (isGapCloserAttack(type)) {
                filtered.add(type);
            }
        }
        return filtered;
    }

    protected List<AttackType> filterMeleeAttacks(List<AttackType> types) {
        List<AttackType> filtered = new ArrayList<>();
        for (AttackType type : types) {
            if (isMeleeAttack(type)) {
                filtered.add(type);
            }
        }
        return filtered;
    }

    protected List<AttackType> filterFinisherAttacks(List<AttackType> types) {
        List<AttackType> filtered = new ArrayList<>();
        for (AttackType type : types) {
            if (isFinisherAttack(type)) {
                filtered.add(type);
            }
        }
        return filtered;
    }

    /**
     * 计算各攻击类型权重（子类可覆盖以定制物种战术）
     */
    protected float calculateAttackWeight(AttackType type, float rangeRatio, float hpRatio) {
        float weight;

        switch (type) {
            case MELEE:
                weight = rangeRatio < 0.5f ? 3.0f : (rangeRatio < 0.85f ? 2.0f : 0.4f);
                break;
            case COMBO:
                weight = rangeRatio < 0.75f ? 2.8f : 0.9f;
                break;
            case DRAIN_BITE:
                weight = rangeRatio < 0.65f ? 2.5f : 0.7f;
                if (hpRatio < 0.5f) {
                    weight *= 1.6f;
                }
                break;
            case POISON_STRIKE:
                weight = rangeRatio < 0.65f ? 2.6f : 0.75f;
                break;
            case SPIN_ATTACK:
                weight = rangeRatio < 0.9f ? 2.2f : 0.5f;
                break;
            case POUNCE:
                if (rangeRatio < 0.35f) {
                    weight = 0.5f;
                } else if (rangeRatio <= 1.05f) {
                    weight = 3.2f;
                } else {
                    weight = 1.5f;
                }
                break;
            case CHARGE:
                if (rangeRatio >= 0.35f && rangeRatio <= 1.0f) {
                    weight = 3.0f;
                } else {
                    weight = 1.0f;
                }
                break;
            case BLINK_STRIKE:
                weight = rangeRatio >= 0.5f ? 2.8f : 0.6f;
                break;
            case LEAP_SLAM:
                weight = rangeRatio >= 0.4f ? 2.0f : 0.7f;
                if (hpRatio <= 0.5f) {
                    weight *= 2.2f;
                }
                if (isBossTier()) {
                    weight *= 1.4f;
                }
                break;
            default:
                weight = 1.0f;
                break;
        }

        if (type == lastSelectedAttackType) {
            weight *= 0.2f;
        }

        return Math.max(weight, 0.05f);
    }

    protected AttackType pickWeightedAttack(List<AttackType> candidates, float rangeRatio, float hpRatio) {
        if (candidates.isEmpty()) {
            return AttackType.MELEE;
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }

        float totalWeight = 0f;
        float[] weights = new float[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            weights[i] = calculateAttackWeight(candidates.get(i), rangeRatio, hpRatio);
            totalWeight += weights[i];
        }

        float roll = (float) Math.random() * totalWeight;
        float cumulative = 0f;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (roll <= cumulative) {
                return candidates.get(i);
            }
        }
        return candidates.get(candidates.size() - 1);
    }

    protected void resetAttackSelectionState() {
        isCharging = false;
        comboCurrentHit = 0;
        comboHitStartTime = System.currentTimeMillis();
    }

    /**
     * Get current attack type
     */
    public AttackType getCurrentAttackType() {
        return currentAttackType;
    }

    /**
     * Set current attack type
     */
    public void setCurrentAttackType(AttackType type) {
        this.currentAttackType = type;
    }

    /**
     * Check if enemy can attack (cooldown expired)
     */
    public boolean canAttack() {
        long currentTime = System.currentTimeMillis();
        return (currentTime - lastAttackTime) >= attackCooldown;
    }

    /**
     * Check if enemy can cast magic spell
     */
    public boolean canCastSpell() {
        return (isBossTier() || enemyLevel == EnemyLevel.ELITE || enemyLevel == EnemyLevel.LEADER);
    }

    /**
     * 精英/BOSS无视迷宫围墙阻挡
     */
    public boolean ignoresMazeWall() {
        return (isBossTier() || enemyLevel == EnemyLevel.ELITE);
    }

    /**
     * Cast magic spell - returns target position for projectile
     */
    public float[] castMagicSpell(float playerX, float playerY) {
        if (!canCastSpell()) return null;

        // Return player position as target
        return new float[]{playerX, playerY};
    }

    /**
     * Set last attack time
     */
    public void setLastAttackTime(long time) {
        this.lastAttackTime = time;
    }

    /**
     * Get last attack time
     */
    public long getLastAttackTime() {
        return lastAttackTime;
    }

    /**
     * Check if attack just fired (consumed once by GameEngine)
     */
    public boolean consumeAttackFired() {
        boolean fired = attackJustFired;
        attackJustFired = false;
        return fired;
    }

    /**
     * Consume pending drain heal amount (consumed once by GameEngine)
     */
    public int consumeDrainHeal() {
        int heal = pendingDrainHeal;
        pendingDrainHeal = 0;
        return heal;
    }

    /**
     * Heal the enemy, capped at maxHealth
     */
    public void heal(int amount) {
        health = Math.min(maxHealth, health + amount);
    }

    /**
     * Get attack cooldown progress (0-1)
     */
    public float getAttackCooldownProgress() {
        long currentTime = System.currentTimeMillis();
        long timeSinceLastAttack = currentTime - lastAttackTime;

        if (timeSinceLastAttack >= attackCooldown) {
            return 1.0f; // Ready to attack
        }

        return (float) timeSinceLastAttack / attackCooldown;
    }

    /**
     * Get experience reward when this enemy is killed
     */
    public int getExperienceReward() {
        float factor = 1f;
        if (isBossTier()) {
            factor = 30f;
        } else if (enemyLevel == EnemyLevel.ELITE) {
            factor = 8f;
        } else if (enemyLevel == EnemyLevel.LEADER) {
            factor = 2f;
        }
        return (int) (Utils.getWaveValueInt(propertyExtra.rewardExp, 0.1f) * factor);
    }

    /**
     * Get money reward when this enemy is killed
     */
    public int getMoneyReward() {
        float factor = 1f;
        if (isBossTier()) {
            factor = 30f;
        } else if (enemyLevel == EnemyLevel.ELITE) {
            factor = 8f;
        } else if (enemyLevel == EnemyLevel.LEADER) {
            factor = 2f;
        }
        return (int) (Utils.getWaveValueInt(propertyExtra.rewardMoney, 0.1f) * factor);
    }

    @Override
    public int getHealth() {
        return health;
    }

    @Override
    public int getMaxHealth() {
        return maxHealth;
    }

    /**
     * 战宠: 直接设置当前血量(用于存档恢复/疗伤)。
     */
    public void setHealth(int hp) {
        this.health = Math.max(0, Math.min(maxHealth, hp));
    }

    /**
     * Check if enemy is currently casting a spell
     */
    public boolean isCastingSpell() {
        return isCastingSpell;
    }

    /**
     * Reset casting state
     */
    public void resetCastingState() {
        isCastingSpell = false;
    }

    public void setExhibitionMode(boolean exhibitionMode) {
        this.exhibitionMode = exhibitionMode;
        if (exhibitionMode) {
            currentState = State.IDLE;
            isAggroed = false;
        }
    }

    public boolean isExhibitionMode() {
        return exhibitionMode;
    }

    public void wakeFromExhibition() {
        if (!exhibitionMode) {
            return;
        }
        exhibitionMode = false;
        isAggroed = true;
        aggroEndTime = System.currentTimeMillis() + 10 * 60 * 1000;
        currentState = State.CHASING;
        GameEngine engine = GameEngine.getInstance();
        if (engine != null) {
            engine.onGalleryExhibitAwakened(this);
        }
    }

    public void updateDisplayOnly(long deltaTime) {
        updateAnimation(System.currentTimeMillis());
    }

    public boolean takeDamage(int damage) {
        if (exhibitionMode) {
            wakeFromExhibition();
        }
        long currentTime = System.currentTimeMillis();

        // Check if invincible
        if (isInvincible && currentTime < invincibleEndTime) {
            return false; // No damage taken
        }

        // Apply damage
        health -= damage;
        lastDamageTime = currentTime;

        // Trigger hit flash (red tint)
        triggerHitFlash();

        if (isJinGangState) {
            health = Math.max(1, health);
        }

        // When damaged, automatically enter CHASING state and set aggro.
        // BOSS 受击只扣血，不打断当前招式。
        if (isAlive()) {
            boolean holdAction = isBossTier();
            if (!holdAction) {
                currentState = State.CHASING;
                stateTimer = currentTime;
                isWindingUp = false;
                isCharging = false;
                isPounceRetreating = false;
                comboCurrentHit = 0;
                isSpinning = false;
                isBlinkDashing = false;
                isSlamLeaping = false;
                cancelSpellCasting();
            }

            // Set aggro timer - enemy will chase for 10 seconds after being hit
            isAggroed = true;
            aggroEndTime = currentTime + 10000; // 10 seconds

            LogUtil.d("Enemy", getName() + " was damaged! Aggroed for 10 seconds");

            if (isBossTier() && health <= maxHealth * 0.5f) {
                if (!hasSummonedMinions) {
                    pendingSummon = true;
                }
                if (!bossPhaseTwo) {
                    bossPhaseTwo = true;
                    windUpDuration = Math.max(180L, (long) (windUpDuration * 0.65f));
                    spellWindUpDuration = Math.max(220L, (long) (spellWindUpDuration * 0.65f));
                    attackCooldown = Math.max(700L, (long) (attackCooldown * 0.7f));
                    pendingPhaseTwoMechanic = true;
                    interruptBossRetreat();
                }
                if (!bossEnraged && health <= maxHealth * 0.3f) {
                    bossEnraged = true;
                    windUpDuration = Math.max(140L, (long) (windUpDuration * 0.8f));
                    attackCooldown = Math.max(550L, (long) (attackCooldown * 0.85f));
                }
            }
            registerBossHit();
        }

        // Check if dead
        if (health <= 0) {
            health = 0;
            return true; // Died
        }

        return false; // Still alive
    }

    /**
     * Check if this BOSS has a pending summon request
     */
    public boolean isPendingSummon() {
        return pendingSummon;
    }

    /**
     * Mark summon as consumed (called by GameEngine after spawning minions)
     */
    public void markSummoned() {
        pendingSummon = false;
        hasSummonedMinions = true;
    }

    public boolean isBossPhaseTwo() {
        return bossPhaseTwo;
    }

    public boolean isPendingPhaseTwoMechanic() {
        return pendingPhaseTwoMechanic;
    }

    public void consumePhaseTwoMechanic() {
        pendingPhaseTwoMechanic = false;
    }

    /** 前摇、冲锋、连击、施法、猛扑撤退进行中。 */
    public boolean isCommittedAction() {
        return isWindingUp || isCharging || isSpinning || isBlinkDashing || isSlamLeaping
                || isSpellWindingUp || isCastingSpell || isPounceRetreating
                || (currentState == State.ATTACKING && currentAttackType == AttackType.COMBO && comboCurrentHit > 0);
    }

    @Override
    public void applyCC(CrowdControlType type, long durationMillis) {
        if (isBossTier()) {
            if (type == CrowdControlType.STUN || type == CrowdControlType.FREEZE || type == CrowdControlType.ROOT) {
                if (bossPhaseTwo || bossEnraged) {
                    return;
                }
                durationMillis = Math.min(durationMillis, 300L);
            }
        }
        super.applyCC(type, durationMillis);
    }

    @Override
    public void applyKnockback(float fromX, float fromY, float force, long durationMillis) {
        if (exhibitionMode) {
            return;
        }
        if (isBossTier()) {
            if (bossPhaseTwo || bossEnraged) {
                return;
            }
            force *= 0.25f;
            durationMillis = Math.max(40L, (long) (durationMillis * 0.4f));
        }
        super.applyKnockback(fromX, fromY, force, durationMillis);
    }

    /** 一套攻击或短时间连吃三下之后后撤。二阶段不再后撤。猛扑自带撤退，不再叠一次。 */
    public void requestBossRetreat() {
        if (!isBossTier() || bossRetreating || bossPhaseTwo) {
            return;
        }
        if (currentAttackType == AttackType.POUNCE) {
            return;
        }
        pendingBossRetreat = true;
    }

    public void requestGapClose() {
        if (!isThreatenedCombatTier()) {
            return;
        }
        pendingForceGapClose = true;
        if (isBossTier()) {
            interruptBossRetreat();
        }
    }

    public boolean consumePostRetreatFireball() {
        if (!pendingPostRetreatFireball) {
            return false;
        }
        pendingPostRetreatFireball = false;
        return true;
    }

    public boolean isBossEnraged() {
        return bossEnraged;
    }

    public void markPhaseTwoMinion() {
        phaseTwoMinion = true;
    }

    public boolean isPhaseTwoMinion() {
        return phaseTwoMinion;
    }

    protected void interruptBossRetreat() {
        bossRetreating = false;
        pendingBossRetreat = false;
    }

    private void registerBossHit() {
        if (!isBossTier()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - bossHitWindowStart > 1600) {
            bossHitWindowStart = now;
            bossHitCount = 1;
        } else {
            bossHitCount++;
        }
        if (bossHitCount >= 3) {
            bossHitCount = 0;
            bossHitWindowStart = now;
            requestBossRetreat();
        }
    }

    private boolean advanceBossRetreat(float deltaSeconds, int mapWidth, int mapHeight, long currentTime) {
        if (!bossRetreating) {
            return false;
        }
        if (currentTime >= bossRetreatEndTime) {
            bossRetreating = false;
            pendingPostRetreatFireball = true;
            pendingForceGapClose = true;
            return false;
        }
        targetX = x + bossRetreatDx * 240f;
        targetY = y + bossRetreatDy * 240f;
        moveToTargetWithSpeed(deltaSeconds, Math.max(speed, 80) * 1.4f);
        x = Math.max(size, Math.min(x, mapWidth - size));
        y = Math.max(size, Math.min(y, mapHeight - size));
        updateAnimation(currentTime);
        return true;
    }

    private void beginBossRetreat(float playerX, float playerY, long currentTime) {
        pendingBossRetreat = false;
        bossRetreating = true;
        bossRetreatEndTime = currentTime + 500;
        float dx = x - playerX;
        float dy = y - playerY;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1f) {
            dx = 0f;
            dy = 1f;
            len = 1f;
        }
        dx /= len;
        dy /= len;
        if (Math.random() < 0.5) {
            float side = Math.random() < 0.5 ? 1f : -1f;
            float px = -dy * side;
            float py = dx * side;
            dx = dx * 0.35f + px * 0.85f;
            dy = dy * 0.35f + py * 0.85f;
        }
        bossRetreatDx = dx;
        bossRetreatDy = dy;
        isWindingUp = false;
        currentState = State.CHASING;
    }

    @Override
    public void setName(String name) {
        this.name = name;
        if (uniqueBossSpecies) {
            return;
        }
        if (enemyLevel == EnemyLevel.STAGE_BOSS) {
            this.name = name + "关卡BOSS";
        } else if (enemyLevel == EnemyLevel.BOSS) {
            this.name = name + "BOSS";
        } else if (enemyLevel == EnemyLevel.ELITE) {
            this.name = name + "精英";
        } else if (enemyLevel == EnemyLevel.LEADER) {
            this.name = name + "首领";
        }
    }

    protected void becomeUniqueBoss() {
        enemyLevel = EnemyLevel.STAGE_BOSS;
        uniqueBossSpecies = true;
    }

    /**
     * Add possible drop item
     */
    public void addPossibleDrop(Item item) {
        possibleDrops.add(item);
    }

    /**
     * Get dropped items when enemy dies
     */
    public List<ItemStack> getDrops() {
        List<ItemStack> drops = new ArrayList<>();

        getPossibleDropList();

        if (!possibleDrops.isEmpty()) {
            int numDrops = (int) (Math.random() * 2);
            if (isBossTier()) {
                numDrops = 3 + (int) (Math.random() * 3);
            } else if (enemyLevel == EnemyLevel.ELITE) {
                numDrops = 1 + (int) (Math.random() * 3);
            } else if (enemyLevel == EnemyLevel.LEADER) {
                numDrops = (int) (Math.random() * 3);
            }
            drops.addAll(ProssibleDropsUtil.rollDrops(possibleDrops, this, numDrops));
        }

        // 技能书掉落: 精英 2% 概率, BOSS 20% 概率
        double skillBookChance = 0;
        if (isBossTier()) {
            skillBookChance = 0.20;
        } else if (enemyLevel == EnemyLevel.ELITE) {
            skillBookChance = 0.02;
        } else if (enemyLevel == EnemyLevel.LEADER) {
            skillBookChance = 3 / 10000.0;
        } else {
            skillBookChance = 1 / 10000.0;
        }

        if (skillBookChance > 0 && Math.random() < skillBookChance) {
            // 随机选择一个主技能书
            com.game.dream.enums.SkillType[] mainSkills = {
                    com.game.dream.enums.SkillType.MAIN_FIREBALL,
                    com.game.dream.enums.SkillType.MAIN_SwordQi,
                    com.game.dream.enums.SkillType.MAIN_ICE_BOLT,
                    com.game.dream.enums.SkillType.MAIN_LIGHTNING,
                    com.game.dream.enums.SkillType.MAIN_FeiShaZouShi,
                    com.game.dream.enums.SkillType.MAIN_ROOT,
                    com.game.dream.enums.SkillType.MAIN_WanJianGuiZong,
                    com.game.dream.enums.SkillType.MAIN_JinGangHuTi,
                    com.game.dream.enums.SkillType.MAIN_MiaoShouHuiChun,
                    com.game.dream.enums.SkillType.MAIN_LianQiHuaShen,
                    com.game.dream.enums.SkillType.MAIN_DuWuZhen,
            };
            com.game.dream.enums.SkillType randomSkill = mainSkills[(int) (Math.random() * mainSkills.length)];
            Item skillBook = com.game.dream.item.ItemCreator.createSkillBook(randomSkill);
            drops.add(new ItemStack(skillBook, 1));
        }

        return drops;
    }

    public abstract List<Item> getPossibleDropList();

    /**
     * Set attack shape
     */
    public void setAttackShape(AttackShape shape) {
        this.attackShape = shape;
    }

    /**
     * Check if enemy is currently in attack wind-up phase
     */
    public boolean isWindingUp() {
        return isWindingUp;
    }

    /**
     * Cancel wind-up (e.g., when stunned by dash)
     */
    public void setWindingUpFalse() {
        isWindingUp = false;
        isCharging = false;
        isPounceRetreating = false;
        comboCurrentHit = 0;
        isSpinning = false;
        isBlinkDashing = false;
        isSlamLeaping = false;
        cancelSpellCasting();
    }

    /**
     * Get wind-up progress (0-1, 1 = about to attack)
     */
    public float getWindUpProgress() {
        if (!isWindingUp) return 0f;
        long elapsed = System.currentTimeMillis() - windUpStartTime;
        return Math.min(1.0f, (float) elapsed / windUpDuration);
    }

    /**
     * Draw attack wind-up warning indicator above enemy
     */
    @Override
    public void draw(Canvas canvas, int offsetX, int offsetY) {
        super.draw(canvas, offsetX, offsetY);

        if (isSpellWindingUp) {
            drawSpellWindUpIndicator(canvas, offsetX, offsetY, getSpellWindUpProgress());
        }

        if (isWindingUp) {
            float screenX = getX() + offsetX;
            float screenY = getY() + offsetY;
            float progress = getWindUpProgress();

            // 绘制警告标记: 红色感叹号，随前摇进度变大变亮
            Paint warnPaint = new Paint();
            warnPaint.setAntiAlias(true);
            int alpha = (int) (80 + progress * 175);
            warnPaint.setColor(Color.argb(alpha, 255, 50, 50));
            warnPaint.setTextSize(16 + progress * 10);
            warnPaint.setTextAlign(Paint.Align.CENTER);
            warnPaint.setFakeBoldText(true);
            canvas.drawText("!", screenX, screenY - getSize() - 25 - (int)(progress * 8), warnPaint);

            // 脚下红色警告圈
            Paint circlePaint = new Paint();
            circlePaint.setAntiAlias(true);
            circlePaint.setColor(Color.argb((int)(progress * 60), 255, 0, 0));
            circlePaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(screenX, screenY, getSize() * (0.5f + progress * 0.3f), circlePaint);

            // 攻击范围预警: 根据攻击形状绘制不同区域
            Paint rangePaint = new Paint();
            rangePaint.setAntiAlias(true);
            int strokeAlpha = (int) (100 + progress * 155);  // 100~255
            int fillAlpha = (int) (30 + progress * 50);      // 30~80

            switch (attackShape) {
                case ARC: {
                    // 扇形: 朝玩家方向的120度角区域
                    float dx = targetX - getX();
                    float dy = targetY - getY();
                    float angleToTarget = (float) Math.toDegrees(Math.atan2(dy, dx));
                    float arcSpan = 120f;
                    RectF arcRect = new RectF(
                            screenX - propertyExtra.attackRange, screenY - propertyExtra.attackRange,
                            screenX + propertyExtra.attackRange, screenY + propertyExtra.attackRange);
                    // 描边
                    rangePaint.setColor(Color.argb(strokeAlpha, 255, 60, 60));
                    rangePaint.setStyle(Paint.Style.STROKE);
                    rangePaint.setStrokeWidth(3);
                    canvas.drawArc(arcRect, angleToTarget - arcSpan / 2, arcSpan, true, rangePaint);
                    // 填充
                    rangePaint.setColor(Color.argb(fillAlpha, 255, 0, 0));
                    rangePaint.setStyle(Paint.Style.FILL);
                    canvas.drawArc(arcRect, angleToTarget - arcSpan / 2, arcSpan, true, rangePaint);
                    break;
                }
                case RECT: {
                    // 矩形: 朝玩家方向的长方形区域
                    float dx = targetX - getX();
                    float dy = targetY - getY();
                    float dist = (float) Math.sqrt(dx * dx + dy * dy);
                    float dirX = dist > 0 ? dx / dist : 1;
                    float dirY = dist > 0 ? dy / dist : 0;
                    float perpX = -dirY;
                    float perpY = dirX;
                    float halfW = propertyExtra.attackRange * 0.5f;
                    float len = propertyExtra.attackRange * 1.5f;
                    // 矩形四个顶点 (从敌人前方延伸)
                    Path rectPath = new Path();
                    float x1 = screenX + perpX * halfW;
                    float y1 = screenY + perpY * halfW;
                    float x2 = screenX + dirX * len + perpX * halfW;
                    float y2 = screenY + dirY * len + perpY * halfW;
                    float x3 = screenX + dirX * len - perpX * halfW;
                    float y3 = screenY + dirY * len - perpY * halfW;
                    float x4 = screenX - perpX * halfW;
                    float y4 = screenY - perpY * halfW;
                    rectPath.moveTo(x1, y1);
                    rectPath.lineTo(x2, y2);
                    rectPath.lineTo(x3, y3);
                    rectPath.lineTo(x4, y4);
                    rectPath.close();
                    // 描边
                    rangePaint.setColor(Color.argb(strokeAlpha, 255, 60, 60));
                    rangePaint.setStyle(Paint.Style.STROKE);
                    rangePaint.setStrokeWidth(3);
                    canvas.drawPath(rectPath, rangePaint);
                    // 填充
                    rangePaint.setColor(Color.argb(fillAlpha, 255, 0, 0));
                    rangePaint.setStyle(Paint.Style.FILL);
                    canvas.drawPath(rectPath, rangePaint);
                    break;
                }
                default: {
                    // 圆形: 以敌人为中心的圆
                    rangePaint.setColor(Color.argb(strokeAlpha, 255, 60, 60));
                    rangePaint.setStyle(Paint.Style.STROKE);
                    rangePaint.setStrokeWidth(3);
                    canvas.drawCircle(screenX, screenY, propertyExtra.attackRange, rangePaint);
                    rangePaint.setStyle(Paint.Style.FILL);
                    rangePaint.setColor(Color.argb(fillAlpha, 255, 0, 0));
                    canvas.drawCircle(screenX, screenY, propertyExtra.attackRange, rangePaint);
                    break;
                }
            }
        }
    }

    /**
     * 绘制法术前摇指示（蓝色「咒」字 + 魔法圈）
     */
    protected void drawSpellWindUpIndicator(Canvas canvas, int offsetX, int offsetY, float progress) {
        float screenX = getX() + offsetX;
        float screenY = getY() + offsetY;

        Paint spellPaint = new Paint();
        spellPaint.setAntiAlias(true);
        int alpha = (int) (90 + progress * 165);
        spellPaint.setColor(Color.argb(alpha, 120, 80, 255));
        spellPaint.setTextSize(14 + progress * 8);
        spellPaint.setTextAlign(Paint.Align.CENTER);
        spellPaint.setFakeBoldText(true);
        canvas.drawText("咒", screenX, screenY - getSize() - 20 - (int) (progress * 6), spellPaint);

        Paint circlePaint = new Paint();
        circlePaint.setAntiAlias(true);
        circlePaint.setColor(Color.argb((int) (progress * 70), 100, 60, 255));
        circlePaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(screenX, screenY, getSize() * (0.4f + progress * 0.25f), circlePaint);

        Paint ringPaint = new Paint();
        ringPaint.setAntiAlias(true);
        ringPaint.setColor(Color.argb((int) (100 + progress * 155), 160, 120, 255));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(2 + progress * 2);
        canvas.drawCircle(screenX, screenY, getSize() * (0.55f + progress * 0.35f), ringPaint);
    }

    /**
     * Set enemy level (used for summoning minions)
     */
    public void setEnemyLevel(EnemyLevel level) {
        this.enemyLevel = level;
    }

    /**
     * 万妖台：强制提升为 BOSS 体型与属性（与野生刷新出 BOSS 时同一套倍率）。
     * 已经是关卡 BOSS 的保持原属性，只统一成 BOSS 类型。
     */
    public void forceAsBoss() {
        if (enemyLevel == EnemyLevel.STAGE_BOSS) {
            uniqueBossSpecies = true;
            enemyLevel = EnemyLevel.BOSS;
            String stageName = stripRankSuffix(this.name);
            if (stageName != null && !stageName.isEmpty()) {
                setName(stageName);
            }
            return;
        }
        if (enemyLevel != EnemyLevel.BOSS) {
            size = baseSize * 3;
            int hp = Math.max(1, baseMaxHealth) * 40;
            int atk = Math.max(1, baseAttackDamage) * 5;
            int def = Math.max(1, baseDefense) * 6;
            int spd = Math.max(1, baseSpeed) * 6;
            int mp = Math.max(1, baseMana) * 5;
            setProperty(hp, atk, def, spd, mp);
        } else {
            size = Math.max(size, baseSize * 3);
        }
        enemyLevel = EnemyLevel.BOSS;
        health = maxHealth;
        String baseName = stripRankSuffix(this.name);
        if (baseName != null && !baseName.isEmpty()) {
            setName(baseName);
        }
    }

    private static String stripRankSuffix(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return rawName;
        }
        if (rawName.endsWith("关卡BOSS")) {
            return rawName.substring(0, rawName.length() - 6);
        }
        if (rawName.endsWith("BOSS")) {
            return rawName.substring(0, rawName.length() - 4);
        }
        if (rawName.endsWith("精英") || rawName.endsWith("首领")) {
            return rawName.substring(0, rawName.length() - 2);
        }
        return rawName;
    }

    /**
     * Set aggro state (used for summoning minions to actively chase player)
     * @param durationMs how long to stay aggroed in milliseconds
     */
    public void setAggro(long durationMs) {
        this.isAggroed = true;
        this.aggroEndTime = System.currentTimeMillis() + durationMs;
    }

    public boolean isCaptureLocked() {
        return System.currentTimeMillis() < captureLockUntil;
    }

    /** 捕捉失败：短时无法再抓、回复部分气血并进入仇恨。 */
    public void applyCaptureFailPenalty(long lockMs, float healRatio) {
        captureLockUntil = System.currentTimeMillis() + Math.max(0, lockMs);
        int heal = Math.max(1, (int) (maxHealth * healRatio));
        setHealth(health + heal);
        setAggro(8000);
    }

    /**
     * Apply burn DOT effect
     * @param damagePerSecond burn damage per second
     * @param durationMs burn duration in milliseconds
     */
    public void applyBurn(int damagePerSecond, long durationMs) {
        this.burnDamagePerSecond = damagePerSecond;
        this.burnEndTime = System.currentTimeMillis() + durationMs;
        this.burnLastTickTime = System.currentTimeMillis();
    }

    /**
     * Check if enemy is burning
     */
    public boolean isBurning() {
        return burnDamagePerSecond > 0 && System.currentTimeMillis() < burnEndTime;
    }

    public EnemyLevel getEnemyLevel() {
        return enemyLevel;
    }
}
