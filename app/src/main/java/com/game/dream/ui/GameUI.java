package com.game.dream.ui;

import static com.game.dream.common.Constants.TILE_SIZE;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;

import com.game.dream.GameEngine;
import com.game.dream.utils.LogUtil;
import com.game.dream.map.Minimap;
import com.game.dream.figure.Player;
import com.game.dream.bean.SkillInfo;
import com.game.dream.panel.BuildEquipPanel;
import com.game.dream.panel.CraftingPanel;
import com.game.dream.panel.IllusionRealmPanel;
import com.game.dream.system.IllusionRealmSystem;
import com.game.dream.system.MapSystem;
import com.game.dream.panel.ItemsPanel;
import com.game.dream.panel.PetPanel;
import com.game.dream.panel.QuestPanel;
import com.game.dream.panel.RoleInfoPanel;
import com.game.dream.panel.AssistPanel;
import com.game.dream.panel.PracticePanel;
import com.game.dream.panel.ShopPanel;
import com.game.dream.panel.SkillsPanel;
import com.game.dream.panel.WorldMapPanel;
import com.game.dream.system.ItemSystem;
import com.game.dream.system.MapSystem;
import com.game.dream.system.RoleSystem;
import com.game.dream.system.SkillSystem;
import com.game.dream.utils.TouchUtil;

import java.util.ArrayList;
import java.util.List;

import com.game.dream.panel.MessagePanel;

public class GameUI {
    private int screenWidth;
    private int screenHeight;

    // Control buttons
    private Rect dpadBounds;

    // Minimap
    private Minimap minimap;

    private CenterNotification currentNotification;
    private CenterToast centerToast;

    private RoleInfoPanel roleInfoPanel;

    private ItemsPanel itemsPanel;

    private SkillsPanel skillsPanel;

    private BuildEquipPanel buildEquipPanel;

    private CraftingPanel craftingPanel;

    private QuestPanel questPanel;

    private PetPanel petPanel;

    private ShopPanel shopPanel;
    private PracticePanel practicePanel;
    private AssistPanel assistPanel;

    private DialogBox currentDialog;

    // Equipment sell dialog
    private EquipSellDialog equipSellDialog;
    private com.game.dream.ui.StockBookDialog stockBookDialog;
    private GamblingDiceOverlay gamblingDiceOverlay;
    private GuzhengOverlay guzhengOverlay;
    private KeyboardOverlay keyboardOverlay;
    private RingTossOverlay ringTossOverlay;
    private SurfRideOverlay surfRideOverlay;
    private GhostPathTrialOverlay ghostPathTrialOverlay;
    private com.game.dream.panel.TitlePanel titlePanel;
    private float lastTitlePanelTouchY = 0;

    // Message panel
    private MessagePanel messagePanel;

    // Attack buttons
    private Rect meleeAttackButton;

    // HP/MP quick-use buttons
    private Rect hpQuickButton;
    private Rect mpQuickButton;

    // Skill buttons (Dynamic based on loadout)
    private List<Rect> skillButtons = new ArrayList<>();
    private Rect switchPageButton;
    private static final int MAX_SKILL_SLOTS = 5;
    /** 冲浪剑气钮相对普通技能键的放大倍数 */
    private static final float SURF_SWORD_QI_SCALE = 1.55f;
    /** 冲浪时左右转向圆盘相对 D-pad 的下移像素 */
    private static final float SURF_STEER_OFFSET_Y = 58f;

    private Rect roleInfoButton;
    private Rect equipmentButton;
    private Rect skillsButton;
    private Rect buildEquipButton;
    private Rect craftButton;
    private Rect questButton;
    private Rect petButton;

    // 捕捉按钮(战斗 HUD, 靠近普攻按钮)
    private Rect captureButton;

    private IllusionRealmPanel illusionRealmPanel;

    private WorldMapPanel worldMapPanel;

    // For tracking scroll gestures
    private float lastSkillsPanelTouchY = 0;
    private float lastItemsPanelTouchY = 0; // Add this line
    private float lastQuestPanelTouchY = 0;
    private float lastStockBookTouchY = 0;
    private float lastPetPanelTouchY = 0;
    /** 物品信息框盖住底栏时，这一轮按下/抬起都不要交给菜单 */
    private boolean blockMenuUntilTouchUp;

    private boolean meleeAttackPressed;
    private boolean magicAttackPressed;
    private boolean capturePressed;
    private boolean hpButtonPressed;
    private boolean mpButtonPressed;

    // Cooldown for HP/MP quick-use buttons (2 seconds)
    private static final long POTION_COOLDOWN_MS = 2000;
    private long hpPotionCooldownEnd = 0;
    private long mpPotionCooldownEnd = 0;

    // Track which pointer IDs are controlling the D-pad
    private Integer dpadPointerId = null;

    // Dash double-tap detection
    private int lastDpadTapDirection = -1;
    private long lastDpadTapTime = 0;
    private static final long DOUBLE_TAP_WINDOW = 300; // 300ms window for double-tap

    // FPS tracking
    private long lastFrameTime;
    private int frameCount;
    private float currentFPS;
    private long fpsUpdateTime;

    // Memory tracking (updated every 3 seconds)
    private float cachedMemoryMB = 0;
    private long lastMemoryUpdateTime = 0;
    private static final long MEMORY_UPDATE_INTERVAL = 3000; // 3 seconds

    public void initUI() {
        this.lastFrameTime = System.currentTimeMillis();
        this.frameCount = 0;
        this.currentFPS = 0;
        this.fpsUpdateTime = System.currentTimeMillis();

        // Initialize minimap (使用当前地图实际尺寸)
        int curMapW = MapSystem.getInstance().getCurMapInfo().getMapWidth();
        int curMapH = MapSystem.getInstance().getCurMapInfo().getMapHeight();
        minimap = new Minimap(GameEngine.getInstance().getMap(), curMapW,
                curMapH, TILE_SIZE);
        minimap.initialize();

        // Initialize notification
        currentNotification = null;
        centerToast = null;

        // Initialize role info panel
        roleInfoPanel = new RoleInfoPanel(GameEngine.getInstance().getPlayer());

        // Initialize equipment panel
        itemsPanel = new ItemsPanel();

        // Initialize skills panel
        skillsPanel = new SkillsPanel();

        // Initialize Build Equip panel
        buildEquipPanel = new BuildEquipPanel();

        // Initialize Crafting panel
        craftingPanel = new CraftingPanel();

        // Initialize Quest panel
        questPanel = new QuestPanel();

        // Initialize Pet panel
        petPanel = new PetPanel();

        illusionRealmPanel = new IllusionRealmPanel();

        worldMapPanel = new WorldMapPanel();

        // Initialize Shop panel
        shopPanel = new ShopPanel();
        practicePanel = new PracticePanel();
        assistPanel = new AssistPanel();

        // Initialize DialogBox
        currentDialog = new DialogBox();

        // Initialize EquipSellDialog
        equipSellDialog = new EquipSellDialog();
        stockBookDialog = new com.game.dream.ui.StockBookDialog();
        gamblingDiceOverlay = new GamblingDiceOverlay();
        guzhengOverlay = new GuzhengOverlay();
        keyboardOverlay = new KeyboardOverlay();
        ringTossOverlay = new RingTossOverlay();
        surfRideOverlay = new SurfRideOverlay();
        ghostPathTrialOverlay = new GhostPathTrialOverlay();
        titlePanel = new com.game.dream.panel.TitlePanel();

        // Initialize message panel
        messagePanel = new MessagePanel();

        // 重建面板后立即初始化所有 bounds（避免异步加载后面板 Rect 为 null）
        if (screenWidth > 0 && screenHeight > 0) {
            setScreenSize(screenWidth, screenHeight);
        }
    }

    /**
     * 仅刷新小地图（传送地图后调用，无需重建所有面板）
     */
    public void refreshMinimap() {
        if (minimap != null) {
            minimap.cleanup();
        }
        int curMapW = MapSystem.getInstance().getCurMapInfo().getMapWidth();
        int curMapH = MapSystem.getInstance().getCurMapInfo().getMapHeight();
        minimap = new Minimap(GameEngine.getInstance().getMap(), curMapW,
                curMapH, TILE_SIZE);
        minimap.initialize();
        if (worldMapPanel != null) {
            worldMapPanel.invalidateMap();
        }
    }

    public void cleanup() {
        // Clean up minimap
        if (minimap != null) {
            minimap.cleanup();
        }
        if (worldMapPanel != null) {
            worldMapPanel.cleanup();
        }
    }

    public void update() {
        updateFPS();

        // Update center notification
        if (currentNotification != null) {
            currentNotification.update();
            if (currentNotification.isExpired()) {
                currentNotification = null;
            }
        }

        // Update center toast
        if (centerToast != null) {
            centerToast.update();
            if (centerToast.isExpired()) {
                centerToast = null;
            }
        }

        // Update message panel
        if (messagePanel != null) {
            messagePanel.update();
        }

        if (gamblingDiceOverlay != null) {
            gamblingDiceOverlay.update();
        }
        if (ringTossOverlay != null) {
            ringTossOverlay.update();
        }
        if (surfRideOverlay != null) {
            surfRideOverlay.update();
        }
        if (ghostPathTrialOverlay != null) {
            ghostPathTrialOverlay.update();
        }
    }

