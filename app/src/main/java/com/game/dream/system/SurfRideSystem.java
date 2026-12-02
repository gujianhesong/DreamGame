package com.game.dream.system;

import com.game.dream.GameEngine;
import com.game.dream.bean.RoleInfo;

/**
 * 东海湾海上冲浪小游戏：入场费 2000 银，局内拾取金币回合结算入账。
 */
public class SurfRideSystem {

    public static final int ENTRY_FEE = 2000;
    public static final int MAX_HEARTS = 5;
    public static final long MAX_ROUND_MS = 180_000L;

    private static SurfRideSystem instance = new SurfRideSystem();

    public static SurfRideSystem getInstance() {
        return instance;
    }

    private SurfRideSystem() {
    }

    public boolean canAffordEntry() {
        RoleInfo role = RoleSystem.getInstance().getRoleInfo();
        return role != null && role.getMoney() >= ENTRY_FEE;
    }

    public boolean payEntry() {
        RoleInfo role = RoleSystem.getInstance().getRoleInfo();
        if (role == null || role.getMoney() < ENTRY_FEE) {
            return false;
        }
        role.setMoney(role.getMoney() - ENTRY_FEE);
        return true;
    }

    public void awardSessionSilver(int amount) {
        if (amount <= 0) {
            return;
        }
        RoleInfo role = RoleSystem.getInstance().getRoleInfo();
        if (role != null) {
            role.setMoney(role.getMoney() + amount);
        }
    }

    public void onRoundFinished(int distanceM, int silverPicked, boolean timeout, int heartsLeft) {
        awardSessionSilver(silverPicked);
        String reason = timeout ? "时间到" : (heartsLeft <= 0 ? "落水" : "收队");
        GameEngine.getInstance().showCenterToast(
                reason + " · 冲程 " + distanceM + " m · 捞起 " + silverPicked + " 银", 2600);
    }
}