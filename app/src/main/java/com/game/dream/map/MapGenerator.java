package com.game.dream.map;

import java.util.Random;

/**
 * Handles procedural terrain generation with multi-octave noise and biome logic
 */
public class MapGenerator {
    private int mapWidth;
    private int mapHeight;
    private int tileSize;
    private Random random;

    // Terrain type constants
    public static final int PLAIN = 0;
    public static final int GRASSLAND = 1;
    public static final int FOREST = 2;
    public static final int LAKE = 3;
    public static final int SNOW = 4;
    public static final int SWAMP = 5;
    public static final int LAVA = 6;

    // 新增地形类型（金陵地图使用）
    public static final int RIVER = 7;
    public static final int MOUNTAIN = 8;
    public static final int BRIDGE = 9;
    public static final int FARMLAND = 10;
    public static final int CITY_ROAD = 11;
    public static final int CITY_WALL = 12;

    // 东海湾地图地形
    public static final int SAND = 13;
    public static final int SEA = 14;

    // 东海海底地图地形
    public static final int DEEP_SEA = 15;       // 深海（不可通行）
    public static final int CORAL_REEF = 16;     // 珊瑚礁
    public static final int SEA_FLOOR = 17;      // 海底沙地
    public static final int KELP_FOREST = 18;   // 海藻森林
    public static final int HYDROTHERMAL = 19;   // 热液喷口（不可通行）
    public static final int PALACE_GROUND = 20;  // 龙宫地面

    // 地府地图地形
    public static final int NETHER_WASTELAND   = 21; // 幽冥荒原（可通行，主体地表）
    public static final int YELLOW_SPRING_RIVER= 22; // 黄泉河（不可通行）
    public static final int STONE_BRIDGE       = 23; // 奈何桥（可通行）
    public static final int SPIDER_LILY_FIELD  = 24; // 彼岸花田（可通行）
    public static final int GHOST_GATE_WALL    = 25; // 鬼门关城墙（不可通行）
    public static final int JUDGE_HALL_GROUND  = 26; // 阎罗殿地面（可通行）
    public static final int HELL_PIT           = 27; // 地狱深渊（不可通行，边界）
    public static final int BONE_PILE          = 28; // 白骨堆（可通行）
    /** 观赏池塘（不可通行，偏浑浊青绿色，配合平滑水面叠绘） */
    public static final int SCENIC_POND        = 29;

    public static final int VILLAGE_CAN_PASS = 100;
    public static final int VILLAGE_NO_PASS = 101;

    /**
     * Create a new terrain generator
     */
    public MapGenerator(int mapWidth, int mapHeight, int tileSize) {
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
        this.tileSize = tileSize;
        this.random = new Random(12345); // Fixed seed for reproducible maps
    }

    /**
     * Generate the complete terrain map
     */
    public int[][] generateMap() {
        int mapWidthInTiles = mapWidth / tileSize;
        int mapHeightInTiles = mapHeight / tileSize;

        int[][] map = new int[mapHeightInTiles][mapWidthInTiles];

        // Generate elevation and moisture maps
        double[][] elevationMap = new double[mapHeightInTiles][mapWidthInTiles];
        double[][] moistureMap = new double[mapHeightInTiles][mapWidthInTiles];

        generateElevationMap(elevationMap, mapWidthInTiles, mapHeightInTiles);
        generateMoistureMap(moistureMap, mapWidthInTiles, mapHeightInTiles);

        // Convert to terrain types
        convertToTerrain(map, elevationMap, moistureMap, mapWidthInTiles, mapHeightInTiles);

        // Smooth for natural transitions（轻平滑：保留少量树林的分布）
        smoothMap(map, 1);

        return map;
    }

