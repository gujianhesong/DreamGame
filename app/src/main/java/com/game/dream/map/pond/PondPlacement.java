package com.game.dream.map.pond;

/**
 * 定点池塘配置：锚点世界坐标 + 随机范围
 */
public class PondPlacement {

    public final int mapId;
    public final int anchorX;
    public final int anchorY;
    public final int seed;
    public final int radiusMinTiles;
    public final int radiusMaxTiles;
    public final int fishCountMin;
    public final int fishCountMax;
    /** 允许盖在城内街道 CITY_ROAD 上（需建筑障碍已先写入 map） */
    public final boolean allowCityRoad;
    /** 为 null 时按 seed 轮换外形 */
    public final PondShapeType preferredShape;

    public PondPlacement(int mapId, int anchorX, int anchorY, int seed,
                         int radiusMinTiles, int radiusMaxTiles,
                         int fishCountMin, int fishCountMax) {
        this(mapId, anchorX, anchorY, seed, radiusMinTiles, radiusMaxTiles,
                fishCountMin, fishCountMax, false, null);
    }

    public PondPlacement(int mapId, int anchorX, int anchorY, int seed,
                         int radiusMinTiles, int radiusMaxTiles,
                         int fishCountMin, int fishCountMax,
                         boolean allowCityRoad, PondShapeType preferredShape) {
        this.mapId = mapId;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.seed = seed;
        this.radiusMinTiles = radiusMinTiles;
        this.radiusMaxTiles = radiusMaxTiles;
        this.fishCountMin = fishCountMin;
        this.fishCountMax = fishCountMax;
        this.allowCityRoad = allowCityRoad;
        this.preferredShape = preferredShape;
    }
}