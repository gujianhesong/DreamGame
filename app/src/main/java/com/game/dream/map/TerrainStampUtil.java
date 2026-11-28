package com.game.dream.map;

import java.util.Random;

/**
 * 共享地形印章工具（椭圆斑块等）
 */
public final class TerrainStampUtil {

    private TerrainStampUtil() {
    }

    /**
     * 在地图上盖一个椭圆斑块，边缘按距离衰减概率填充
     */
    public static void stampOvalPatch(int[][] map, int w, int h,
                                      int cx, int cy, int rA, int rB, float angle, int terrain,
                                      Random random) {
        stampOvalPatch(map, w, h, cx, cy, rA, rB, angle, terrain, random, false);
    }

    /**
     * 实心椭圆盖章（无概率锯齿边），用于观赏池塘等需要整齐边界的场景
     */
    public static void stampOvalPatchSolid(int[][] map, int w, int h,
                                           int cx, int cy, int rA, int rB, float angle, int terrain,
                                           boolean onlyPassable) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        int bound = rA + 1;

        for (int dy = -bound; dy <= bound; dy++) {
            int ty = cy + dy;
            if (ty < 0 || ty >= h) continue;
            for (int dx = -bound; dx <= bound; dx++) {
                int tx = cx + dx;
                if (tx < 0 || tx >= w) continue;

                float lx = dx * cos + dy * sin;
                float ly = -dx * sin + dy * cos;
                float val = (lx * lx) / (float) (rA * rA) + (ly * ly) / (float) (rB * rB);

                if (val <= 1.0f) {
                    if (onlyPassable && !isPondOverwriteOk(map[ty][tx])) {
                        continue;
                    }
                    map[ty][tx] = terrain;
                }
            }
        }
    }

    /**
     * @param onlyPassable 为 true 时仅覆盖平原/草地/树林/湖泊，避免盖住道路与建筑
     */
    public static void stampOvalPatch(int[][] map, int w, int h,
                                      int cx, int cy, int rA, int rB, float angle, int terrain,
                                      Random random, boolean onlyPassable) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        int bound = rA + 1;

        for (int dy = -bound; dy <= bound; dy++) {
            int ty = cy + dy;
            if (ty < 0 || ty >= h) continue;
            for (int dx = -bound; dx <= bound; dx++) {
                int tx = cx + dx;
                if (tx < 0 || tx >= w) continue;

                float lx = dx * cos + dy * sin;
                float ly = -dx * sin + dy * cos;
                float val = (lx * lx) / (float) (rA * rA) + (ly * ly) / (float) (rB * rB);

                if (val <= 1.0f) {
                    if (val > 0.7f) {
                        float prob = (1.0f - val) / 0.3f;
                        if (random.nextFloat() > prob) continue;
                    }
                    if (onlyPassable && !isPondOverwriteOk(map[ty][tx])) {
                        continue;
                    }
                    map[ty][tx] = terrain;
                }
            }
        }
    }

    public static boolean isPondOverwriteOk(int tile) {
        return isPondOverwriteOk(tile, false);
    }

    public static boolean isPondOverwriteOk(int tile, boolean allowCityRoad) {
        if (allowCityRoad && tile == MapGenerator.CITY_ROAD) {
            return true;
        }
        return tile == MapGenerator.PLAIN
                || tile == MapGenerator.GRASSLAND
                || tile == MapGenerator.FOREST
                || tile == MapGenerator.LAKE
                || tile == MapGenerator.SCENIC_POND;
    }
}