    public void setScreenSize(int width, int height) {
        screenWidth = width;
        screenHeight = height;

        if (surfRideOverlay != null) {
            surfRideOverlay.setScreenSize(width, height);
        }
        if (ghostPathTrialOverlay != null) {
            ghostPathTrialOverlay.setScreenSize(width, height);
        }

        // Initialize control buttons
        initControlButtons();

        // Initialize role info panel (center of screen)
        if (roleInfoPanel != null) {
            int panelWidth = Math.min(600, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            roleInfoPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }
        if (titlePanel != null) {
            int panelWidth = Math.min(720, width - 24);
            int panelHeight = Math.min(860, height - 48);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            titlePanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize equipment panel (center of screen)
        if (itemsPanel != null) {
            int panelWidth = Math.min(1320, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            itemsPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize skills panel (center of screen)
        if (skillsPanel != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            skillsPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize Build Equip panel (center of screen)
        if (buildEquipPanel != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            buildEquipPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize crafting panel (center of screen)
        if (craftingPanel != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            craftingPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize quest panel (center of screen)
        if (questPanel != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            questPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize pet panel (center of screen)
        if (petPanel != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            petPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        if (illusionRealmPanel != null) {
            int panelWidth = Math.min(900, width - 40);
            int panelHeight = Math.min(780, height - 80);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            illusionRealmPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        if (worldMapPanel != null) {
            int panelWidth = Math.min(1420, width - 8);
            int panelHeight = Math.min(860, height - 24);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            worldMapPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        // Initialize shop panel (center of screen)
        if (shopPanel != null) {
            int panelWidth = Math.min(1000, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            shopPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        if (practicePanel != null) {
            int panelWidth = Math.min(1000, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            practicePanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        if (assistPanel != null) {
            int panelWidth = Math.min(1000, width - 40);
            int panelHeight = Math.min(900, height - 100);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            assistPanel.setBounds(panelX, panelY, panelWidth, panelHeight);
        }

        if (currentDialog != null) {
            int panelWidth = Math.min(1200, width - 40);
            int panelHeight = Math.min(850, height - 80);
            int panelX = (width - panelWidth) / 2;
            int panelY = (height - panelHeight) / 2;
            currentDialog.setBounds(panelX, panelY, panelWidth, panelHeight);
            equipSellDialog.setBounds(panelX, panelY, panelWidth, panelHeight);
            if (stockBookDialog != null) {
                stockBookDialog.setBounds(panelX, panelY, panelWidth, panelHeight);
            }
        }

        // Initialize message panel bounds
        if (messagePanel != null) {
            messagePanel.setBounds(width, height);
        }

    }

    private void initControlButtons() {
        // D-pad buttons (bottom-left) - Smaller size
        int buttonSize = screenHeight / 5;
        int padding = 20;

        // Calculate the center of the D-pad cross
        int dpadCenterX = (int) (padding + buttonSize * 1.5);
        int dpadCenterY = (int) (screenHeight - padding - buttonSize * 1.5);

        // D-pad bounds (entire control area)
        dpadBounds = new Rect(
                dpadCenterX - buttonSize,
                dpadCenterY - buttonSize,
                dpadCenterX + buttonSize,
                dpadCenterY + buttonSize
        );

        // Attack buttons cluster (bottom-right)
        int magicButtonSize = (int) (buttonSize * 0.8);
        int physicalButtonSize = (int) (buttonSize * 1.0);
        int attackPaddingX = 30;
        int attackPaddingY = screenHeight / 6;

        // Physical attack button center (bottom-right position)
        int physicalCenterX = screenWidth - attackPaddingX - physicalButtonSize;
        int physicalCenterY = screenHeight - attackPaddingY - physicalButtonSize;

        // Physical attack button (melee) - circular, larger
        meleeAttackButton = new Rect(
                physicalCenterX - physicalButtonSize / 2,
                physicalCenterY - physicalButtonSize / 2,
                physicalCenterX + physicalButtonSize / 2,
                physicalCenterY + physicalButtonSize / 2
        );

        {
            // Initialize 5 skill slots in an arc around the top-left of the attack button
            int attackBtnSize = meleeAttackButton.width(); // Assuming attack button size
            int skillBtnSize = (int) (buttonSize * 0.6);  // Slightly smaller than attack button
            padding = 20;

            // Attack button center position
            float attackCenterX = meleeAttackButton.centerX();
            float attackCenterY = meleeAttackButton.centerY();

            // Radius of the arc (distance from attack center to skill centers)
            float radius = attackBtnSize / 2 + skillBtnSize / 2 + 80;

            List<Rect> nextSkillButtons = new ArrayList<>(MAX_SKILL_SLOTS);
            for (int i = 0; i < MAX_SKILL_SLOTS; i++) {
                // Calculate angle: Distribute 5 buttons between 135 degrees (bottom-left) and 225 degrees (top-left)
                // Or simply from 180 (left) to 270 (top). Let's do 160 to 260 degrees for a nice left-side arc.
                // Angle in radians: startAngle + (step * i)
                double startAngleDeg = 140;
                double endAngleDeg = 280;
                double step = (endAngleDeg - startAngleDeg) / (MAX_SKILL_SLOTS - 1);
                double angleDeg = startAngleDeg + step * i;

                // Convert to radians and adjust for Android coordinate system (0 is right, 90 is down)
                // We want counter-clockwise from left-up.
                // Let's use standard math: x = cx + r * cos(a), y = cy + r * sin(a)
                double angleRad = Math.toRadians(angleDeg);

                int centerX = (int) (attackCenterX + radius * Math.cos(angleRad));
                int centerY = (int) (attackCenterY + radius * Math.sin(angleRad));

                Rect btn = new Rect(
                        centerX - skillBtnSize / 2,
                        centerY - skillBtnSize / 2,
                        centerX + skillBtnSize / 2,
                        centerY + skillBtnSize / 2
                );
                nextSkillButtons.add(btn);
            }
            skillButtons = nextSkillButtons;

            // Initialize Switch Page Button
            // Place it near the center of the attack button or slightly to the left
            int switchBtnSize = (int) (buttonSize * 0.5);

            // Position: To the left of the attack button, vertically centered with it
            int x = physicalCenterX - 80;
            int y = physicalCenterY + attackBtnSize / 2 + 30;

            switchPageButton = new Rect(x, y, x + switchBtnSize, y + switchBtnSize);
        }

        // HP/MP quick-use buttons (above the attack button)
        {
            int quickBtnSize = (int) (buttonSize * 0.5);
            int quickBtnGap = 15;
            int quickBtnRight = screenWidth - 20;
            int quickBtnLeft = quickBtnRight - quickBtnSize;

            // HP button: above the attack button
            int hpBtnBottom = meleeAttackButton.top - quickBtnGap;
            int hpBtnTop = hpBtnBottom - quickBtnSize;
            hpQuickButton = new Rect(quickBtnLeft, hpBtnTop, quickBtnRight, hpBtnBottom);

            // MP button: above the HP button
            int mpBtnBottom = hpBtnTop - quickBtnGap;
            int mpBtnTop = mpBtnBottom - quickBtnSize;
            mpQuickButton = new Rect(quickBtnLeft, mpBtnTop, quickBtnRight, mpBtnBottom);
        }

        // 捕捉按钮: 位于普攻按钮右侧, 与之垂直居中
        {
            int captureSize = (int) (buttonSize * 0.5);
            int captureCenterX = meleeAttackButton.right + captureSize / 2 + 12;
            int captureCenterY = meleeAttackButton.centerY();
            captureButton = new Rect(
                    captureCenterX - captureSize / 2,
                    captureCenterY - captureSize / 2,
                    captureCenterX + captureSize / 2,
                    captureCenterY + captureSize / 2
            );
        }

        // role info button (top-right corner)
        int infoButtonSize = screenHeight / 10;
        int infoPadding = 20;

        int startX = screenWidth / 2 + infoPadding;
        roleInfoButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Equipment button (next to role info button)
        startX += infoButtonSize + infoPadding;
        equipmentButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Skills button (next to equipment button)
        startX += infoButtonSize + infoPadding;
        skillsButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Build Equip button (next to Skills button)
        startX += infoButtonSize + infoPadding;
        buildEquipButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Crafting button (next to Build Equip button)
        startX += infoButtonSize + infoPadding;
        craftButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Quest button (next to Crafting button)
        startX += infoButtonSize + infoPadding;
        questButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

        // Pet button (next to Quest button) - 战宠花名册入口
        startX += infoButtonSize + infoPadding;
        petButton = new Rect(
                startX,
                screenHeight - infoPadding - infoButtonSize,
                startX + infoButtonSize,
                screenHeight - infoPadding
        );

    }

    public void draw(Canvas canvas) {
        drawSomeInfo(canvas);

        drawControls(canvas);

        if (minimap != null) {
            Player player = GameEngine.getInstance().getPlayer();
            minimap.draw(canvas, player.getX(), player.getY(), screenWidth, screenHeight);
            drawLocationBelowMinimap(canvas);
        }

        // Draw role info panel
        if (roleInfoPanel != null) {
            roleInfoPanel.draw(canvas);
        }

        // Draw equipment panel
        if (itemsPanel != null && itemsPanel.isVisible()) {
            itemsPanel.draw(canvas);
        }

        // Draw skills panel
        if (skillsPanel != null && skillsPanel.isVisible()) {
            skillsPanel.draw(canvas);
        }

        // Draw buildEquipPanel panel
        if (buildEquipPanel != null && buildEquipPanel.isVisible()) {
            buildEquipPanel.draw(canvas);
        }

        // Draw craftingPanel panel
        if (craftingPanel != null && craftingPanel.isVisible()) {
            craftingPanel.draw(canvas);
        }

        // Draw questPanel panel
        if (questPanel != null && questPanel.isVisible()) {
            questPanel.draw(canvas);
        }

        // Draw petPanel panel
        if (petPanel != null && petPanel.isVisible()) {
            petPanel.draw(canvas);
        }

        if (illusionRealmPanel != null && illusionRealmPanel.isVisible()) {
            illusionRealmPanel.draw(canvas);
        }

        // Draw ShopPanel
        if (shopPanel != null && shopPanel.isVisible()) {
            shopPanel.draw(canvas);
        }

        if (practicePanel != null && practicePanel.isVisible()) {
            practicePanel.draw(canvas);
        }

        if (assistPanel != null && assistPanel.isVisible()) {
            assistPanel.draw(canvas);
        }

        // Draw DialogBox
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.draw(canvas);
        }

        // Draw EquipSellDialog (on top of DialogBox)
        if (equipSellDialog != null && equipSellDialog.isVisible()) {
            equipSellDialog.draw(canvas);
        }
        if (stockBookDialog != null && stockBookDialog.isVisible()) {
            stockBookDialog.draw(canvas);
        }
        if (gamblingDiceOverlay != null && gamblingDiceOverlay.isVisible()) {
            gamblingDiceOverlay.draw(canvas);
        }
        if (guzhengOverlay != null && guzhengOverlay.isVisible()) {
            guzhengOverlay.draw(canvas);
        }
        if (keyboardOverlay != null && keyboardOverlay.isVisible()) {
            keyboardOverlay.draw(canvas);
        }
        if (ringTossOverlay != null && ringTossOverlay.isVisible()) {
            ringTossOverlay.draw(canvas);
        }
        if (surfRideOverlay != null && surfRideOverlay.isVisible()) {
            surfRideOverlay.draw(canvas);
            drawSurfRideControls(canvas);
        }
        if (ghostPathTrialOverlay != null && ghostPathTrialOverlay.isVisible()) {
            ghostPathTrialOverlay.draw(canvas);
        }
        if (titlePanel != null && titlePanel.isVisible()) {
            titlePanel.draw(canvas);
        }

        if (worldMapPanel != null && worldMapPanel.isVisible()) {
            worldMapPanel.draw(canvas);
        }

        if (MapSystem.getInstance().isIllusionRealmMap()
                && IllusionRealmSystem.getInstance().isActive()) {
            IllusionRealmSystem.getInstance().drawHud(canvas, screenWidth);
        }

        if (messagePanel != null) {
            messagePanel.draw(canvas);
        }

        // 居中消息提示置于 UI 最顶层（大地图、消息面板等之上）
        if (currentNotification != null) {
            currentNotification.draw(canvas, GameEngine.getScreenWidth(), GameEngine.getScreenHeight());
        }
        if (centerToast != null) {
            centerToast.draw(canvas, GameEngine.getScreenWidth(), GameEngine.getScreenHeight());
        }
    }

    public boolean handleTouch(MotionEvent event) {
        int action = event.getActionMasked();
        int pointerIndex = event.getActionIndex();
        int pointerId = event.getPointerId(pointerIndex);

        boolean handled = false;
        // Get the coordinates of the pointer that triggered this event
        float x = event.getX(pointerIndex);
        float y = event.getY(pointerIndex);

        // Handle message panel touch (check first, before other panels)
        if (messagePanel != null && messagePanel.handleTouch(action, x, y)) {
            return true;
        }

        if (MapSystem.getInstance().isIllusionRealmMap()
                && IllusionRealmSystem.getInstance().isActive()) {
            if (action == MotionEvent.ACTION_UP
                    && IllusionRealmSystem.getInstance().handleHudTouch(x, y)) {
                return true;
            }
        }

        // EquipSellDialog touch (highest priority for dialogs)
        if (equipSellDialog != null && equipSellDialog.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN && equipSellDialog.handleTouch(x, y)) {
                return true;
            }
        }
        if (stockBookDialog != null && stockBookDialog.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                lastStockBookTouchY = y;
                if (stockBookDialog.handleTouch(x, y)) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                float deltaY = y - lastStockBookTouchY;
                if (Math.abs(deltaY) > 5 && stockBookDialog.handleScroll(0, deltaY)) {
                    lastStockBookTouchY = y;
                    return true;
                }
            }
            return true;
        }
        if (gamblingDiceOverlay != null && gamblingDiceOverlay.isVisible()) {
            gamblingDiceOverlay.handleTouch(event);
            return true;
        }
        if (guzhengOverlay != null && guzhengOverlay.isVisible()) {
            guzhengOverlay.handleTouch(event);
            return true;
        }
        if (keyboardOverlay != null && keyboardOverlay.isVisible()) {
            keyboardOverlay.handleTouch(event);
            return true;
        }
        if (ringTossOverlay != null && ringTossOverlay.isVisible()) {
            ringTossOverlay.handleTouch(event);
            return true;
        }
        if (surfRideOverlay != null && surfRideOverlay.isVisible()) {
            if (surfRideOverlay.handleTouch(event)) {
                return true;
            }
        }
        if (ghostPathTrialOverlay != null && ghostPathTrialOverlay.isVisible()) {
            ghostPathTrialOverlay.handleTouch(event);
            return true;
        }
        if (titlePanel != null && titlePanel.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                lastTitlePanelTouchY = y;
                if (titlePanel.handleTouch(x, y)) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_UP) {
                titlePanel.handleTouch(x, y);
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float d = y - lastTitlePanelTouchY;
                if (Math.abs(d) > 6 && titlePanel.handleScroll(d)) {
                    lastTitlePanelTouchY = y;
                    return true;
                }
            }
            return true;
        }

        if (currentDialog != null && currentDialog.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                currentDialog.handleTouch(x, y);
            }
            return true;
        }

        if (worldMapPanel != null && worldMapPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    if (worldMapPanel.handleTouchDown(x, y)) {
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (worldMapPanel.handleTouchMove(x, y)) {
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (worldMapPanel.handleTouchUp(x, y)) {
                        return true;
                    }
                    break;
            }
        }

        // Handle Shop Panel
        if (shopPanel != null && shopPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return shopPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return shopPanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return shopPanel.handleTouchUp(x, y);
            }
            return true;
        }

        if (practicePanel != null && practicePanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return practicePanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return practicePanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return practicePanel.handleTouchUp(x, y);
            }
            return true;
        }

        if (assistPanel != null && assistPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return assistPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return assistPanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return assistPanel.handleTouchUp(x, y);
            }
            return true;
        }

        // 物品/装备信息框画在底栏之上时，点击必须先给信息框（否则穿戴等按钮会被菜单拦掉）
        if (itemsPanel != null && itemsPanel.isVisible()) {
            boolean hitInfoPopup = itemsPanel.hitInfoPopup(x, y);
            if (hitInfoPopup && (action == MotionEvent.ACTION_DOWN
                    || action == MotionEvent.ACTION_POINTER_DOWN)) {
                blockMenuUntilTouchUp = true;
            }
            if (hitInfoPopup || blockMenuUntilTouchUp) {
                boolean popupHandled;
                switch (action) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_POINTER_DOWN:
                        popupHandled = itemsPanel.handleTouchDown(x, y);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        popupHandled = itemsPanel.handleTouchMove(x, y);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_POINTER_UP:
                    case MotionEvent.ACTION_CANCEL:
                        popupHandled = itemsPanel.handleTouchUp(x, y);
                        blockMenuUntilTouchUp = false;
                        break;
                    default:
                        popupHandled = true;
                        break;
                }
                if (popupHandled || hitInfoPopup || action != MotionEvent.ACTION_MOVE) {
                    return true;
                }
            }
        }

        // Check menu button clicks BEFORE any panel consumes the event
        // This allows switching panels via bottom menu even when a panel is open
        if (handleMenuButtonTouch(action, x, y)) {
            return true;
        }

        // If role info panel is visible, check if touching it first
        if (roleInfoPanel != null && roleInfoPanel.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN && roleInfoPanel.handleTouch(x, y)) {
                return true; // Panel handled the touch (closed itself)
            }
        }
        // If equipment panel is visible, check if touching it first
        if (itemsPanel != null && itemsPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return itemsPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return itemsPanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return itemsPanel.handleTouchUp(x, y);
            }
            return true;
        }
        // If skills panel is visible, check if touching it first
        if (skillsPanel != null && skillsPanel.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                lastSkillsPanelTouchY = y;
                if (skillsPanel.handleTouch(x, y)) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                float deltaY = y - lastSkillsPanelTouchY;
                if (Math.abs(deltaY) > 5) { // Minimum drag distance
                    skillsPanel.handleScroll(0, deltaY);
                    lastSkillsPanelTouchY = y;
                    return true;
                }
            }
            return true; // Consume all events when skills panel is open
        }

        // Handle Crafting Panel (Priority if visible)
        if (buildEquipPanel != null && buildEquipPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return buildEquipPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return buildEquipPanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return buildEquipPanel.handleTouchUp(x, y);
            }
            return true;
        }

        // Handle Crafting Panel (Priority if visible)
        if (craftingPanel != null && craftingPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return craftingPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_MOVE:
                    return craftingPanel.handleTouchMove(x, y);
                case MotionEvent.ACTION_UP:
                    return craftingPanel.handleTouchUp(x, y);
            }
            return true;
        }

        if (illusionRealmPanel != null && illusionRealmPanel.isVisible()) {
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    return illusionRealmPanel.handleTouchDown(x, y);
                case MotionEvent.ACTION_UP:
                    return illusionRealmPanel.handleTouchUp(x, y);
            }
            return true;
        }

        // Handle Quest Panel (Priority if visible)
        if (questPanel != null && questPanel.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                lastQuestPanelTouchY = y;
                if (questPanel.handleTouch(x, y)) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                float deltaY = y - lastQuestPanelTouchY;
                if (Math.abs(deltaY) > 5) {
                    questPanel.handleScroll(0, deltaY);
                    lastQuestPanelTouchY = y;
                    return true;
                }
            }
            return true; // Consume all events when quest panel is open
        }

        // Handle Pet Panel (Priority if visible)
        if (petPanel != null && petPanel.isVisible()) {
            if (action == MotionEvent.ACTION_DOWN) {
                lastPetPanelTouchY = y;
                if (petPanel.handleTouch(x, y)) {
                    return true;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                float deltaY = y - lastPetPanelTouchY;
                if (Math.abs(deltaY) > 5) {
                    petPanel.handleScroll(0, deltaY);
                    lastPetPanelTouchY = y;
                    return true;
                }
            }
            return true; // Consume all events when pet panel is open
        }

        if (action == MotionEvent.ACTION_DOWN && minimap != null && worldMapPanel != null
                && minimap.hitTest(x, y, screenWidth, screenHeight)) {
            worldMapPanel.show();
            return true;
        }

        // Handle D-pad with pointer tracking
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                // Check if this pointer started on D-pad
                if (hitSteerPadAt(x, y)) {
                    dpadPointerId = pointerId; // Lock this pointer to D-pad
                    handled = true;

                    applyDpadDirection(x, y);
                    int direction = dpadDominantDirection(x, y);

                    // Check for double-tap dash trigger
                    long currentTime = System.currentTimeMillis();
                    if (surfRideOverlay == null || !surfRideOverlay.isPlaying()) {
                        if (direction == lastDpadTapDirection && (currentTime - lastDpadTapTime) < DOUBLE_TAP_WINDOW) {
                            GameEngine.getInstance().triggerPlayerDash(direction);
                            lastDpadTapDirection = -1;
                            lastDpadTapTime = 0;
                        } else {
                            lastDpadTapDirection = direction;
                            lastDpadTapTime = currentTime;
                        }
                    }
                }
                break;

            case MotionEvent.ACTION_MOVE:
                // 冲浪转向：手指按住后滑出圆盘仍跟手；以转向盘竖直中线分左右
                if (dpadPointerId != null) {
                    for (int i = 0; i < event.getPointerCount(); i++) {
                        if (event.getPointerId(i) == dpadPointerId) {
                            handled = true;
                            applyDpadDirection(event.getX(i), event.getY(i));
                            break;
                        }
                    }
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                // If this is the D-pad pointer, release it
                if (dpadPointerId != null && pointerId == dpadPointerId) {
                    dpadPointerId = null; // Release the lock
                    if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
                        surfRideOverlay.applyDpad(false, false);
                    } else {
                        GameEngine.getInstance().updatePlayerDirection(false, false, false, false);
                    }
                }
                break;

            case MotionEvent.ACTION_CANCEL:
                // Cancel all input
                dpadPointerId = null;
                if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
                    surfRideOverlay.applyDpad(false, false);
                } else {
                    GameEngine.getInstance().updatePlayerDirection(false, false, false, false);
                }
                break;
        }

