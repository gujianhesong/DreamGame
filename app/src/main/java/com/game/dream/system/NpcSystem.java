package com.game.dream.system;

import com.game.dream.enums.NpcType;
import com.game.dream.npc.AnimalNpc;
import com.game.dream.npc.FunctionNpcManager;
import com.game.dream.npc.Npc;
import com.game.dream.quest.SideQuest005;
import com.game.dream.quest.SideQuest006;
import com.game.dream.quest.SideQuest007;
import com.game.dream.quest.SideQuestManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class NpcSystem {

    private static NpcSystem instance = new NpcSystem();

    public static NpcSystem getInstance() {
        return instance;
    }

    private HashMap<Integer, List<Npc>> npcMap = new HashMap<>();
    /** 防止 load 链里再调 getMapNpcList 时对同一列表边遍历边 add。 */
    private final Set<Integer> mergingMapIds = new HashSet<>();

    private NpcSystem() {
    }

    public List<Npc> getMapNpcList(int mapId) {
        synchronized (npcMap) {
            List<Npc> npcList = npcMap.get(mapId);
            if (npcList == null) {
                npcList = loadMapNpcList(mapId);
                npcMap.put(mapId, npcList);
                return npcList;
            }
            mergeMissingDefinedNpcs(mapId, npcList);
            return npcList;
        }
    }

    /** 热更新或增删配置 NPC 后，把定义里新增的常驻 NPC 补进已缓存列表（不覆盖已有条目）。 */
    private void mergeMissingDefinedNpcs(int mapId, List<Npc> cached) {
        if (cached == null || !mergingMapIds.add(mapId)) {
            return;
        }
        try {
            List<Npc> defined = loadMapNpcList(mapId);
            Set<Integer> present = new HashSet<>();
            for (int i = 0, n = cached.size(); i < n; i++) {
                Npc npc = cached.get(i);
                if (npc != null) {
                    present.add(npc.getId());
                }
            }
            List<Npc> toAdd = new ArrayList<>();
            for (Npc npc : defined) {
                if (npc != null && !present.contains(npc.getId())) {
                    toAdd.add(npc);
                    present.add(npc.getId());
                }
            }
            if (!toAdd.isEmpty()) {
                cached.addAll(toAdd);
            }
        } finally {
            mergingMapIds.remove(mapId);
        }
    }

    private List<Npc> loadMapNpcList(int mapId) {
        List<Npc> npcList = new ArrayList<>();
        switch (mapId) {
            case MapSystem.MAP_ID_QING_XI: {
                //清溪：按村西驿站 / 北侧集市 / 水井广场 / 房前田边分区摆放，避开房屋与水井碰撞箱

                // 西门驿站（出生点西侧通道，房屋在 x>=3845）
                npcList.add(new Npc(100117, "驿站驿丞", NpcType.STATION_MASTER, 3460, 5240));
                npcList.add(new AnimalNpc(100196, "骏马", NpcType.HORSE, 3610, 5150));

                // 北侧集市（北侧空格子南缘，错落站在水井以北）
                npcList.add(new Npc(100151, "药店老板", NpcType.PHARMACIST, 4580, 4440));
                npcList.add(new Npc(100152, "酒馆老板", NpcType.TAVERN_KEEPER, 4760, 4500));
                npcList.add(new Npc(100153, "妙手郎中", NpcType.DOCTOR, 4960, 4450));
                npcList.add(new Npc(100154, "装备收购商", NpcType.MERCHANT, 5160, 4510));
                npcList.add(new Npc(100155, "杂货商人", NpcType.MERCHANT, 5350, 4460));
                npcList.add(new Npc(100102, "云游商人", NpcType.MERCHANT, 5520, 4560));

                // 水井广场
                Npc laoGai = new Npc(100121, "老丐", NpcType.BEGGAR, 4920, 4760);
                laoGai.setHasQuest(true);
                npcList.add(laoGai);
                npcList.add(new Npc(100106, "李婶", NpcType.WOMAN, 4760, 5100));
                npcList.add(new Npc(100105, "赵大哥", NpcType.MAN, 5140, 5110));

                // 东房门口：村长
                Npc villageChief = new Npc(100101, "青溪村村长", NpcType.VILLAGE_ELDER, 6200, 4900);
                villageChief.setHasQuest(true);
                npcList.add(villageChief);

                // 井南干草堆：孩子与来福
                npcList.add(new Npc(100103, "小虎子", NpcType.CHILD_BOY, 4540, 5510));
                Npc xiaoHua = new Npc(100104, "小花", NpcType.CHILD_GIRL, 4400, 5460);
                xiaoHua.setHasQuest(true);
                npcList.add(xiaoHua);
                AnimalNpc laiFu = new AnimalNpc(100193, "来福", NpcType.DOG, 4460, 5585);
                laiFu.setDogCoat(AnimalNpc.DogCoat.FLOWER_WHITE);
                npcList.add(laiFu);

                // 村南田边：张大伯与牛羊，猎户再偏南
                npcList.add(new Npc(100114, "张大伯", NpcType.FARMER, 4680, 6060));
                npcList.add(new AnimalNpc(100194, "绵羊", NpcType.SHEEP, 4860, 6120));
                npcList.add(new AnimalNpc(100195, "老黄牛", NpcType.COW, 4380, 6100));
                npcList.add(new Npc(100115, "李猎户", NpcType.HUNTER, 5200, 6400));

                // 东北树荫：出家人分开站
                npcList.add(new Npc(100111, "清风道长", NpcType.TAOIST, 5960, 4260));
                npcList.add(new Npc(100112, "慧能大师", NpcType.MONK, 5880, 4480));

                // 家禽散养
                npcList.add(new AnimalNpc(100191, "大公鸡", NpcType.CHICKEN, 4280, 4360));
                npcList.add(new AnimalNpc(100192, "小鸭子", NpcType.DUCK, 5220, 5340));
                SideQuest005.decorateQingxiNpcs(npcList);
                SideQuest006.applyToQingxiNpcs(npcList);
                SideQuest007.applyToQingxiNpcs(npcList);

            }
            break;
            case MapSystem.MAP_ID_JIN_LING: {
                //金陵
                npcList.add(new Npc(100201, "金陵驿丞", NpcType.STATION_MASTER, 30200, 35400));
                npcList.add(new AnimalNpc(100202, "骏马", NpcType.HORSE, 30300, 35340));
                npcList.add(new Npc(100209, "玄机真人", NpcType.TAOIST, 29920, 35400));
                npcList.add(new Npc(100210, "培元先生", NpcType.SCHOLAR, 30500, 35400));

                // 西街旗舰店门前（东西主干道上，不进建筑碰撞箱）
                npcList.add(new Npc(100250, "回春堂掌柜", NpcType.PHARMACIST, 25720, 29910));
                npcList.add(new Npc(100251, "济世郎中", NpcType.DOCTOR, 26080, 29910));
                npcList.add(new Npc(100260, "官仓管事", NpcType.SERVANT, 26400, 29910));
                npcList.add(new Npc(100264, "钱庄掌柜", NpcType.MERCHANT, 25600, 30040));
                npcList.add(new Npc(100281, "股簿馆主·沈簿首", NpcType.SCHOLAR, 25820, 29940));
                npcList.add(new Npc(100252, "欧冶铁匠", NpcType.BLACKSMITH, 26400, 30040));

                // 东街旗舰店门前
                npcList.add(new Npc(100253, "龙泉剑庄老板", NpcType.MERCHANT, 32720, 29910));
                npcList.add(new Npc(100263, "藏经商人", NpcType.MONK, 33360, 29910));
                npcList.add(new Npc(100255, "璀璨珠宝商", NpcType.MERCHANT, 34080, 29910));
                npcList.add(new Npc(100254, "铁甲坊老板", NpcType.CRAFTSMAN, 32720, 30040));

                // 北区：醉仙楼、悦来客栈各自门前
                npcList.add(new Npc(100256, "醉仙楼掌柜", NpcType.TAVERN_KEEPER, 25980, 26380));
                npcList.add(new Npc(100257, "悦来客栈老板", NpcType.TAVERN_KEEPER, 33160, 26380));
                npcList.add(new Npc(100278, "红娘·春香", NpcType.WOMAN, 31700, 27880));
                npcList.add(new Npc(100279, "琴师·疏影", NpcType.ENTERTAINER, 31920, 27880));
                npcList.add(new Npc(100289, "蔚莱琴姬", NpcType.ENTERTAINER, 32140, 27880));
                npcList.add(new Npc(100280, "钱麻子", NpcType.GAMBLER, 26660, 26260));

                // 内城花园：观赏池塘两侧空地（避开池心 SCENIC_POND 与钟楼）
                npcList.add(new Npc(100283, "金陵知府", NpcType.PREFECT, 28620, 30980));
                npcList.add(new Npc(100258, "府衙师爷", NpcType.MAGISTRATE_CLERK, 28780, 31100));
                npcList.add(new Npc(100602, "万妖台接引人", NpcType.SERVANT, 31520, 30980));
                Npc nightWatch = new Npc(100286, "金陵更夫", NpcType.NIGHT_WATCH, 31000, 32500);
                nightWatch.setNightOnly(true);
                npcList.add(nightWatch);

                // 南广场东侧：观赏池塘西缘外（原西侧点位与城东池塘重叠）
                npcList.add(new Npc(100265, "杂货商人", NpcType.MERCHANT, 31900, 33420));
                npcList.add(new Npc(100261, "兽医师", NpcType.DOCTOR, 32120, 33420));
                npcList.add(new Npc(100259, "南市收购商", NpcType.MERCHANT, 31900, 33620));
                npcList.add(new Npc(100262, "幻境司事", NpcType.REALM_ATTENDANT, 32120, 33620));
                npcList.add(new Npc(100282, "烟花使者", NpcType.GIRL, 32280, 33740));
                npcList.add(new Npc(100288, "套圈摊主·阿福", NpcType.MERCHANT, 32020, 33520));
                npcList.add(new Npc(100290, "芝麻", NpcType.CHILD_BOY, 31740, 33660));
                npcList.add(new Npc(100291, "核桃", NpcType.CHILD_GIRL, 31940, 33750));
                AnimalNpc yuanBao = new AnimalNpc(100292, "元宝", NpcType.PARROT, 31610, 33830);
                yuanBao.setParrotKind(AnimalNpc.ParrotKind.SUN_CONURE);
                npcList.add(yuanBao);
                AnimalNpc chunBao = new AnimalNpc(100293, "春宝", NpcType.PARROT, 31820, 33850);
                chunBao.setParrotKind(AnimalNpc.ParrotKind.SUN_CONURE);
                npcList.add(chunBao);
                AnimalNpc baiYu = new AnimalNpc(100294, "白玉", NpcType.PARROT, 32030, 33820);
                baiYu.setParrotKind(AnimalNpc.ParrotKind.BUDGIE_WHITE);
                npcList.add(baiYu);

                // 四面城门左右卫兵，面朝城外（0南 1北 2西 3东）
                npcList.add(gateGuard(100270, 29710, 34660, 0));
                npcList.add(gateGuard(100271, 30200, 34660, 0));
                npcList.add(gateGuard(100272, 29710, 25340, 1));
                npcList.add(gateGuard(100273, 30200, 25340, 1));
                npcList.add(gateGuard(100274, 25320, 29710, 2));
                npcList.add(gateGuard(100275, 25320, 30200, 2));
                npcList.add(gateGuard(100276, 34680, 29710, 3));
                npcList.add(gateGuard(100277, 34680, 30200, 3));

                // 金陵西侧鬼差（仅夜间出现，传送地府）
                Npc ghostClerk = new Npc(100207, "鬼差", NpcType.GHOST_CLERK, 24500, 30000);
                ghostClerk.setNightOnly(true);
                npcList.add(ghostClerk);

                // 金陵东侧车夫（传送东海湾）
                npcList.add(new Npc(100208, "东城船夫", NpcType.BOATMAN, 35500, 30000));

                // 四角村庄车夫
                npcList.add(new Npc(100203, "碧波渡(城东北)车夫", NpcType.COACHMAN, 58860, 2200));
                npcList.add(new Npc(100204, "云岩寨(城东南)车夫", NpcType.COACHMAN, 57150, 57800));
                npcList.add(new Npc(100205, "稻香屯(城西南)车夫", NpcType.COACHMAN, 2850, 58200));
                npcList.add(new Npc(100206, "翠微庄(城西北)车夫", NpcType.COACHMAN, 2840, 2270));

                // 碧波渡(东北)小动物 - 放在房屋网格间距和边缘margin中，避免重叠
                npcList.add(new AnimalNpc(100211, "大公鸡", NpcType.CHICKEN, 57600, 1500));
                npcList.add(new AnimalNpc(100212, "旺财", NpcType.DOG, 58400, 1500));
                npcList.add(new AnimalNpc(100213, "小鸭子", NpcType.DUCK, 57600, 2500));
                npcList.add(new AnimalNpc(100223, "绵羊", NpcType.SHEEP, 57200, 1200));
                npcList.add(new AnimalNpc(100224, "老黄牛", NpcType.COW, 58700, 2000));
                npcList.add(new AnimalNpc(100225, "骏马", NpcType.HORSE, 57200, 2800));

                // 云岩寨(东南)小动物
                npcList.add(new AnimalNpc(100214, "绵羊", NpcType.SHEEP, 57600, 57500));
                npcList.add(new AnimalNpc(100215, "大公鸡", NpcType.CHICKEN, 58400, 57500));
                npcList.add(new AnimalNpc(100216, "小鸭子", NpcType.DUCK, 57600, 58500));
                npcList.add(new AnimalNpc(100226, "旺财", NpcType.DOG, 57200, 57200));
                npcList.add(new AnimalNpc(100227, "老黄牛", NpcType.COW, 58700, 58000));
                npcList.add(new AnimalNpc(100228, "骏马", NpcType.HORSE, 57200, 58800));

                // 稻香屯(西南)小动物
                npcList.add(new AnimalNpc(100217, "老黄牛", NpcType.COW, 1600, 57500));
                npcList.add(new AnimalNpc(100218, "旺财", NpcType.DOG, 2400, 57500));
                npcList.add(new AnimalNpc(100219, "大公鸡", NpcType.CHICKEN, 1600, 58500));
                npcList.add(new AnimalNpc(100229, "绵羊", NpcType.SHEEP, 1200, 57200));
                npcList.add(new AnimalNpc(100230, "骏马", NpcType.HORSE, 2700, 58000));
                npcList.add(new AnimalNpc(100231, "小鸭子", NpcType.DUCK, 1200, 58800));

                // 翠微庄(西北)小动物
                npcList.add(new AnimalNpc(100220, "骏马", NpcType.HORSE, 1600, 1500));
                npcList.add(new AnimalNpc(100221, "绵羊", NpcType.SHEEP, 2400, 1500));
                npcList.add(new AnimalNpc(100222, "旺财", NpcType.DOG, 1600, 2500));
                npcList.add(new AnimalNpc(100232, "大公鸡", NpcType.CHICKEN, 1200, 1200));
                npcList.add(new AnimalNpc(100233, "老黄牛", NpcType.COW, 2700, 2000));
                npcList.add(new AnimalNpc(100234, "小鸭子", NpcType.DUCK, 1200, 2800));

                // 城内居民区小动物（放在建筑间隙中，避免重叠）
                // 西区民居间隙：建筑 400x320，间距 200x160，间隙中心 x=25900/26500/..., y=32600/33080/...
                npcList.add(new AnimalNpc(100235, "小公鸡", NpcType.CHICKEN, 27100, 32600));
                npcList.add(new AnimalNpc(100236, "小鸭子", NpcType.DUCK, 28900, 32600));
                npcList.add(new AnimalNpc(100237, "小花狗", NpcType.DOG, 27700, 33080));
                npcList.add(new AnimalNpc(100238, "小绵羊", NpcType.SHEEP, 28300, 33560));
                // 东区民居间隙
                npcList.add(new AnimalNpc(100239, "小公鸡", NpcType.CHICKEN, 32100, 32600));
                npcList.add(new AnimalNpc(100240, "小鸭子", NpcType.DUCK, 33900, 33080));
                npcList.add(new AnimalNpc(100241, "小花狗", NpcType.DOG, 33300, 33560));
                npcList.add(new AnimalNpc(100242, "小绵羊", NpcType.SHEEP, 32700, 34040));

                // 从清溪迁来的闲散居民：北街走一走，南巷钻民居间隙
                npcList.add(new Npc(100123, "柳公子", NpcType.WANDERER, 29920, 26800));
                npcList.add(new Npc(100124, "小翠", NpcType.MAID, 30100, 25840));
                npcList.add(new Npc(100125, "灵儿", NpcType.GIRL, 29920, 27400));
                npcList.add(new Npc(100126, "苏姑娘", NpcType.BEAUTY, 30100, 27200));
                npcList.add(new Npc(100107, "小安子", NpcType.SERVANT, 27100, 33560));
                npcList.add(new Npc(100113, "王护卫", NpcType.SWORDSMAN, 30900, 33110));
                npcList.add(new Npc(100116, "黑风强盗", NpcType.BANDIT, 28900, 34040));
            }
            break;
            case MapSystem.MAP_ID_DONGHAI_BAY: {
                //东海湾
                npcList.add(new Npc(100301, "东海驿丞", NpcType.STATION_MASTER, 3000, 4800));
                npcList.add(new Npc(100287, "东海舵公", NpcType.BOATMAN, 4500, 5000));
                npcList.add(new Npc(100306, "虾兵", NpcType.SOLDIER, 7000, 5000));
                npcList.add(new Npc(100308, "冲浪教头·浪奔", NpcType.MERCHANT, 7200, 4600));
                npcList.add(new AnimalNpc(100302, "大公鸡", NpcType.CHICKEN, 1200, 4200));
                npcList.add(new AnimalNpc(100303, "旺财", NpcType.DOG, 800, 5500));
                npcList.add(new AnimalNpc(100304, "小鸭子", NpcType.DUCK, 5000, 5200));
                npcList.add(new AnimalNpc(100305, "绵羊", NpcType.SHEEP, 600, 4400));
            }
            break;
            case MapSystem.MAP_ID_DONGHAI_SEABED: {
                //东海海底
                npcList.add(new Npc(100401, "驿站虾兵", NpcType.SOLDIER, 10000, 13300));
                npcList.add(new Npc(100402, "龟丞相", NpcType.OLD_MAN, 10500, 10500));
                npcList.add(new Npc(100403, "龙女", NpcType.BEAUTY, 9500, 10500));
                npcList.add(new Npc(100307, "海藏商人", NpcType.MERCHANT, 10000, 10800));
            }
            break;
            case MapSystem.MAP_ID_NETHERWORLD: {
                //地府
                // 引魂使者（返回人间入口，位于鬼门关外、奈何桥北端）
                npcList.add(new Npc(100501, "引魂使者", NpcType.GHOST_CLERK, 10320, 13400));

                // 森罗殿主殿
                npcList.add(new Npc(100502, "阎罗王", NpcType.JUDGE_YANLUO, 10000, 9500));
                npcList.add(new Npc(100503, "崔判官", NpcType.JUDGE_CUI, 10350, 9800));
                npcList.add(new Npc(100509, "冥府书吏", NpcType.MAGISTRATE_CLERK, 9650, 9800));

                // 鬼门关内两侧（黑白无常）
                npcList.add(new Npc(100504, "黑无常", NpcType.GHOST_OFFICER_BLACK, 9750, 12600));
                npcList.add(new Npc(100505, "白无常", NpcType.GHOST_OFFICER_WHITE, 10250, 12600));

                // 鬼门关外两侧（牛头马面）
                npcList.add(new Npc(100506, "牛头", NpcType.COW_HEAD, 9600, 13250));
                npcList.add(new Npc(100507, "马面", NpcType.HORSE_FACE, 10400, 13250));

                // 奈何桥头（孟婆）
                npcList.add(new Npc(100508, "孟婆", NpcType.MENG_PO, 10000, 15500));

                // 殿前鬼差（巡视）
                npcList.add(new Npc(100511, "鬼差·甲", NpcType.GHOST_CLERK, 8500, 11500));
                npcList.add(new Npc(100512, "鬼差·乙", NpcType.GHOST_CLERK, 11500, 11500));
                npcList.add(new Npc(100513, "鬼差·丙", NpcType.GHOST_CLERK, 8500, 8500));
                npcList.add(new Npc(100514, "鬼差·丁", NpcType.GHOST_CLERK, 11500, 8500));

                // 游魂（散布在彼岸花田）
                npcList.add(new Npc(100521, "游魂", NpcType.LOST_SOUL, 14200, 10200));
                npcList.add(new Npc(100522, "游魂", NpcType.LOST_SOUL, 5800, 9800));
                npcList.add(new Npc(100523, "游魂", NpcType.LOST_SOUL, 10000, 5500));
                npcList.add(new Npc(100524, "游魂", NpcType.LOST_SOUL, 13200, 13800));
                npcList.add(new Npc(100525, "游魂", NpcType.LOST_SOUL, 6800, 13500));
                npcList.add(new Npc(100526, "游魂", NpcType.LOST_SOUL, 12500, 6500));

                // 幽魂牢（东南角封闭囚室，主角死亡后囚禁于此）
                // 牢内中心 (18800, 18800)，黑白无常守在两侧，可送主角返回人间
                npcList.add(new Npc(100531, "黑无常", NpcType.GHOST_OFFICER_BLACK, 18550, 18800));
                npcList.add(new Npc(100532, "白无常", NpcType.GHOST_OFFICER_WHITE, 19050, 18800));

                // 地狱迷宫入口（鬼门关外西侧，守护四层炼狱之门）
                npcList.add(new Npc(100540, "地狱鬼差", NpcType.GHOST_CLERK, 9300, 13400));
            }
            break;
            case MapSystem.MAP_ID_MONSTER_GALLERY: {
                npcList.add(new Npc(100601, "万妖台车夫", NpcType.COACHMAN, 2000, 3700));
            }
            break;
        }
        return npcList;
    }

    private static Npc gateGuard(int id, float x, float y, int facing) {
        Npc guard = new Npc(id, "城门衙役", NpcType.YAMEN_RUNNER, x, y);
        guard.setFacingDirection(facing);
        return guard;
    }

    public List<Npc> peekMapNpcList(int mapId) {
        return npcMap.get(mapId);
    }

    public void replaceMapNpcList(int mapId, List<Npc> npcList) {
        synchronized (npcMap) {
            npcMap.put(mapId, npcList != null ? new ArrayList<>(npcList) : new ArrayList<Npc>());
        }
    }

    public Npc findNpc(int mapId, int npcId) {
        List<Npc> npcList = npcMap.get(mapId);
        if (npcList == null) {
            return null;
        }
        for (Npc npc : npcList) {
            if (npc.getId() == npcId) {
                return npc;
            }
        }
        return null;
    }

    public void addNpc(int mapId, Npc npc) {
        if (npc == null) {
            return;
        }
        synchronized (npcMap) {
            List<Npc> current = getMapNpcList(mapId);
            List<Npc> next = new ArrayList<>();
            for (Npc existing : current) {
                if (existing.getId() != npc.getId()) {
                    next.add(existing);
                }
            }
            next.add(npc);
            npcMap.put(mapId, next);
        }
    }

    public void removeNpc(int mapId, int npcId) {
        synchronized (npcMap) {
            List<Npc> current = npcMap.get(mapId);
            if (current == null) {
                return;
            }
            List<Npc> next = new ArrayList<>();
            for (Npc existing : current) {
                if (existing.getId() != npcId) {
                    next.add(existing);
                }
            }
            npcMap.put(mapId, next);
        }
    }

    public void startConversation(Npc npc) {
        boolean handle = SideQuestManager.getInstance().handleQuestConversation(npc);
        if (handle) {
            return;
        }

        handle = ShopSystem.getInstance().handleNpcClick(npc);
        if (handle) {
            return;
        }

        handle = FunctionNpcManager.getInstance().handleNpcClick(npc);
        if (handle) {
            return;
        }

        // 默认对话
        /*List<String> options = Arrays.asList("你好", "有什么事吗？", "再见");
        String message = "欢迎来到青溪村！\n最近村外妖兽横行，少侠可要当心。";
        GameEngine.getInstance().showDialog(null, message, options, new DialogBox.DialogListener() {
            @Override
            public void onOptionSelected(int optionIndex) {

            }
        });*/
    }


}
