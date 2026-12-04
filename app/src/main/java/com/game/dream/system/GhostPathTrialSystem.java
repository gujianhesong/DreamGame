package com.game.dream.system;

import com.game.dream.title.TitleProgressInfo;
import com.game.dream.title.TitleStats;

/**
 * 幽魂道试炼（地狱鬼差入口）：横版卷轴跳跃，通关次数越高卷轴越快。
 */
public class GhostPathTrialSystem {

    public static final int MAX_HEARTS = 3;
    /** 通关所需卷轴行进距离（像素） */
    public static final float CLEAR_SCROLL_DISTANCE = 7500f;
    public static final float BASE_SCROLL_SPEED = 195f;
    public static final float SCROLL_SPEED_PER_CLEAR = 28f;
    public static final float MAX_SCROLL_SPEED = 480f;

    private static final GhostPathTrialSystem INSTANCE = new GhostPathTrialSystem();

    public static GhostPathTrialSystem getInstance() {
        return INSTANCE;
    }

    private GhostPathTrialSystem() {
    }

    public long getClearCount() {
        TitleProgressInfo p = TitleSystem.getInstance().getProgress();
        if (p == null) {
            return 0;
        }
        return p.getCounter(TitleStats.GHOST_PATH_CLEAR);
    }

    /** 本局卷轴基础速度（已通关次数越多越快） */
    public float getSessionScrollSpeed() {
        float speed = BASE_SCROLL_SPEED + getClearCount() * SCROLL_SPEED_PER_CLEAR;
        return Math.min(MAX_SCROLL_SPEED, speed);
    }

    public int getSpeedTierForDisplay() {
        return (int) getClearCount() + 1;
    }

    public void onCleared() {
        TitleSystem.getInstance().onGhostPathClear();
    }
}