        // Handle attack buttons based on event type
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                // Check HP/MP quick-use buttons first (smaller, higher priority)
                if (hpQuickButton != null &&
                        isPointInCircle(x, y, hpQuickButton.centerX(), hpQuickButton.centerY(), hpQuickButton.width() / 2)) {
                    handled = true;
                    long now = System.currentTimeMillis();
                    if (now < hpPotionCooldownEnd) {
                        // Still on cooldown
                    } else if (!ItemSystem.getInstance().useDefaultHpPotion()) {
                        GameEngine.getInstance().showCenterToast("未设置默认气血药或药品不足");
                    } else {
                        hpPotionCooldownEnd = now + POTION_COOLDOWN_MS;
                    }
                }
                if (mpQuickButton != null &&
                        isPointInCircle(x, y, mpQuickButton.centerX(), mpQuickButton.centerY(), mpQuickButton.width() / 2)) {
                    handled = true;
                    long now = System.currentTimeMillis();
                    if (now < mpPotionCooldownEnd) {
                        // Still on cooldown
                    } else if (!ItemSystem.getInstance().useDefaultMpPotion()) {
                        GameEngine.getInstance().showCenterToast("未设置默认魔法药或药品不足");
                    } else {
                        mpPotionCooldownEnd = now + POTION_COOLDOWN_MS;
                    }
                }

