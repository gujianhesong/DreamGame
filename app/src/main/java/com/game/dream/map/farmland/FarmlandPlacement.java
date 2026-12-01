package com.game.dream.map.farmland;

/**
 * 定点农田：中心世界坐标 + 瓦片尺寸
 */
public class FarmlandPlacement {

    public final int mapId;
    /** 田块中心世界 X（像素） */
    public final int centerX;
    public final int centerY;
    public final int seed;
    /** 田块宽、高（瓦片数） */
    public final int widthTiles;
    public final int heightTiles;

    public FarmlandPlacement(int mapId, int centerX, int centerY, int seed,
                             int widthTiles, int heightTiles) {
        this.mapId = mapId;
        this.centerX = centerX;
        this.centerY = centerY;
        this.seed = seed;
        this.widthTiles = widthTiles;
        this.heightTiles = heightTiles;
    }
}