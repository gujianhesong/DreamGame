package com.game.dream.map.farmland;

import com.game.dream.common.Constants;
import com.game.dream.map.MapGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 在 mapData 上盖章农田地形，并按块随机作物
 */
public final class FarmlandFeatureGenerator {

    private static final CropKind[] CROP_POOL = {
            CropKind.RICE,
            CropKind.CABBAGE,
            CropKind.RADISH,
            CropKind.TOMATO,
            CropKind.CORN,
            CropKind.EGGPLANT,
            CropKind.PEPPER,
            CropKind.CUCUMBER
    };

    private FarmlandFeatureGenerator() {
    }

    public static List<FarmlandInstance> applyToMap(int mapId, int[][] mapData) {
        List<FarmlandPlacement> placements = FarmlandFeatureRegistry.getPlacements(mapId);
        if (placements.isEmpty() || mapData == null || mapData.length == 0) {
            return new ArrayList<>();
        }
        int tile = Constants.TILE_SIZE;
        int h = mapData.length;
        int w = mapData[0].length;
        List<FarmlandInstance> out = new ArrayList<>();
        List<CropKind> cropPlan = buildCropPlan(placements.size(), mapId);

        for (int i = 0; i < placements.size(); i++) {
            FarmlandPlacement p = placements.get(i);
            CropKind crop = cropPlan.get(i);

            int halfW = p.widthTiles / 2;
            int halfH = p.heightTiles / 2;
            int cx = p.centerX / tile;
            int cy = p.centerY / tile;
            int tx0 = cx - halfW;
            int ty0 = cy - halfH;
            int tx1 = tx0 + p.widthTiles - 1;
            int ty1 = ty0 + p.heightTiles - 1;

            stampRect(mapData, w, h, tx0, ty0, tx1, ty1);

            float worldLeft = tx0 * tile;
            float worldTop = ty0 * tile;
            float worldRight = (tx1 + 1) * tile;
            float worldBottom = (ty1 + 1) * tile;

            out.add(new FarmlandInstance(worldLeft, worldTop, worldRight, worldBottom,
                    p.seed, crop));
        }
        return out;
    }

    /**
     * 每张地图固定种子：8 种作物各出现多次并洗牌，避免多块田随机到同一品种。
     */
    private static List<CropKind> buildCropPlan(int fieldCount, int mapId) {
        List<CropKind> list = new ArrayList<>(fieldCount);
        while (list.size() < fieldCount) {
            for (CropKind kind : CROP_POOL) {
                list.add(kind);
                if (list.size() >= fieldCount) {
                    break;
                }
            }
        }
        Collections.shuffle(list, new Random(88001L * 31L + mapId));
        return list;
    }

    private static void stampRect(int[][] map, int w, int h, int tx0, int ty0, int tx1, int ty1) {
        for (int ty = ty0; ty <= ty1; ty++) {
            if (ty < 0 || ty >= h) {
                continue;
            }
            for (int tx = tx0; tx <= tx1; tx++) {
                if (tx < 0 || tx >= w) {
                    continue;
                }
                if (canOverwrite(map[ty][tx])) {
                    map[ty][tx] = MapGenerator.FARMLAND;
                }
            }
        }
    }

    private static boolean canOverwrite(int tile) {
        return tile == MapGenerator.PLAIN
                || tile == MapGenerator.GRASSLAND
                || tile == MapGenerator.FOREST
                || tile == MapGenerator.FARMLAND;
    }
}