                // Check if this pointer is on any attack button
                if (!handled && meleeAttackButton != null &&
                        isPointInCircle(x, y, meleeAttackButton.centerX(), meleeAttackButton.centerY(), meleeAttackButton.width() / 2)) {
                    meleeAttackPressed = true;
                    handled = true;

                    //触发攻击
                    GameEngine.getInstance().doAttackAction();
                }

                // 捕捉按钮: 请求捕捉战宠(实际判定在更新线程)
                if (!handled && captureButton != null &&
                        isPointInCircle(x, y, captureButton.centerX(), captureButton.centerY(), captureButton.width() / 2)) {
                    capturePressed = true;
                    handled = true;
                    GameEngine.getInstance().requestCapture();
                }

                List<Rect> skillBtns = skillButtons;
                for (int index = 0; index < skillBtns.size(); index++) {
                    Rect skillBtn = skillBtns.get(index);
                    boolean onSkill;
                    if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
                        Rect swordOnly = findSurfSwordQiButtonRect();
                        if (swordOnly == null || skillBtn != swordOnly) {
                            continue;
                        }
                        onSkill = hitSurfSwordQiButton(x, y, swordOnly);
                    } else {
                        onSkill = isPointInCircle(x, y, skillBtn.centerX(), skillBtn.centerY(), skillBtn.width() / 2);
                    }
                    if (onSkill) {
                        magicAttackPressed = true;
                        handled = true;

                        if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
                            surfRideOverlay.trySwordQiFromSkillButton();
                        } else {
                            int finalIndex = SkillSystem.getInstance().getSkillIndex(index);
                            List<SkillInfo> equipped = SkillSystem.getInstance().getEquippedActiveSkills();
                            if (finalIndex < equipped.size()) {
                                //触发法术
                                GameEngine.getInstance().doCasterAction(equipped.get(finalIndex));
                            }
                        }
                    }
                }

                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                // Clear the state for the pointer that lifted
                // Check which button this pointer was on
                capturePressed = false; // 捕捉为点按动作, 抬手即复位
                if (meleeAttackButton != null &&
                        isPointInCircle(x, y, meleeAttackButton.centerX(), meleeAttackButton.centerY(), meleeAttackButton.width() / 2)) {
                    meleeAttackPressed = false;
                    handled = true;
                }
                if (hpQuickButton != null &&
                        isPointInCircle(x, y, hpQuickButton.centerX(), hpQuickButton.centerY(), hpQuickButton.width() / 2)) {
                    hpButtonPressed = false;
                    handled = true;
                }
                if (mpQuickButton != null &&
                        isPointInCircle(x, y, mpQuickButton.centerX(), mpQuickButton.centerY(), mpQuickButton.width() / 2)) {
                    mpButtonPressed = false;
                    handled = true;
                }

                List<Rect> skillBtnsUp = skillButtons;
                for (int index = 0; index < skillBtnsUp.size(); index++) {
                    Rect skillBtn = skillBtnsUp.get(index);
                    if (isPointInCircle(x, y, skillBtn.centerX(), skillBtn.centerY(), skillBtn.width() / 2)) {
                        magicAttackPressed = false;
                        handled = true;
                    }
                }

                break;

            case MotionEvent.ACTION_MOVE:
                // For MOVE events, we still need to track if pointers are on buttons
                // to maintain correct visual state when finger moves in/out of button area
                boolean anyOnButton = false;

                for (int i = 0; i < event.getPointerCount(); i++) {
                    float px = event.getX(i);
                    float py = event.getY(i);

                    if (meleeAttackButton != null &&
                            isPointInCircle(px, py, meleeAttackButton.centerX(), meleeAttackButton.centerY(), meleeAttackButton.width() / 2)) {
                        anyOnButton = true;
                        if (!meleeAttackPressed) {
                            meleeAttackPressed = true;
                            handled = true;
                        }
                    }

                    List<Rect> skillBtnsMove = skillButtons;
                    for (int index = 0; index < skillBtnsMove.size(); index++) {
                        Rect skillBtn = skillBtnsMove.get(index);
                        if (isPointInCircle(x, y, skillBtn.centerX(), skillBtn.centerY(), skillBtn.width() / 2)) {
                            anyOnButton = true;
                            if (!magicAttackPressed) {
                                magicAttackPressed = true;
                                handled = true;
                            }
                        }
                    }
                }

                // If no pointers are on any button, clear all states
                if (!anyOnButton) {
                    if (meleeAttackPressed || magicAttackPressed) {
                        meleeAttackPressed = false;
                        magicAttackPressed = false;
                        handled = true;
                    }
                }
                break;
        }

        if (surfRideOverlay != null && surfRideOverlay.isVisible()) {
            return true;
        }

        return handled;
    }

    private void drawSomeInfo(Canvas canvas) {
        Paint paint = new Paint();
        paint.setTextSize(30);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.LEFT);

        /*// Draw player health bar (top-left, below other info)
        float healthBarWidth = 200;
        float healthBarHeight = 20;
        float healthBarX = 10;
        float healthBarY = 110;

        // Background
        paint.setColor(Color.BLACK);
        canvas.drawRect(healthBarX - 2, healthBarY - 2,
                healthBarX + healthBarWidth + 2,
                healthBarY + healthBarHeight + 2, paint);

        // Health fill
        float healthPercent = player.getHealthPercent();
        int healthColor;
        if (healthPercent > 0.6f) {
            healthColor = Color.GREEN;
        } else if (healthPercent > 0.3f) {
            healthColor = Color.YELLOW;
        } else {
            healthColor = Color.RED;
        }

        paint.setColor(healthColor);
        canvas.drawRect(healthBarX, healthBarY,
                healthBarX + healthBarWidth * healthPercent,
                healthBarY + healthBarHeight, paint);

        // Health text
        paint.setColor(Color.WHITE);
        paint.setTextSize(18);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(player.getHealth() + " / " + player.getMaxHealth(),
                healthBarX + healthBarWidth / 2,
                healthBarY + 15, paint);

        // Invincibility indicator
        if (player.isCurrentlyInvincible()) {
            paint.setColor(Color.YELLOW);
            paint.setTextSize(16);
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("✨ INVINCIBLE", healthBarX, healthBarY + 40, paint);
        }*/

        // Draw player level and experience (top-left)
        int expBarWidth = 200;
        int expBarHeight = 20;
        int expBarX = 10;
        int expBarY = 35;

        // Level text
        paint.setColor(Color.rgb(255, 215, 0)); // Gold color
        paint.setTextSize(30);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Lv." + RoleSystem.getInstance().getRoleInfo().getLevel(), expBarX, expBarY + 7, paint);

        // Experience bar background
        paint.setColor(Color.BLACK);
        canvas.drawRect(expBarX + 70, expBarY - 12,
                expBarX + 70 + expBarWidth + 2,
                expBarY - 12 + expBarHeight + 2, paint);

        // Experience bar fill
        float expProgress = RoleSystem.getInstance().getRoleInfo().getExp() * 1f / RoleSystem.getInstance().getExpForNextLevel();
        expProgress = Math.max(0f, Math.min(1f, expProgress));
        paint.setColor(Color.rgb(100, 181, 246)); // Blue
        canvas.drawRect(expBarX + 70, expBarY - 12,
                expBarX + 70 + expBarWidth * expProgress,
                expBarY - 12 + expBarHeight, paint);

        // EXP text
        paint.setColor(Color.WHITE);
        paint.setTextSize(20);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(RoleSystem.getInstance().getRoleInfo().getExp() + "/" + RoleSystem.getInstance().getExpForNextLevel(),
                expBarX + 70 + expBarWidth / 2,
                expBarY + 5, paint);

        // 中毒 Debuff 剩余时间
        Player poisonPlayer = GameEngine.getInstance().getPlayer();
        if (poisonPlayer != null && poisonPlayer.isPoisoned()) {
            paint.setColor(Color.rgb(140, 230, 90));
            paint.setTextSize(22);
            paint.setTextAlign(Paint.Align.LEFT);
            long poisonSec = Math.max(1, (poisonPlayer.getPoisonRemainingMs() + 999) / 1000);
            canvas.drawText("中毒 " + poisonSec + "s", expBarX, expBarY + 32, paint);
        }

        paint.setTextSize(30);
        // Draw FPS (top-right corner)
        paint.setTextAlign(Paint.Align.LEFT);
        if (currentFPS >= 55) {
            paint.setColor(Color.GREEN);
        } else if (currentFPS >= 30) {
            paint.setColor(Color.YELLOW);
        } else {
            paint.setColor(Color.RED);
        }
        canvas.drawText("FPS: " + String.format("%.1f", currentFPS), 10, 80, paint);
        paint.setColor(Color.WHITE);
        //canvas.drawText("Memory: " + String.format("%.1f", getUsedMemoryMB()) + " MB", 10, 120, paint);

