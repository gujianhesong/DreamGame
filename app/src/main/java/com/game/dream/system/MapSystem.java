package com.game.dream.system;

import static com.game.dream.common.Constants.TILE_SIZE;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Pair;

import com.game.dream.bean.MapInfo;
import com.game.dream.map.HellMazeGenerator;
import com.game.dream.map.HellMazeRenderer;
import com.game.dream.map.IllusionRealmMapGenerator;
import com.game.dream.map.DonghaiBayMapGenerator;
import com.game.dream.map.DonghaiBayRenderer;
import com.game.dream.map.DonghaiSeabedMapGenerator;
import com.game.dream.map.DonghaiSeabedRenderer;
import com.game.dream.map.JinlingCityRenderer;
import com.game.dream.map.JinlingMapGenerator;
import com.game.dream.map.MapGenerator;
import com.game.dream.map.MapRenderer;
import com.game.dream.map.MazeGenerator;
import com.game.dream.map.MazeRenderer;
import com.game.dream.map.NetherworldMapGenerator;
import com.game.dream.map.NetherworldRenderer;
import com.game.dream.map.UnderwaterMazeGenerator;
import com.game.dream.map.UnderwaterMazeRenderer;
import com.game.dream.map.VillageRenderer;
import com.game.dream.map.farmland.FarmlandDrawSystem;
import com.game.dream.map.farmland.FarmlandFeatureGenerator;
import com.game.dream.map.farmland.FarmlandInstance;
import com.game.dream.map.pond.PondFeatureGenerator;
import com.game.dream.map.pond.PondFishSystem;
import com.game.dream.map.pond.PondInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MapSystem {
    public static interface OnLoadMapCallback {
        void onLoadMapFinish(int mapId, int[][] mapData);
    }

    private static MapSystem instance = new MapSystem();

    public static MapSystem getInstance() {
        return instance;
    }

    private MapSystem() {
        initMapList();
    }

    // Map dimensions
    public static final int MAP_WIDTH = 10000;
    public static final int MAP_HEIGHT = 10000;

    // 金陵地图尺寸
    public static final int JINLING_MAP_WIDTH = 60000;
    public static final int JINLING_MAP_HEIGHT = 60000;

    public static final int MAP_ID_QING_XI = 1001; //清溪
    public static final int MAP_ID_JIN_LING = 1002; //金陵
    public static final int MAP_ID_DONGHAI_BAY = 1003; //东海湾
    public static final int MAP_ID_DONGHAI_SEABED = 1004; //东海海底
    public static final int MAP_ID_NETHERWORLD = 1005; //地府

    public static final int MAP_ID_QING_XI_MAZE = 2001; //清溪迷宫
    public static final int MAP_ID_UNDERWATER_MAZE = 2002; //海底迷宫一层 珊瑚浅礁
    public static final int MAP_ID_UNDERWATER_MAZE_2 = 2007; //海底迷宫二层 沉船铁闸
    public static final int MAP_ID_UNDERWATER_MAZE_3 = 2008; //海底迷宫三层 龙宫内海
    public static final int MAP_ID_HELL_MAZE_1 = 2003; //地狱迷宫第1层-黄泉迷径
    public static final int MAP_ID_HELL_MAZE_2 = 2004; //地狱迷宫第2层-血池炼狱
    public static final int MAP_ID_HELL_MAZE_3 = 2005; //地狱迷宫第3层-枉死城
    public static final int MAP_ID_HELL_MAZE_4 = 2006; //地狱迷宫第4层-阎罗殿

    public static final int MAP_ID_ILLUSION_REALM = 3001; //幻境挑战
    public static final int ILLUSION_MAP_WIDTH = 3000;
    public static final int ILLUSION_MAP_HEIGHT = 3000;

    public static final int MAP_ID_MONSTER_GALLERY = 3002; //万妖台（怪物造型展示）
    public static final int GALLERY_MAP_WIDTH = 4000;
    public static final int GALLERY_MAP_HEIGHT = 4000;

    // 海底迷宫尺寸
    public static final int UNDERWATER_MAZE_WIDTH = 10000;
    public static final int UNDERWATER_MAZE_HEIGHT = 10000;

    // 地狱迷宫尺寸
    public static final int HELL_MAZE_WIDTH = 8000;
    public static final int HELL_MAZE_HEIGHT = 8000;
    public static final int HELL_MAZE_4_WIDTH = 6000;
    public static final int HELL_MAZE_4_HEIGHT = 6000;

    // 东海湾地图尺寸
    public static final int DONGHAI_MAP_WIDTH = 10000;
    public static final int DONGHAI_MAP_HEIGHT = 10000;

    // 东海海底地图尺寸
    public static final int DONGHAI_SEABED_WIDTH = 20000;
    public static final int DONGHAI_SEABED_HEIGHT = 20000;

    // 地府地图尺寸
    public static final int NETHERWORLD_WIDTH = 20000;
    public static final int NETHERWORLD_HEIGHT = 20000;

    // Map data
    private int[][] mapData; // 0=plain, 1=grassland, 2=forest, 3=lake, 4=snow, 5=swamp, 6=lava
    // Map generator
    private MapGenerator mapGenerator;
    private MazeGenerator mazeGenerator;
    private UnderwaterMazeGenerator underwaterMazeGenerator;
    // Map renderer (extracted to separate class)
    private MapRenderer mapRenderer;
    private MazeRenderer mazeRenderer;
    private UnderwaterMazeRenderer underwaterMazeRenderer;
    private VillageRenderer villageRenderer;

    // 金陵地图专用渲染器
    private JinlingCityRenderer jinlingCityRenderer;
    private List<VillageRenderer> additionalVillageRenderers = new ArrayList<>();

    // 东海湾地图专用渲染器
    private DonghaiBayRenderer donghaiBayRenderer;

    // 东海海底地图专用渲染器
    private DonghaiSeabedRenderer donghaiSeabedRenderer;

    // 地府地图专用渲染器
    private NetherworldRenderer netherworldRenderer;

    // 地狱迷宫渲染器
    private HellMazeRenderer hellMazeRenderer;
    private HellMazeGenerator hellMazeGenerator;

    private List<MapInfo> mapInfoList = new ArrayList<>();
    private MapInfo curMapInfo;
    private int currentMapId = MAP_ID_QING_XI;

    public void loadMapAsync(int mapId, OnLoadMapCallback callback) {
        new Thread(() -> {
            int[][] mapData;

            if (mapId == MAP_ID_JIN_LING) {
                //生成金陵地图数据
                mapData = MapSystem.getInstance().generateJinlingMapData();
            } else {
                loadMap(mapId);
                mapData = this.mapData;
            }

            new Handler(Looper.getMainLooper()).post(() -> {
                if(callback != null){
                    // 如果是异步加载的金陵地图，应用预生成的数据
                    if (mapId == MAP_ID_JIN_LING && mapData != null) {
                        MapSystem.getInstance().loadJinlingFromData(mapData);
                    }

                    callback.onLoadMapFinish(mapId, mapData);
                }
            });
        }).start();
    }

    private void loadMap(int mapId) {
        MapInfo findMap = null;
        for (MapInfo mapInfo : mapInfoList) {
            if (mapInfo.getMapId() == mapId) {
                findMap = mapInfo;
            }
        }
        if (findMap != null) {
            curMapInfo = findMap;
            currentMapId = mapId;
            PondFishSystem.getInstance().clear();
            FarmlandDrawSystem.getInstance().clear();
            // 幻境、万妖台为临时副本，不写入存档地图ID
            if (mapId != MAP_ID_ILLUSION_REALM && mapId != MAP_ID_MONSTER_GALLERY) {
                RoleSystem.getInstance().getRoleInfo().setMapId(mapId);
            }

            // 非地狱迷宫时清除地狱迷宫渲染器
            if (mapId < MAP_ID_HELL_MAZE_1 || mapId > MAP_ID_HELL_MAZE_4) {
                hellMazeRenderer = null;
                hellMazeGenerator = null;
            }

            if (mapId == MAP_ID_QING_XI_MAZE) {
                // 迷宫地图
                mazeGenerator = new MazeGenerator(findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE);
                mapData = mazeGenerator.generateMap();
                curMapInfo.setMapData(mapData);
                mazeRenderer = new MazeRenderer(mapData, MAP_WIDTH, MAP_HEIGHT, TILE_SIZE);
                // 清除其他渲染器
                mapRenderer = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                underwaterMazeRenderer = null;
                underwaterMazeGenerator = null;
                additionalVillageRenderers.clear();
                // 初始化迷宫对象
                MazeSystem.getInstance().initMazeObjects(mapData, mazeGenerator);
                com.game.dream.quest.SideQuest007.onQingxiMazeInitialized(mapData);
            } else if (isUnderwaterMazeId(mapId)) {
                // 海底迷宫（三层，每次进入重新生成）
                underwaterMazeGenerator = new UnderwaterMazeGenerator(findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE);
                mapData = underwaterMazeGenerator.generateMap();
                curMapInfo.setMapData(mapData);
                underwaterMazeRenderer = new UnderwaterMazeRenderer(mapData, UNDERWATER_MAZE_WIDTH, UNDERWATER_MAZE_HEIGHT, TILE_SIZE);
                underwaterMazeRenderer.findExitAndEntrance();
                // 清除其他渲染器
                mapRenderer = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                mazeRenderer = null;
                mazeGenerator = null;
                additionalVillageRenderers.clear();
                // 初始化迷宫对象（复用 MazeSystem，传入海底迷宫的入口/出口坐标）
                MazeSystem.getInstance().initMazeObjects(mapData,
                        underwaterMazeGenerator.getEntranceX(), underwaterMazeGenerator.getEntranceY(),
                        underwaterMazeGenerator.getExitX(), underwaterMazeGenerator.getExitY());
            } else if (mapId >= MAP_ID_HELL_MAZE_1 && mapId <= MAP_ID_HELL_MAZE_4) {
                // 地狱迷宫（4层）
                int hellFloor = mapId - MAP_ID_HELL_MAZE_1 + 1;
                hellMazeGenerator = new HellMazeGenerator(findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE, hellFloor);
                mapData = hellMazeGenerator.generateMap();
                curMapInfo.setMapData(mapData);
                hellMazeRenderer = new HellMazeRenderer(mapData, findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE, hellFloor);
                // 清除其他渲染器
                mapRenderer = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                mazeRenderer = null;
                mazeGenerator = null;
                underwaterMazeRenderer = null;
                underwaterMazeGenerator = null;
                additionalVillageRenderers.clear();
                // 初始化迷宫对象
                MazeSystem.getInstance().initMazeObjects(mapData,
                        hellMazeGenerator.getEntranceX(), hellMazeGenerator.getEntranceY(),
                        hellMazeGenerator.getExitX(), hellMazeGenerator.getExitY());
            } else if (mapId == MAP_ID_JIN_LING) {
                // 金陵大地图
                JinlingMapGenerator jinlingGen = new JinlingMapGenerator(TILE_SIZE);
                mapData = jinlingGen.generateMap();
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, JINLING_MAP_WIDTH, JINLING_MAP_HEIGHT, TILE_SIZE);

                // 初始化金陵主城渲染器
                jinlingCityRenderer = new JinlingCityRenderer();
                jinlingCityRenderer.initCity();

                // 初始化四角村庄渲染器
                additionalVillageRenderers.clear();
                for (int i = 0; i < 4; i++) {
                    int[] bounds = JinlingMapGenerator.getVillageBounds(i);
                    VillageRenderer vr = new VillageRenderer();
                    vr.initVillageWithBounds(bounds[0], bounds[1],
                            bounds[2] - bounds[0], bounds[3] - bounds[1]);
                    additionalVillageRenderers.add(vr);
                }

                // 标记村庄建筑为不可通行
                for (VillageRenderer vr : additionalVillageRenderers) {
                    Rect vBounds = vr.getVillageBounds();
                    if (vBounds != null) {
                        for (int i = vBounds.left; i <= vBounds.right; i += TILE_SIZE) {
                            for (int j = vBounds.top; j <= vBounds.bottom; j += TILE_SIZE) {
                                int tx = i / TILE_SIZE, ty = j / TILE_SIZE;
                                if (ty >= 0 && ty < mapData.length && tx >= 0 && tx < mapData[0].length) {
                                    mapData[ty][tx] = MapGenerator.VILLAGE_CAN_PASS;
                                }
                            }
                        }
                        for (Rect obs : vr.getObstacles()) {
                            int startCol = obs.left / TILE_SIZE;
                            int endCol = obs.right / TILE_SIZE;
                            int startRow = obs.top / TILE_SIZE;
                            int endRow = obs.bottom / TILE_SIZE;
                            for (int r = startRow; r <= endRow; r++) {
                                for (int c = startCol; c <= endCol; c++) {
                                    if (r >= 0 && r < curMapInfo.getMapHeight() / TILE_SIZE
                                            && c >= 0 && c < curMapInfo.getMapWidth() / TILE_SIZE) {
                                        mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                                    }
                                }
                            }
                        }
                    }
                }

                // 标记主城建筑为不可通行
                for (Rect obs : jinlingCityRenderer.getObstacles()) {
                    int startCol = obs.left / TILE_SIZE;
                    int endCol = obs.right / TILE_SIZE;
                    int startRow = obs.top / TILE_SIZE;
                    int endRow = obs.bottom / TILE_SIZE;
                    for (int r = startRow; r <= endRow; r++) {
                        for (int c = startCol; c <= endCol; c++) {
                            int maxTiles = JINLING_MAP_WIDTH / TILE_SIZE;
                            if (r >= 0 && r < JINLING_MAP_HEIGHT / TILE_SIZE
                                    && c >= 0 && c < maxTiles) {
                                mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                            }
                        }
                    }
                }

                // 定点观赏池塘（盖地形 + 初始化游鱼）
                java.util.List<PondInstance> scenicPonds =
                        PondFeatureGenerator.applyToMap(mapId, mapData);
                PondFishSystem.getInstance().init(scenicPonds);

                // 清除迷宫渲染器
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
            } else if (mapId == MAP_ID_DONGHAI_BAY) {
                // 东海湾地图
                DonghaiBayMapGenerator donghaiGen = new DonghaiBayMapGenerator(TILE_SIZE);
                mapData = donghaiGen.generateMap();
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, DONGHAI_MAP_WIDTH, DONGHAI_MAP_HEIGHT, TILE_SIZE);

                // 初始化东海湾渲染器
                donghaiBayRenderer = new DonghaiBayRenderer();
                int[] vBounds = DonghaiBayMapGenerator.getVillageBounds();
                donghaiBayRenderer.init(vBounds, DonghaiBayMapGenerator.getGateCenterYs(), DonghaiBayMapGenerator.getGateHeight());

                // 标记村庄建筑为不可通行
                Rect vBoundsRect = donghaiBayRenderer.getVillageBounds();
                if (vBoundsRect != null) {
                    for (int i = vBoundsRect.left; i <= vBoundsRect.right; i += TILE_SIZE) {
                        for (int j = vBoundsRect.top; j <= vBoundsRect.bottom; j += TILE_SIZE) {
                            int tx = i / TILE_SIZE, ty = j / TILE_SIZE;
                            if (ty >= 0 && ty < mapData.length && tx >= 0 && tx < mapData[0].length) {
                                mapData[ty][tx] = MapGenerator.VILLAGE_CAN_PASS;
                            }
                        }
                    }
                    for (Rect obs : donghaiBayRenderer.getObstacles()) {
                        int startCol = obs.left / TILE_SIZE;
                        int endCol = obs.right / TILE_SIZE;
                        int startRow = obs.top / TILE_SIZE;
                        int endRow = obs.bottom / TILE_SIZE;
                        for (int r = startRow; r <= endRow; r++) {
                            for (int c = startCol; c <= endCol; c++) {
                                if (r >= 0 && r < DONGHAI_MAP_HEIGHT / TILE_SIZE
                                        && c >= 0 && c < DONGHAI_MAP_WIDTH / TILE_SIZE) {
                                    mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                                }
                            }
                        }
                    }
                }

                // 清除其他渲染器
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                additionalVillageRenderers.clear();
            } else if (mapId == MAP_ID_ILLUSION_REALM) {
                int realmTheme = IllusionRealmSystem.getInstance().getCurrentRealm();
                mapData = IllusionRealmMapGenerator.generate(
                        findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE, realmTheme);
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, ILLUSION_MAP_WIDTH, ILLUSION_MAP_HEIGHT, TILE_SIZE);
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                underwaterMazeRenderer = null;
                underwaterMazeGenerator = null;
                additionalVillageRenderers.clear();
            } else if (mapId == MAP_ID_MONSTER_GALLERY) {
                mapData = IllusionRealmMapGenerator.generate(
                        findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE,
                        IllusionRealmMapGenerator.THEME_FANCHEN);
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, GALLERY_MAP_WIDTH, GALLERY_MAP_HEIGHT, TILE_SIZE);
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                underwaterMazeRenderer = null;
                underwaterMazeGenerator = null;
                additionalVillageRenderers.clear();
            } else if (mapId == MAP_ID_DONGHAI_SEABED) {
                // 东海海底地图
                DonghaiSeabedMapGenerator seabedGen = new DonghaiSeabedMapGenerator(TILE_SIZE);
                mapData = seabedGen.generateMap();
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, DONGHAI_SEABED_WIDTH, DONGHAI_SEABED_HEIGHT, TILE_SIZE);

                // 初始化海底渲染器
                donghaiSeabedRenderer = new DonghaiSeabedRenderer();
                donghaiSeabedRenderer.init();

                // 标记龙宫围墙为不可通行
                for (Rect obs : donghaiSeabedRenderer.getObstacles()) {
                    int startCol = obs.left / TILE_SIZE;
                    int endCol = obs.right / TILE_SIZE;
                    int startRow = obs.top / TILE_SIZE;
                    int endRow = obs.bottom / TILE_SIZE;
                    for (int r = startRow; r <= endRow; r++) {
                        for (int c = startCol; c <= endCol; c++) {
                            if (r >= 0 && r < DONGHAI_SEABED_HEIGHT / TILE_SIZE
                                    && c >= 0 && c < DONGHAI_SEABED_WIDTH / TILE_SIZE) {
                                mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                            }
                        }
                    }
                }

                // 清除其他渲染器
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                netherworldRenderer = null;
                additionalVillageRenderers.clear();
            } else if (mapId == MAP_ID_NETHERWORLD) {
                // 地府地图
                NetherworldMapGenerator netherGen = new NetherworldMapGenerator(TILE_SIZE);
                mapData = netherGen.generateMap();
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, NETHERWORLD_WIDTH, NETHERWORLD_HEIGHT, TILE_SIZE);

                // 初始化地府渲染器
                netherworldRenderer = new NetherworldRenderer();
                netherworldRenderer.init();

                // 标记阎罗殿围墙为不可通行
                for (Rect obs : netherworldRenderer.getObstacles()) {
                    int startCol = obs.left / TILE_SIZE;
                    int endCol = obs.right / TILE_SIZE;
                    int startRow = obs.top / TILE_SIZE;
                    int endRow = obs.bottom / TILE_SIZE;
                    for (int r = startRow; r <= endRow; r++) {
                        for (int c = startCol; c <= endCol; c++) {
                            if (r >= 0 && r < NETHERWORLD_HEIGHT / TILE_SIZE
                                    && c >= 0 && c < NETHERWORLD_WIDTH / TILE_SIZE) {
                                mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                            }
                        }
                    }
                }

                // 清除其他渲染器
                mazeRenderer = null;
                mazeGenerator = null;
                villageRenderer = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                underwaterMazeRenderer = null;
                underwaterMazeGenerator = null;
                additionalVillageRenderers.clear();
            } else {
                // 普通地图 (清溪村)
                mapGenerator = new MapGenerator(findMap.getMapWidth(), findMap.getMapHeight(), TILE_SIZE);
                mapData = mapGenerator.generateMap();
                curMapInfo.setMapData(mapData);
                mapRenderer = new MapRenderer(mapData, MAP_WIDTH, MAP_HEIGHT, TILE_SIZE);
                villageRenderer = new VillageRenderer();
                villageRenderer.initVillage(MAP_WIDTH / 2, MAP_WIDTH / 2, MAP_WIDTH, MAP_HEIGHT);
                // 清除迷宫渲染器和金陵渲染器
                mazeRenderer = null;
                mazeGenerator = null;
                jinlingCityRenderer = null;
                donghaiBayRenderer = null;
                donghaiSeabedRenderer = null;
                netherworldRenderer = null;
                additionalVillageRenderers.clear();

                // Mark village houses as non-walkable in the map array
                Rect villageBounds = villageRenderer.getVillageBounds();
                // 排除村庄区域，避免装饰树与村庄树木重叠
                mapRenderer.addDecorationExclusion(villageBounds);
                for (int i = villageBounds.left; i <= villageBounds.right; i += TILE_SIZE) {
                    for (int j = villageBounds.top; j <= villageBounds.bottom; j += TILE_SIZE) {
                        mapData[i/TILE_SIZE][j/TILE_SIZE] = MapGenerator.VILLAGE_CAN_PASS;
                    }
                }
                int tileSize = TILE_SIZE;
                for (Rect obs : villageRenderer.getObstacles()) {
                    int startCol = obs.left / tileSize;
                    int endCol = obs.right / tileSize;
                    int startRow = obs.top / tileSize;
                    int endRow = obs.bottom / tileSize;

                    for (int r = startRow; r <= endRow; r++) {
                        for (int c = startCol; c <= endCol; c++) {
                            if (r >= 0 && r < curMapInfo.getMapHeight() && c >= 0 && c < curMapInfo.getMapWidth()) {
                                mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                            }
                        }
                    }
                }

                if (mapId == MAP_ID_QING_XI) {
                    stripLegacyLakeTiles(mapData);
                    java.util.List<com.game.dream.map.pond.PondInstance> scenicPonds =
                            com.game.dream.map.pond.PondFeatureGenerator.applyToMap(mapId, mapData);
                    PondFishSystem.getInstance().init(scenicPonds);
                    java.util.List<FarmlandInstance> farmlands =
                            FarmlandFeatureGenerator.applyToMap(mapId, mapData);
                    FarmlandDrawSystem.getInstance().init(farmlands);
                }
            }
        }
    }

    /** 清溪旧版 LAKE 水塘 → 草地 */
    private static void stripLegacyLakeTiles(int[][] mapData) {
        if (mapData == null) {
            return;
        }
        for (int y = 0; y < mapData.length; y++) {
            for (int x = 0; x < mapData[0].length; x++) {
                if (mapData[y][x] == MapGenerator.LAKE) {
                    mapData[y][x] = MapGenerator.GRASSLAND;
                }
            }
        }
    }

    private void initMapList() {
        mapInfoList.add(new MapInfo(MAP_ID_QING_XI, "清溪", 10000, 10000, new Pair<>(3520, 5430)));
        mapInfoList.add(new MapInfo(MAP_ID_JIN_LING, "金陵", JINLING_MAP_WIDTH, JINLING_MAP_HEIGHT, new Pair<>(30000, 35430)));
        mapInfoList.add(new MapInfo(MAP_ID_DONGHAI_BAY, "东海湾", DONGHAI_MAP_WIDTH, DONGHAI_MAP_HEIGHT, new Pair<>(3000, 4800)));
        mapInfoList.add(new MapInfo(MAP_ID_DONGHAI_SEABED, "东海海底", DONGHAI_SEABED_WIDTH, DONGHAI_SEABED_HEIGHT,
                new Pair<>(10000, DonghaiSeabedMapGenerator.PALACE_Y2 + 300)));
        mapInfoList.add(new MapInfo(MAP_ID_NETHERWORLD, "地府", NETHERWORLD_WIDTH, NETHERWORLD_HEIGHT,
                new Pair<>(10000, NetherworldMapGenerator.PALACE_Y2 + 300)));

        mapInfoList.add(new MapInfo(MAP_ID_QING_XI_MAZE, "清溪地下迷宫", 10000, 10000, null));
        mapInfoList.add(new MapInfo(MAP_ID_UNDERWATER_MAZE, "珊瑚浅礁", UNDERWATER_MAZE_WIDTH, UNDERWATER_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_UNDERWATER_MAZE_2, "沉船铁闸", UNDERWATER_MAZE_WIDTH, UNDERWATER_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_UNDERWATER_MAZE_3, "龙宫内海", UNDERWATER_MAZE_WIDTH, UNDERWATER_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_HELL_MAZE_1, "黄泉迷径", HELL_MAZE_WIDTH, HELL_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_HELL_MAZE_2, "血池炼狱", HELL_MAZE_WIDTH, HELL_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_HELL_MAZE_3, "枉死城", HELL_MAZE_WIDTH, HELL_MAZE_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_HELL_MAZE_4, "阎罗殿", HELL_MAZE_4_WIDTH, HELL_MAZE_4_HEIGHT, null));
        mapInfoList.add(new MapInfo(MAP_ID_ILLUSION_REALM, "幻境挑战",
                ILLUSION_MAP_WIDTH, ILLUSION_MAP_HEIGHT, new Pair<>(1400, 1400)));
        mapInfoList.add(new MapInfo(MAP_ID_MONSTER_GALLERY, "万妖台",
                GALLERY_MAP_WIDTH, GALLERY_MAP_HEIGHT, new Pair<>(2000, 3600)));
    }

    public boolean isIllusionRealmMap() {
        return currentMapId == MAP_ID_ILLUSION_REALM;
    }

    public boolean isMonsterGalleryMap() {
        return currentMapId == MAP_ID_MONSTER_GALLERY;
    }

    public MapInfo getBornMap() {
        MapInfo bornMap = null;
        for (MapInfo mapInfo : mapInfoList) {
            if (mapInfo.getMapId() == MAP_ID_QING_XI) {
                bornMap = mapInfo;
            }
        }
        return bornMap;
    }

    private List<MapInfo> getMapList() {
        return mapInfoList;
    }

    public Pair<Integer, Integer> getStartPosition() {
        // Find a valid starting position (not on lake or lava)
        int startX = MAP_WIDTH / TILE_SIZE / 2;
        int startY = MAP_HEIGHT / TILE_SIZE / 2;

        // Search for a valid position near the center
        boolean foundValidPosition = false;
        for (int radius = 0; radius < 50 && !foundValidPosition; radius++) {
            for (int dy = -radius; dy <= radius && !foundValidPosition; dy++) {
                for (int dx = -radius; dx <= radius && !foundValidPosition; dx++) {
                    int checkX = startX + dx;
                    int checkY = startY + dy;

                    if (checkX >= 0 && checkX < mapData[0].length && checkY >= 0 && checkY < mapData.length) {
                        int terrain = mapData[checkY][checkX];
                        if (terrain != MapGenerator.LAKE && terrain != MapGenerator.SCENIC_POND && terrain != MapGenerator.LAVA && terrain != MapGenerator.VILLAGE_NO_PASS) {
                            startX = checkX;
                            startY = checkY;
                            foundValidPosition = true;
                        }
                    }
                }
            }
        }
        return new Pair<>(startX, startY);
    }

    public Pair<Integer, Integer> getMapXY(int posX, int posY) {
        int mapX = posX * TILE_SIZE + TILE_SIZE / 2;
        int mapY = posY * TILE_SIZE + TILE_SIZE / 2;
        return new Pair<>(mapX, mapY);
    }

    public MapInfo getCurMapInfo() {
        return curMapInfo;
    }

    public MapInfo getMapInfo(int mapId) {
        for (MapInfo mapInfo : mapInfoList) {
            if (mapInfo.getMapId() == mapId) {
                return mapInfo;
            }
        }
        return null;
    }

    public void cleanup() {
        if (mapRenderer != null) {
            mapRenderer.cleanup();
        }
        if (mazeRenderer != null) {
            mazeRenderer.cleanup();
        }
        if (underwaterMazeRenderer != null) {
            underwaterMazeRenderer.cleanup();
        }
        if (donghaiSeabedRenderer != null) {
            donghaiSeabedRenderer.cleanup();
        }
        if (netherworldRenderer != null) {
            netherworldRenderer.cleanup();
        }
        if (hellMazeRenderer != null) {
            hellMazeRenderer.cleanup();
        }
    }

    public void render(Canvas canvas, float cameraX, float cameraY, int screenWidth, int screenHeight) {
        if (currentMapId == MAP_ID_QING_XI_MAZE) {
            // 迷宫地图渲染
            if (mazeRenderer != null) {
                mazeRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
        } else if (isCurrentUnderwaterMazeMap()) {
            // 海底迷宫渲染
            if (underwaterMazeRenderer != null) {
                underwaterMazeRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
        } else if (currentMapId >= MAP_ID_HELL_MAZE_1 && currentMapId <= MAP_ID_HELL_MAZE_4) {
            // 地狱迷宫渲染
            if (hellMazeRenderer != null) {
                hellMazeRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
        } else {
            // 普通地图渲染
            if (mapRenderer != null) {
                mapRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
            if (villageRenderer != null) {
                villageRenderer.draw(canvas, cameraX, cameraY);
            }
            // 金陵主城渲染
            if (jinlingCityRenderer != null) {
                jinlingCityRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
            // 金陵四角村庄渲染
            for (VillageRenderer vr : additionalVillageRenderers) {
                vr.draw(canvas, cameraX, cameraY);
            }
            // 东海湾渲染（围墙、村庄、海滩）
            if (donghaiBayRenderer != null) {
                donghaiBayRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
            // 东海海底渲染（龙宫、装饰、水下效果）
            if (donghaiSeabedRenderer != null) {
                donghaiSeabedRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
            // 地府渲染（阎罗殿、鬼门关、奈何桥、彼岸花、鬼火、冥雾、幽冥滤镜）
            if (netherworldRenderer != null) {
                netherworldRenderer.draw(canvas, cameraX, cameraY, screenWidth, screenHeight);
            }
        }
    }

    /**
     * 检查坐标是否在村庄安全区内（供 Enemy 调用）
     */
    public boolean isLocationSafe(float x, float y) {
        // 迷宫中没有安全区
        if (isCurrentMazaMap()) {
            return false;
        }
        // 清溪村安全区
        if (villageRenderer != null && villageRenderer.getVillageBounds() != null) {
            Rect bounds = villageRenderer.getVillageBounds();
            int padding = 20;
            if (x >= bounds.left - padding && x <= bounds.right + padding &&
                    y >= bounds.top - padding && y <= bounds.bottom + padding) {
                return true;
            }
        }
        // 金陵主城安全区
        if (jinlingCityRenderer != null && jinlingCityRenderer.getCityBounds() != null) {
            Rect bounds = jinlingCityRenderer.getCityBounds();
            int padding = 20;
            if (x >= bounds.left - padding && x <= bounds.right + padding &&
                    y >= bounds.top - padding && y <= bounds.bottom + padding) {
                return true;
            }
        }
        // 金陵四角村庄安全区
        for (VillageRenderer vr : additionalVillageRenderers) {
            if (vr.getVillageBounds() != null) {
                Rect bounds = vr.getVillageBounds();
                int padding = 20;
                if (x >= bounds.left - padding && x <= bounds.right + padding &&
                        y >= bounds.top - padding && y <= bounds.bottom + padding) {
                    return true;
                }
            }
        }
        // 东海湾村庄安全区
        if (donghaiBayRenderer != null && donghaiBayRenderer.getVillageBounds() != null) {
            Rect bounds = donghaiBayRenderer.getVillageBounds();
            int padding = 20;
            if (x >= bounds.left - padding && x <= bounds.right + padding &&
                    y >= bounds.top - padding && y <= bounds.bottom + padding) {
                return true;
            }
        }
        // 东海海底龙宫安全区
        if (donghaiSeabedRenderer != null && donghaiSeabedRenderer.getPalaceSafeZone() != null) {
            Rect bounds = donghaiSeabedRenderer.getPalaceSafeZone();
            int padding = 20;
            if (x >= bounds.left - padding && x <= bounds.right + padding &&
                    y >= bounds.top - padding && y <= bounds.bottom + padding) {
                return true;
            }
        }
        // 地府阎罗殿安全区
        if (netherworldRenderer != null && netherworldRenderer.getPalaceSafeZone() != null) {
            Rect bounds = netherworldRenderer.getPalaceSafeZone();
            int padding = 20;
            if (x >= bounds.left - padding && x <= bounds.right + padding &&
                    y >= bounds.top - padding && y <= bounds.bottom + padding) {
                return true;
            }
        }
        return false;
    }

    public int getCurrentMapId() {
        return currentMapId;
    }

    /**
     * 是否迷宫地图
     * @return
     */
    public boolean isCurrentMazaMap() {
        return currentMapId >= 2000 && currentMapId < 3000;
    }

    /**
     * 是否地狱迷宫地图
     */
    public boolean isCurrentHellMazeMap() {
        return currentMapId >= MAP_ID_HELL_MAZE_1 && currentMapId <= MAP_ID_HELL_MAZE_4;
    }

    public static boolean isUnderwaterMazeId(int mapId) {
        return mapId == MAP_ID_UNDERWATER_MAZE
                || mapId == MAP_ID_UNDERWATER_MAZE_2
                || mapId == MAP_ID_UNDERWATER_MAZE_3;
    }

    public boolean isCurrentUnderwaterMazeMap() {
        return isUnderwaterMazeId(currentMapId);
    }

    /**
     * 获取当前地狱迷宫层数（1-4），非地狱迷宫返回0
     */
    public int getHellMazeFloor() {
        if (!isCurrentHellMazeMap()) return 0;
        return currentMapId - MAP_ID_HELL_MAZE_1 + 1;
    }

    public HellMazeGenerator getHellMazeGenerator() {
        return hellMazeGenerator;
    }

    /**
     * 地形发生变化时（如陷阱触发）失效包含指定 tile 的 chunk 缓存
     */
    public void invalidateHellMazeChunkAt(int tileX, int tileY) {
        if (hellMazeRenderer != null) {
            hellMazeRenderer.invalidateChunkAt(tileX, tileY);
        }
    }

    /**
     * 获取地图名称
     * @param mapId
     * @return
     */
    public String getMapName(int mapId){
        for(MapInfo mapInfo : mapInfoList){
            if(mapInfo.getMapId() == mapId){
                return mapInfo.getMapName();
            }
        }
        return "未知地图";
    }

    public MazeGenerator getMazeGenerator() {
        return mazeGenerator;
    }

    public UnderwaterMazeGenerator getUnderwaterMazeGenerator() {
        return underwaterMazeGenerator;
    }

    /**
     * 后台生成金陵地图数据（耗时操作，在后台线程调用）
     */
    public int[][] generateJinlingMapData() {
        JinlingMapGenerator jinlingGen = new JinlingMapGenerator(TILE_SIZE);
        return jinlingGen.generateMap();
    }

    /**
     * 使用预生成的地图数据加载金陵地图（快速操作，可在主线程调用）
     */
    public void loadJinlingFromData(int[][] generatedMapData) {
        PondFishSystem.getInstance().clear();
        FarmlandDrawSystem.getInstance().clear();
        currentMapId = MAP_ID_JIN_LING;
        RoleSystem.getInstance().getRoleInfo().setMapId(MAP_ID_JIN_LING);

        // 切换 curMapInfo 到金陵地图对象（确保宽高为 60000x60000）
        for (MapInfo mapInfo : mapInfoList) {
            if (mapInfo.getMapId() == MAP_ID_JIN_LING) {
                curMapInfo = mapInfo;
                break;
            }
        }

        mapData = generatedMapData;
        curMapInfo.setMapData(mapData);
        mapRenderer = new MapRenderer(mapData, JINLING_MAP_WIDTH, JINLING_MAP_HEIGHT, TILE_SIZE);

        // 初始化金陵主城渲染器
        jinlingCityRenderer = new JinlingCityRenderer();
        jinlingCityRenderer.initCity();

        // 初始化四角村庄渲染器
        additionalVillageRenderers.clear();
        for (int i = 0; i < 4; i++) {
            int[] bounds = JinlingMapGenerator.getVillageBounds(i);
            VillageRenderer vr = new VillageRenderer();
            vr.initVillageWithBounds(bounds[0], bounds[1],
                    bounds[2] - bounds[0], bounds[3] - bounds[1]);
            additionalVillageRenderers.add(vr);
        }

        // 并行标记村庄和主城建筑为不可通行（5个独立区域，各一个线程）
        int numWorkers = additionalVillageRenderers.size() + 1;
        ExecutorService obstacleExecutor = Executors.newFixedThreadPool(numWorkers);
        List<Callable<Void>> obstacleTasks = new ArrayList<>();

        // 每个村庄一个线程（区域互不重叠，安全并行）
        for (VillageRenderer vr : additionalVillageRenderers) {
            obstacleTasks.add(() -> {
                Rect vBounds = vr.getVillageBounds();
                if (vBounds != null) {
                    for (int i = vBounds.left; i <= vBounds.right; i += TILE_SIZE) {
                        for (int j = vBounds.top; j <= vBounds.bottom; j += TILE_SIZE) {
                            int tx = i / TILE_SIZE, ty = j / TILE_SIZE;
                            if (ty >= 0 && ty < mapData.length && tx >= 0 && tx < mapData[0].length) {
                                mapData[ty][tx] = MapGenerator.VILLAGE_CAN_PASS;
                            }
                        }
                    }
                    for (Rect obs : vr.getObstacles()) {
                        int startCol = obs.left / TILE_SIZE;
                        int endCol = obs.right / TILE_SIZE;
                        int startRow = obs.top / TILE_SIZE;
                        int endRow = obs.bottom / TILE_SIZE;
                        for (int r = startRow; r <= endRow; r++) {
                            for (int c = startCol; c <= endCol; c++) {
                                if (r >= 0 && r < JINLING_MAP_HEIGHT / TILE_SIZE
                                        && c >= 0 && c < JINLING_MAP_WIDTH / TILE_SIZE) {
                                    mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                                }
                            }
                        }
                    }
                }
                return null;
            });
        }

        // 主城建筑碰撞标记（单独一个线程）
        obstacleTasks.add(() -> {
            for (Rect obs : jinlingCityRenderer.getObstacles()) {
                int startCol = obs.left / TILE_SIZE;
                int endCol = obs.right / TILE_SIZE;
                int startRow = obs.top / TILE_SIZE;
                int endRow = obs.bottom / TILE_SIZE;
                for (int r = startRow; r <= endRow; r++) {
                    for (int c = startCol; c <= endCol; c++) {
                        if (r >= 0 && r < JINLING_MAP_HEIGHT / TILE_SIZE
                                && c >= 0 && c < JINLING_MAP_WIDTH / TILE_SIZE) {
                            mapData[r][c] = MapGenerator.VILLAGE_NO_PASS;
                        }
                    }
                }
            }
            return null;
        });

        try { obstacleExecutor.invokeAll(obstacleTasks); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        obstacleExecutor.shutdown();

        java.util.List<PondInstance> scenicPonds =
                PondFeatureGenerator.applyToMap(MAP_ID_JIN_LING, mapData);
        PondFishSystem.getInstance().init(scenicPonds);

        java.util.List<FarmlandInstance> farmlands =
                FarmlandFeatureGenerator.applyToMap(MAP_ID_JIN_LING, mapData);
        FarmlandDrawSystem.getInstance().init(farmlands);

        // 清除其他渲染器
        mazeRenderer = null;
        mazeGenerator = null;
        villageRenderer = null;
        donghaiBayRenderer = null;
        donghaiSeabedRenderer = null;
        netherworldRenderer = null;
    }

    /**
     * 获取当前地图所有障碍物（村庄房屋、城市建筑、城墙等）
     */
    public List<Rect> getAllVillageObstacles() {
        List<Rect> allObs = new ArrayList<>();
        if (villageRenderer != null) {
            allObs.addAll(villageRenderer.getObstacles());
        }
        for (VillageRenderer vr : additionalVillageRenderers) {
            allObs.addAll(vr.getObstacles());
        }
        // 城市建筑也纳入避障范围（城里动物需要避开房屋和城墙）
        if (jinlingCityRenderer != null && currentMapId == MAP_ID_JIN_LING) {
            allObs.addAll(jinlingCityRenderer.getObstacles());
        }
        // 东海湾村庄障碍物
        if (donghaiBayRenderer != null && currentMapId == MAP_ID_DONGHAI_BAY) {
            allObs.addAll(donghaiBayRenderer.getObstacles());
        }
        // 东海海底龙宫障碍物
        if (donghaiSeabedRenderer != null && currentMapId == MAP_ID_DONGHAI_SEABED) {
            allObs.addAll(donghaiSeabedRenderer.getObstacles());
        }
        // 地府阎罗殿障碍物
        if (netherworldRenderer != null && currentMapId == MAP_ID_NETHERWORLD) {
            allObs.addAll(netherworldRenderer.getObstacles());
        }
        return allObs;
    }
}
