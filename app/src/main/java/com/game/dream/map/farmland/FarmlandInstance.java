package com.game.dream.map.farmland;

/**
 * 运行时农田实例：整块一种作物，4×8 或 8×4 栽植格
 */
public class FarmlandInstance {

    public static final int GRID_SHORT = 4;
    public static final int GRID_LONG = 8;

    public final float worldLeft;
    public final float worldTop;
    public final float worldRight;
    public final float worldBottom;
    public final int seed;
    public final CropKind crop;
    /** 沿田块宽度方向的格数 */
    public final int gridCols;
    /** 沿田块高度方向的格数 */
    public final int gridRows;

    public FarmlandInstance(float worldLeft, float worldTop, float worldRight, float worldBottom,
                            int seed, CropKind crop) {
        this.worldLeft = worldLeft;
        this.worldTop = worldTop;
        this.worldRight = worldRight;
        this.worldBottom = worldBottom;
        this.seed = seed;
        this.crop = crop;
        float w = worldRight - worldLeft;
        float h = worldBottom - worldTop;
        if (w >= h) {
            gridCols = GRID_LONG;
            gridRows = GRID_SHORT;
        } else {
            gridCols = GRID_SHORT;
            gridRows = GRID_LONG;
        }
    }

    public boolean intersectsView(float left, float top, float right, float bottom, float pad) {
        return !(worldRight < left - pad || worldLeft > right + pad
                || worldBottom < top - pad || worldTop > bottom + pad);
    }
}