//        // Draw terrain info
//        int playerGridX = (int) (player.getX() / TILE_SIZE);
//        int playerGridY = (int) (player.getY() / TILE_SIZE);
//        String terrainName = MapGenerator.getTerrainName(map[playerGridY][playerGridX]);
//        canvas.drawText("Terrain: " + terrainName, 10, 160, paint);
//
//        // Draw chunk cache info (for debugging)
//        paint.setColor(Color.CYAN);
//        canvas.drawText("Chunks: " + mapRenderer.getCachedChunkCount(), 10, 200, paint);
//        canvas.drawText("Active: " + mapRenderer.getActiveChunkCount(), 10, 240, paint);

        // Draw time info (海底/海底迷宫/地府/幻境 无昼夜概念，不显示)
        int curMapId = MapSystem.getInstance().getCurrentMapId();
        boolean hasDayNight = curMapId != MapSystem.MAP_ID_DONGHAI_SEABED
                && !MapSystem.isUnderwaterMazeId(curMapId)
                && curMapId != MapSystem.MAP_ID_NETHERWORLD
                && curMapId != MapSystem.MAP_ID_ILLUSION_REALM;
        if (hasDayNight && GameEngine.getInstance().getDayNightCycle() != null) {
            paint.setTextSize(24);
            paint.setColor(Color.rgb(255, 252, 220));
            canvas.drawText(GameEngine.getInstance().getDayNightCycle().getTimePhaseForDisplay(), 10, 108, paint);
            paint.setTextSize(30);
        }

        // Draw weather info (海底/海底迷宫/地府 不显示天气)
        boolean hasWeather = curMapId != MapSystem.MAP_ID_DONGHAI_SEABED
                && !MapSystem.isUnderwaterMazeId(curMapId)
                && curMapId != MapSystem.MAP_ID_NETHERWORLD;
        if (hasWeather && GameEngine.getInstance().getWeatherSystem() != null) {
            paint.setColor(Color.rgb(200, 220, 255)); // Light blue
            canvas.drawText("Weather: " + GameEngine.getInstance().getWeatherSystem().getWeatherDescription(), 10, 140, paint);
        }
    }

    private void drawLocationBelowMinimap(Canvas canvas) {
        if (minimap == null) {
            return;
        }
        Player player = GameEngine.getInstance().getPlayer();
        if (player == null) {
            return;
        }
        float cx = minimap.getCenterX(screenWidth);
        float topY = minimap.getFrameBottom() + 8;
        String mapName = MapSystem.getInstance().getCurMapInfo().getMapName();
        String coords = "(" + (int) player.getX() + ", " + (int) player.getY() + ")";

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setStyle(Paint.Style.FILL);
        paint.setShadowLayer(3f, 0f, 1f, Color.argb(180, 0, 0, 0));
        paint.setColor(Color.rgb(255, 248, 220));
        paint.setTextSize(24);
        canvas.drawText(mapName != null ? mapName : "", cx, topY + 18, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(21);
        canvas.drawText(coords, cx, topY + 44, paint);
        paint.clearShadowLayer();
    }

    /** 冲浪期间：一大圆左右两半转向 + 剑气键。 */
    private void drawSurfRideControls(Canvas canvas) {
        if (dpadBounds == null || surfRideOverlay == null) {
            return;
        }
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        float cx = surfSteerCenterX();
        float cy = surfSteerCenterY();
        float padR = surfSteerRadius();

        boolean pressL = surfRideOverlay.isMoveLeft();
        boolean pressR = surfRideOverlay.isMoveRight();

        RectF oval = new RectF(cx - padR, cy - padR, cx + padR, cy + padR);
        Path leftHalf = new Path();
        leftHalf.moveTo(cx, cy);
        leftHalf.arcTo(oval, 90f, 180f);
        leftHalf.close();
        Path rightHalf = new Path();
        rightHalf.moveTo(cx, cy);
        rightHalf.arcTo(oval, 270f, 180f);
        rightHalf.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(pressL ? Color.argb(210, 55, 130, 210) : Color.argb(150, 35, 80, 150));
        canvas.drawPath(leftHalf, paint);
        paint.setColor(pressR ? Color.argb(210, 55, 130, 210) : Color.argb(150, 35, 80, 150));
        canvas.drawPath(rightHalf, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, padR, paint);
        canvas.drawLine(cx, cy - padR, cx, cy + padR, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(padR * 0.42f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.WHITE);
        canvas.drawText("◀", cx - padR * 0.42f, cy + padR * 0.14f, paint);
        canvas.drawText("▶", cx + padR * 0.42f, cy + padR * 0.14f, paint);

        Rect swordBtn = findSurfSwordQiButtonRect();
        Rect swordVis = surfSwordQiVisualRect(swordBtn);
        if (swordVis != null) {
            float rcx = swordVis.centerX();
            float rcy = swordVis.centerY();
            float rr = swordVis.width() / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(88, 90, 170, 70));
            canvas.drawCircle(rcx, rcy, rr, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(Color.argb(130, 255, 255, 255));
            canvas.drawCircle(rcx, rcy, rr, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(Math.max(28f, rr * 0.42f));
            paint.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawText("剑气", rcx, rcy + rr * 0.12f, paint);
            Player pl = GameEngine.getInstance().getPlayer();
            if (pl != null) {
                float cd = pl.getMagicCooldownProgress(com.game.dream.enums.SkillType.MAIN_SwordQi);
                if (cd < 1f) {
                    drawCircularCooldown(canvas, swordVis, cd);
                }
            }
        }
    }

    private Rect surfSwordQiVisualRect(Rect base) {
        if (base == null) {
            return null;
        }
        int cx = base.centerX();
        int cy = base.centerY();
        int r = Math.round(base.width() / 2f * SURF_SWORD_QI_SCALE);
        return new Rect(cx - r, cy - r, cx + r, cy + r);
    }

    private boolean hitSurfSwordQiButton(float x, float y, Rect base) {
        Rect vis = surfSwordQiVisualRect(base);
        if (vis == null) {
            return false;
        }
        return isPointInCircle(x, y, vis.centerX(), vis.centerY(), vis.width() / 2f);
    }

    /** 在当前技能页中查找剑气按钮区域；若未装备则放在第一个法术键位。 */
    private Rect findSurfSwordQiButtonRect() {
        List<SkillInfo> page = SkillSystem.getInstance().getCurrentPageSkills();
        List<Rect> buttons = skillButtons;
        if (buttons == null || buttons.isEmpty()) {
            return null;
        }
        for (int i = 0; i < Math.min(MAX_SKILL_SLOTS, buttons.size()); i++) {
            if (i < page.size() && page.get(i).getSkillType() == com.game.dream.enums.SkillType.MAIN_SwordQi) {
                return buttons.get(i);
            }
        }
        for (int i = 0; i < Math.min(MAX_SKILL_SLOTS, buttons.size()); i++) {
            if (i < page.size() && page.get(i).getLevel() > 0) {
                return buttons.get(i);
            }
        }
        return buttons.get(0);
    }

    private void drawControls(Canvas canvas) {
        if (dpadBounds == null) return; // 控制按钮未初始化
        if (surfRideOverlay != null && surfRideOverlay.isVisible()) {
            return;
        }

        Paint paint = new Paint();
        paint.setAntiAlias(true);

        // Draw D-pad background
        paint.setColor(Color.argb(100, 0, 0, 0));
        canvas.drawCircle(dpadBounds.centerX(), dpadBounds.centerY(), dpadBounds.width() / 2, paint);

        // Draw D-pad buttons
        paint.setColor(Color.WHITE);
        paint.setTextSize(50);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("▲", dpadBounds.centerX(), dpadBounds.centerY() - dpadBounds.height() / 4 + 15, paint);
        canvas.drawText("▼", dpadBounds.centerX(), dpadBounds.centerY() + dpadBounds.height() / 4 + 15, paint);
        canvas.drawText("◀", dpadBounds.centerX() - dpadBounds.width() / 4, dpadBounds.centerY() + 15, paint);
        canvas.drawText("▶", dpadBounds.centerX() + dpadBounds.width() / 4, dpadBounds.centerY() + 15, paint);

        // Draw dash cooldown indicator (top-left of D-pad)
        drawDashCooldownIndicator(canvas, paint);

        // Draw attack buttons cluster
        if (meleeAttackButton != null) {
            // Draw connection lines from magic buttons to physical button
            paint.setColor(Color.argb(60, 255, 255, 255));
            paint.setStrokeWidth(2);
            paint.setStyle(Paint.Style.STROKE);

            // Draw physical attack button (circular, larger and more prominent)
            drawCircularPhysicalAttackButton(canvas, meleeAttackButton, meleeAttackPressed);
        }

        // Draw capture button (捕捉战宠)
        if (captureButton != null) {
            drawCaptureButton(canvas, captureButton, capturePressed);
        }

        // Draw HP/MP quick-use buttons
        drawQuickPotionButton(canvas, hpQuickButton, hpButtonPressed, true);
        drawQuickPotionButton(canvas, mpQuickButton, mpButtonPressed, false);

        List<SkillInfo> equipped = SkillSystem.getInstance().getCurrentPageSkills();
        paint.setAntiAlias(true);
        paint.setTextAlign(Paint.Align.CENTER);

        List<Rect> buttons = skillButtons;
        int slotCount = Math.min(MAX_SKILL_SLOTS, buttons.size());
        for (int i = 0; i < slotCount; i++) {
            Rect btn = buttons.get(i);
            boolean hasSkill = i < equipped.size();

            // Button Background
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(hasSkill ? Color.argb(100, 200, 200, 50) : Color.argb(10, 200, 200, 50));
            canvas.drawCircle(btn.centerX(), btn.centerY(), btn.width() / 2, paint);

            // Border
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(btn.centerX(), btn.centerY(), btn.width() / 2, paint);

            // Skill Name or Empty Slot Label
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(22);
            paint.setColor(Color.WHITE);
            if (hasSkill) {
                SkillInfo skillInfo = equipped.get(i);
                String name = skillInfo.getName();
                if (name.length() > 4) name = name.substring(0, 4) + "..";
                canvas.drawText(name, btn.centerX(), btn.centerY() + 10, paint);

                // Draw cooldown overlay
                float cooldownProgress = GameEngine.getInstance().getPlayer().getMagicCooldownProgress(skillInfo.getSkillType());
                if (cooldownProgress < 1.0f) {
                    drawCircularCooldown(canvas, btn, cooldownProgress);
                }
            } else {
                canvas.drawText("空", btn.centerX(), btn.centerY() + 10, paint);
            }
        }

        // Draw Switch Page Button
        boolean hasMorePages = SkillSystem.getInstance().getCurrentPageSkills().size() > 0 &&
                (SkillSystem.getInstance().getCurrentPageIndex() + 1) * 5 < SkillSystem.getInstance().getEquippedActiveSkills().size();

        paint.setColor(Color.argb(100, 255, 140, 0)); // Orange
        canvas.drawCircle(switchPageButton.centerX(), switchPageButton.centerY(), switchPageButton.width() / 2, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(switchPageButton.centerX(), switchPageButton.centerY(), switchPageButton.width() / 2 - 1, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(30);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.WHITE);
        // Show arrow or page number
        canvas.drawText("⇄", switchPageButton.centerX(), switchPageButton.centerY() + 8, paint);

        // Draw role info button
        if (roleInfoButton != null) {
            drawMenuButton("👤", canvas, roleInfoButton, roleInfoPanel.isVisible());
        }

        // Draw equipment button
        if (equipmentButton != null) {
            drawMenuButton("📦", canvas, equipmentButton, itemsPanel != null && itemsPanel.isVisible());
        }

        // Draw skills button
        if (skillsButton != null) {
            drawMenuButton("⭐", canvas, skillsButton, skillsPanel != null && skillsPanel.isVisible());
        }

        // Draw build equip button
        if (buildEquipButton != null) {
            drawMenuButton("🔨", canvas, buildEquipButton, buildEquipPanel != null && buildEquipPanel.isVisible());
        }

        // Draw craft button
        if (craftButton != null) {
            drawMenuButton("🔥", canvas, craftButton, craftingPanel != null && craftingPanel.isVisible());
        }

        // Draw quest button
        if (questButton != null) {
            drawMenuButton("📜", canvas, questButton, questPanel != null && questPanel.isVisible());
        }

        // Draw pet button
        if (petButton != null) {
            drawMenuButton("🐾", canvas, petButton, petPanel != null && petPanel.isVisible());
        }

    }

    /**
     * Draw circular physical attack button (larger and more prominent)
     */
    private void drawCircularPhysicalAttackButton(Canvas canvas, Rect button, boolean pressed) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        float centerX = button.centerX();
        float centerY = button.centerY();
        float radius = button.width() / 2;

        // Button background (circular, red gradient effect)
        if (pressed) {
            paint.setColor(Color.argb(120, 255, 80, 80));
        } else {
            paint.setColor(Color.argb(80, 220, 60, 60));
        }
        canvas.drawCircle(centerX, centerY, radius, paint);

        // Outer glow effect
        paint.setColor(Color.argb(80, 255, 100, 100));
        canvas.drawCircle(centerX, centerY, radius + 5, paint);

        // Border (circular, thicker)
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(centerX, centerY, radius, paint);

        // Inner circle for depth
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(50, 255, 255, 255));
        canvas.drawCircle(centerX, centerY, radius * 0.7f, paint);

        // Label (larger icon)
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(50);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        float textY = centerY + 17;
        canvas.drawText("⚔️", centerX, textY, paint);

        // Draw cooldown overlay
        float cooldownProgress = GameEngine.getInstance().getPlayer().getAttackCooldownProgress();
        if (cooldownProgress < 1.0f) {
            drawCircularCooldown(canvas, button, cooldownProgress);
        }
    }

    /**
     * Draw HP/MP quick-use potion button
     */
    private void drawQuickPotionButton(Canvas canvas, Rect button, boolean pressed, boolean isHp) {
        if (button == null) return;
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        float centerX = button.centerX();
        float centerY = button.centerY();
        float radius = button.width() / 2;

        long now = System.currentTimeMillis();
        long cooldownEnd = isHp ? hpPotionCooldownEnd : mpPotionCooldownEnd;
        boolean onCooldown = now < cooldownEnd;
        float cooldownProgress = onCooldown ? 1f - (cooldownEnd - now) / (float) POTION_COOLDOWN_MS : 0f;

        boolean hasPotion = isHp ? ItemSystem.getInstance().hasDefaultHpPotion()
                : ItemSystem.getInstance().hasDefaultMpPotion();

        // Button background
        if (pressed) {
            paint.setColor(isHp ? Color.argb(220, 255, 80, 80) : Color.argb(220, 80, 80, 255));
        } else if (hasPotion) {
            paint.setColor(isHp ? Color.argb(180, 220, 60, 60) : Color.argb(180, 60, 60, 220));
        } else {
            paint.setColor(Color.argb(60, 120, 120, 120)); // Dim when no potion set
        }
        canvas.drawCircle(centerX, centerY, radius, paint);

        // Outer glow when has potion
        if (hasPotion) {
            paint.setColor(isHp ? Color.argb(60, 255, 100, 100) : Color.argb(60, 100, 100, 255));
            canvas.drawCircle(centerX, centerY, radius + 3, paint);
        }

        // Border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(hasPotion ? Color.WHITE : Color.argb(80, 150, 150, 150));
        canvas.drawCircle(centerX, centerY, radius, paint);

        // Cooldown overlay (same as skill buttons)
        if (onCooldown) {
            drawCircularCooldown(canvas, button, cooldownProgress);
        }

        // Label
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(32);
        paint.setFakeBoldText(true);
        paint.setColor(hasPotion ? Color.WHITE : Color.argb(100, 200, 200, 200));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(isHp ? "血" : "蓝", centerX, centerY + 11, paint);
        paint.setFakeBoldText(false);
    }

    /**
     * Draw circular cooldown overlay
     */
    private void drawCircularCooldown(Canvas canvas, Rect button, float progress) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        float centerX = button.centerX();
        float centerY = button.centerY();
        float radius = button.width() / 2;

        // Dark overlay based on cooldown progress
        int alpha = (int) (180 * (1 - progress)); // More opaque when cooling down
        paint.setColor(Color.argb(alpha, 0, 0, 0));

        // Draw arc from top, clockwise
        RectF oval = new RectF(button.left, button.top, button.right, button.bottom);
        float sweepAngle = 360 * (1 - progress); // Remaining cooldown

        paint.setStyle(Paint.Style.FILL);
        canvas.drawArc(oval, -90, sweepAngle, true, paint);

        // Optional: Draw border for the cooldown arc
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(100, 255, 255, 255));
        canvas.drawArc(oval, -90, sweepAngle, false, paint);
    }

    /**
     * Draw dash charge indicator at top-left of D-pad
     */
    private void drawDashCooldownIndicator(Canvas canvas, Paint paint) {
        Player player = GameEngine.getInstance().getPlayer();
        if (player == null || !player.hasChongCiSkill()) return;

        float charge = player.getDashCharge();
        float maxCharge = player.getDashChargeMax();
        float cost = player.getDashChargeCost();
        float chargeRatio = charge / maxCharge;
        boolean canDash = charge >= cost;

        // Position: top-left of D-pad
        float dpadRadius = dpadBounds.width() / 2f;
        float indicatorRadius = dpadRadius * 0.2f;
        float indicatorCX = dpadBounds.centerX() - dpadRadius * 1.15f;
        float indicatorCY = dpadBounds.centerY() - dpadRadius * 0.65f;

        // Background circle (dark)
        paint.setAntiAlias(true);
        paint.setColor(Color.argb(100, 0, 0, 0));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(indicatorCX, indicatorCY, indicatorRadius, paint);

        // Charge arc (fills clockwise from top based on charge ratio)
        float sweepAngle = 360 * chargeRatio;
        RectF oval = new RectF(
                indicatorCX - indicatorRadius,
                indicatorCY - indicatorRadius,
                indicatorCX + indicatorRadius,
                indicatorCY + indicatorRadius);

        // Color based on whether can dash
        int arcColor;
        if (canDash) {
            // Cyan/green when enough charge
            arcColor = Color.argb(140, 0, 220, 255);
        } else {
            // Red/orange when low charge
            arcColor = Color.argb(140, 255, 100, 50);
        }
        paint.setColor(arcColor);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawArc(oval, -90, sweepAngle, true, paint);

        // Outer ring
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(canDash ? Color.argb(180, 0, 200, 255) : Color.argb(180, 255, 80, 30));
        canvas.drawCircle(indicatorCX, indicatorCY, indicatorRadius, paint);

        // Charge number in center
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(230, 255, 255, 255));
        paint.setTextSize(indicatorRadius * 0.65f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        canvas.drawText(String.valueOf((int) charge), indicatorCX, indicatorCY + indicatorRadius * 0.25f, paint);
    }

    /**
     * Draw menu button
     */
    private void drawMenuButton(String iconTxt, Canvas canvas, Rect button, boolean isActive) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);

        // Button background
        if (isActive) {
            paint.setColor(Color.argb(120, 255, 140, 0));
        } else {
            paint.setColor(Color.argb(70, 200, 200, 200));
        }
        canvas.drawRoundRect(button.left, button.top, button.right, button.bottom, 10, 10, paint);

        // Border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(button.left, button.top, button.right, button.bottom, 9, 9, paint);

        // Icon
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(50);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        float textX = button.centerX();
        float textY = button.centerY() + 20;
        canvas.drawText(iconTxt, textX, textY, paint);
    }

    /**
     * 绘制捕捉按钮(圆形)。附近有可捕捉目标时高亮，否则灰显。
     */
    private void drawCaptureButton(Canvas canvas, Rect button, boolean pressed) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        float cx = button.centerX();
        float cy = button.centerY();
        float radius = button.width() / 2f;

        boolean ready = GameEngine.getInstance().hasCapturableTarget();

        // 背景
        if (!ready) {
            paint.setColor(Color.argb(90, 90, 90, 90));
        } else if (pressed) {
            paint.setColor(Color.argb(225, 60, 200, 120));
        } else {
            paint.setColor(Color.argb(185, 50, 180, 110));
        }
        canvas.drawCircle(cx, cy, radius, paint);

        // 边框
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(ready ? Color.rgb(150, 255, 190) : Color.rgb(130, 130, 130));
        canvas.drawCircle(cx, cy, radius - 2, paint);
        paint.setStyle(Paint.Style.FILL);

        // 图标文字
        paint.setColor(Color.WHITE);
        paint.setTextSize(radius * 0.72f);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("捕", cx, cy + radius * 0.26f, paint);
    }

    /**
     * Show center toast
     */
    public void showCenterToast(String message, long durationMillis) {
        centerToast = new CenterToast(message, durationMillis);
    }

    /**
     * Show a center screen notification
     */
    public void showNotification(String title, String message, CenterNotification.Type type) {
        currentNotification = new CenterNotification(title, message, type);
        LogUtil.d("GameEngine", "Notification: " + title + " - " + message);
    }

    public void showShopPanel(List<ShopPanel.ShopItem> shopItems) {
        com.game.dream.system.TitleSystem.getInstance().onShopOpen();
        if (shopPanel != null) {
            shopPanel.showShopItems(shopItems);
        }
    }

    public void showPracticePanel() {
        if (practicePanel != null) {
            practicePanel.show();
        }
    }

    public void showAssistPanel() {
        if (assistPanel != null) {
            assistPanel.show();
        }
    }

    public void showIllusionRealmPanel() {
        closeAllPanels();
        if (illusionRealmPanel != null) {
            illusionRealmPanel.show();
        }
    }

    public DialogBox showDialog(String title, String msg, List<String> options, DialogBox.DialogListener listener) {
        if (currentDialog != null) {
            currentDialog.show(title, msg, options, listener);
            return currentDialog;
        }
        return null;
    }

    public EquipSellDialog getEquipSellDialog() {
        return equipSellDialog;
    }

    public void showStockBookPanel() {
        if (stockBookDialog != null) {
            stockBookDialog.show();
        }
    }

    public com.game.dream.ui.StockBookDialog getStockBookDialog() {
        return stockBookDialog;
    }

    public void showGamblingHouse(String dealerName) {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (gamblingDiceOverlay != null) {
            gamblingDiceOverlay.show(dealerName);
        }
    }

    public void showGuzhengOverlay() {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (guzhengOverlay != null) {
            guzhengOverlay.show(null);
        }
    }

    public void showKeyboardOverlay() {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (guzhengOverlay != null && guzhengOverlay.isVisible()) {
            guzhengOverlay.hide();
        }
        if (keyboardOverlay != null) {
            keyboardOverlay.show();
        }
    }

    public void showRingTossOverlay() {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (ringTossOverlay != null) {
            ringTossOverlay.show();
        }
    }

    public void showSurfRideOverlay() {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (surfRideOverlay != null) {
            surfRideOverlay.setScreenSize(screenWidth, screenHeight);
            surfRideOverlay.show();
        }
    }

    /** 冲浪 Overlay 显示期间冻结主世界（含结算画面）。 */
    public boolean isSurfRideActive() {
        return surfRideOverlay != null && surfRideOverlay.isVisible();
    }

    public void showGhostPathTrialOverlay() {
        if (currentDialog != null && currentDialog.isVisible()) {
            currentDialog.hide();
        }
        if (ghostPathTrialOverlay != null) {
            ghostPathTrialOverlay.setScreenSize(screenWidth, screenHeight);
            ghostPathTrialOverlay.show();
        }
    }

    public boolean isGhostPathTrialActive() {
        return ghostPathTrialOverlay != null && ghostPathTrialOverlay.isVisible();
    }

    public void showTitlePanel() {
        if (titlePanel != null) {
            titlePanel.show();
        }
    }

    /**
     * Check if a point is within a circle
     */
    private boolean isPointInCircle(float px, float py, float centerX, float centerY, float radius) {
        float dx = px - centerX;
        float dy = py - centerY;
        return (dx * dx + dy * dy) <= (radius * radius);
    }

    private float surfSteerCenterX() {
        return dpadBounds.centerX();
    }

    private float surfSteerCenterY() {
        return dpadBounds.centerY() + SURF_STEER_OFFSET_Y;
    }

    private float surfSteerRadius() {
        return dpadBounds.width() / 2f;
    }

    private boolean hitSteerPadAt(float x, float y) {
        if (dpadBounds == null) {
            return false;
        }
        if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
            float cx = surfSteerCenterX();
            float cy = surfSteerCenterY();
            float r = surfSteerRadius();
            if (!isInCircle(x, y, cx, cy, r)) {
                return false;
            }
            // 圆盘内仅左右半区起效（与 ◀ / ▶ 一致），正中细条不算起手
            float dead = r * 0.06f;
            return Math.abs(x - cx) >= dead;
        }
        return isInCircle(x, y, dpadBounds.centerX(), dpadBounds.centerY(), dpadBounds.width() / 2);
    }

    /** 冲浪：大圆左半/右半；按住后滑出圆盘仍按相对中线的左右判向。 */
    private void applySurfSteerFromTouch(float touchX, float touchY) {
        if (surfRideOverlay == null || !surfRideOverlay.isPlaying() || dpadBounds == null) {
            return;
        }
        float cx = surfSteerCenterX();
        float r = surfSteerRadius();
        float dead = r * 0.06f;
        if (Math.abs(touchX - cx) < dead) {
            surfRideOverlay.applyDpad(false, false);
        } else if (touchX < cx) {
            surfRideOverlay.applyDpad(true, false);
        } else {
            surfRideOverlay.applyDpad(false, true);
        }
    }

    /** 方向键：四向 + 斜向（扇区同时触发两轴） */
    private void applyDpadDirection(float touchX, float touchY) {
        if (surfRideOverlay != null && surfRideOverlay.isPlaying()) {
            applySurfSteerFromTouch(touchX, touchY);
            return;
        }
        float cx = dpadBounds.centerX();
        float cy = dpadBounds.centerY();
        float dx = touchX - cx;
        float dy = touchY - cy;
        float radius = dpadBounds.width() / 2f;
        if (dx * dx + dy * dy < radius * radius * 0.08f) {
            GameEngine.getInstance().updatePlayerDirection(false, false, false, false);
            return;
        }
        float thresh = radius * 0.32f;
        boolean up = dy < -thresh;
        boolean down = dy > thresh;
        boolean left = dx < -thresh;
        boolean right = dx > thresh;
        GameEngine.getInstance().updatePlayerDirection(up, down, left, right);
    }

    /** 冲刺双击仍用主方向（上下左右之一） */
    private int dpadDominantDirection(float touchX, float touchY) {
        float dx = touchX - dpadBounds.centerX();
        float dy = touchY - dpadBounds.centerY();
        if (Math.abs(dx) > Math.abs(dy)) {
            return dx > 0 ? 3 : 2;
        }
        return dy > 0 ? 0 : 1;
    }

    private boolean isInCircle(float x, float y, float centerX, float centerY, float radius) {
        float dx = x - centerX;
        float dy = y - centerY;
        return (dx * dx + dy * dy) <= (radius * radius);
    }

    /**
     * Handle menu button touches. Called before panel checks so that
     * clicking bottom menu buttons works even when a panel is open.
     */
    private boolean handleMenuButtonTouch(int action, float x, float y) {
        // Check Switch Page Button
        if (TouchUtil.checkIsInTouchRectFloat(switchPageButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN) {
                SkillSystem.getInstance().nextPage();
                int page = SkillSystem.getInstance().getCurrentPageIndex() + 1;
                showNotification("提示", "技能第 " + page + " 页", CenterNotification.Type.INFO);
                return true;
            }
        }

        // Check role info button
        if (roleInfoButton != null && TouchUtil.checkIsInTouchRectFloat(roleInfoButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (roleInfoPanel != null) {
                    boolean wasVisible = roleInfoPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) roleInfoPanel.show();
                }
                return true;
            }
        }

        // Check equipment button
        if (equipmentButton != null && TouchUtil.checkIsInTouchRectFloat(equipmentButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (itemsPanel != null) {
                    boolean wasVisible = itemsPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) itemsPanel.show();
                }
                return true;
            }
        }

        // Check skills button
        if (skillsButton != null && TouchUtil.checkIsInTouchRectFloat(skillsButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (skillsPanel != null) {
                    boolean wasVisible = skillsPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) skillsPanel.show();
                }
                return true;
            }
        }

        // Check Build Equip button
        if (buildEquipButton != null && TouchUtil.checkIsInTouchRectFloat(buildEquipButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (buildEquipPanel != null) {
                    boolean wasVisible = buildEquipPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) buildEquipPanel.show();
                }
                return true;
            }
        }

        // Check Crafting button
        if (craftButton != null && TouchUtil.checkIsInTouchRectFloat(craftButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (craftingPanel != null) {
                    boolean wasVisible = craftingPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) craftingPanel.show();
                }
                return true;
            }
        }

        // Check Quest button
        if (questButton != null && TouchUtil.checkIsInTouchRectFloat(questButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (questPanel != null) {
                    boolean wasVisible = questPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) questPanel.show();
                }
                return true;
            }
        }

        // Check Pet button
        if (petButton != null && TouchUtil.checkIsInTouchRectFloat(petButton, x, y)) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                if (petPanel != null) {
                    boolean wasVisible = petPanel.isVisible();
                    closeAllPanels();
                    if (!wasVisible) petPanel.show();
                }
                return true;
            }
        }

        return false;
    }

    /**
     * Close all open panels
     */
    private void closeAllPanels() {
        if (roleInfoPanel != null) roleInfoPanel.hide();
        if (itemsPanel != null) itemsPanel.hide();
        if (skillsPanel != null) skillsPanel.hide();
        if (buildEquipPanel != null) buildEquipPanel.hide();
        if (craftingPanel != null) craftingPanel.hide();
        if (questPanel != null) questPanel.hide();
        if (petPanel != null) petPanel.hide();
        if (illusionRealmPanel != null) illusionRealmPanel.hide();
        if (shopPanel != null) shopPanel.hide();
    }

    /**
     * 添加消息到消息面板
     */
    public void addMessage(String text, MessagePanel.MessageType type) {
        if (messagePanel != null) {
            messagePanel.addMessage(text, type);
        }
    }

    /**
     * 添加消息到消息面板 (自定义颜色)
     */
    public void addMessage(String text, int color) {
        if (messagePanel != null) {
            messagePanel.addMessage(text, color);
        }
    }

    private void updateFPS() {
        frameCount++;
        long currentTime = System.currentTimeMillis();
        long elapsed = currentTime - fpsUpdateTime;

        // Update FPS every second
        if (elapsed >= 1000) {
            currentFPS = (frameCount * 1000f) / elapsed;
            frameCount = 0;
            fpsUpdateTime = currentTime;
        }
    }

    private float getUsedMemoryMB() {
        long currentTime = System.currentTimeMillis();

        // Only update every 3 seconds
        if (currentTime - lastMemoryUpdateTime >= MEMORY_UPDATE_INTERVAL) {
            android.os.Debug.MemoryInfo memoryInfo = new android.os.Debug.MemoryInfo();
            android.os.Debug.getMemoryInfo(memoryInfo);

            // getTotalPss() returns memory in KB
            long totalPssKB = memoryInfo.getTotalPss();

            // Convert to MB and cache
            cachedMemoryMB = totalPssKB / 1024f;
            lastMemoryUpdateTime = currentTime;
        }

        return cachedMemoryMB;
    }
}