    /**
     * Generate elevation map using multi-octave noise
     */
    private void generateElevationMap(double[][] elevationMap, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Multi-octave noise for elevation
                double elevation = 0;
                elevation += sampleNoise(x, y, 0.02) * 1.0;      // Base layer
                elevation += sampleNoise(x, y, 0.05) * 0.5;      // Detail layer
                elevation += sampleNoise(x, y, 0.1) * 0.25;      // Fine detail
                elevation /= 1.75; // Normalize

                // Add large-scale features (mountains, valleys)
                double largeFeature = Math.sin(x * 0.005) * Math.cos(y * 0.005);
                elevation = elevation * 0.7 + largeFeature * 0.3;

                elevationMap[y][x] = elevation;
            }
        }
    }

    /**
     * Generate moisture map
     */
    private void generateMoistureMap(double[][] moistureMap, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double moisture = 0;
                moisture += sampleNoise(x + 1000, y + 1000, 0.03) * 1.0;
                moisture += sampleNoise(x + 1000, y + 1000, 0.08) * 0.5;
                moisture /= 1.5;

                moistureMap[y][x] = moisture;
            }
        }
    }

    /**
     * Sample pseudo-noise at given coordinates and frequency
     */
    private double sampleNoise(int x, int y, double frequency) {
        double nx = x * frequency;
        double ny = y * frequency;

        // Combine multiple sine/cosine waves
        return (Math.sin(nx) * Math.cos(ny) +
                Math.sin(nx * 1.5 + ny * 0.7) * 0.5 +
                Math.cos(nx * 0.8 - ny * 1.2) * 0.3) / 1.8;
    }

    /**
     * Convert elevation and moisture values to terrain types
     */
    private void convertToTerrain(int[][] map, double[][] elevationMap,
                                  double[][] moistureMap, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double elevation = elevationMap[y][x];
                double moisture = moistureMap[y][x];

                map[y][x] = getTerrainType(elevation, moisture);
            }
        }
    }

    /**
     * Determine terrain type based on elevation and moisture
     * 清溪村风格：以绿地（GRASSLAND）为绝对主体，散落少量树林（FOREST）；水域由观赏池塘模块放置
     */
    private int getTerrainType(double elevation, double moisture) {
        // 低洼 + 高湿度 → 仍为草地（不生成旧版 LAKE 水塘）
        if (elevation < -0.45 && moisture > 0.25) {
            return GRASSLAND;
        }
        // 较高海拔 + 一定湿度 → 树林（约 12~15%，形成小片林地）
        if (elevation > 0.4 && moisture > -0.1) {
            return FOREST;
        }
        // 其余全部为绿地
        return GRASSLAND;
    }

    /**
     * Smooth the map to create natural transitions between terrain types
     */
    private void smoothMap(int[][] map, int iterations) {
        int height = map.length;
        int width = map[0].length;

        for (int iter = 0; iter < iterations; iter++) {
            int[][] newMap = new int[height][width];

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    // Count neighboring terrain types
                    int[] terrainCount = new int[7];

                    // Check 3x3 neighborhood
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (dx == 0 && dy == 0) continue;

                            int nx = x + dx;
                            int ny = y + dy;

                            if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                                terrainCount[map[ny][nx]]++;
                            }
                        }
                    }

                    // Find most common neighbor terrain
                    int mostCommonTerrain = map[y][x];
                    int maxCount = 0;

                    for (int i = 0; i < 7; i++) {
                        if (terrainCount[i] > maxCount) {
                            maxCount = terrainCount[i];
                            mostCommonTerrain = i;
                        }
                    }

                    // Only change if there's a very strong majority (at least 7 out of 8)
                    // 高阈值避免侵蚀少量地形（树林、湖泊）
                    if (maxCount >= 7) {
                        newMap[y][x] = mostCommonTerrain;
                    } else {
                        newMap[y][x] = map[y][x];
                    }
                }
            }

            // Copy new map back
            for (int y = 0; y < height; y++) {
                System.arraycopy(newMap[y], 0, map[y], 0, width);
            }
        }
    }

    /**
     * Get terrain name for display
     */
    public static String getTerrainName(int terrainType) {
        switch (terrainType) {
            case PLAIN: return "Plain";
            case GRASSLAND: return "Grassland";
            case FOREST: return "Forest";
            case LAKE: return "Lake";
            case SNOW: return "Snow";
            case SWAMP: return "Swamp";
            case LAVA: return "Lava";
            default: return "Unknown";
        }
    }

    public static boolean checkCanPass(int[][] mapData, int x, int y) {
        int terrain = mapData[y][x];
        if (terrain == MapGenerator.LAKE || terrain == MapGenerator.SCENIC_POND || terrain == MapGenerator.LAVA
                || terrain == MapGenerator.RIVER || terrain == MapGenerator.MOUNTAIN
                || terrain == MapGenerator.VILLAGE_NO_PASS || terrain == MapGenerator.CITY_WALL
                || terrain == MapGenerator.SEA || terrain == MapGenerator.DEEP_SEA
                || terrain == MapGenerator.HYDROTHERMAL
                || terrain == MapGenerator.YELLOW_SPRING_RIVER
                || terrain == MapGenerator.GHOST_GATE_WALL
                || terrain == MapGenerator.HELL_PIT) {
            return false;
        }
        return true;
    }
}
