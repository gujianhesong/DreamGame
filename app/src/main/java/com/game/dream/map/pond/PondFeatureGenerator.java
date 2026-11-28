package com.game.dream.map.pond;

import com.game.dream.common.Constants;
import com.game.dream.map.JinlingMapGenerator;
import com.game.dream.map.MapGenerator;
import com.game.dream.system.MapSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 根据配置在 mapData 上盖池塘并生成观赏鱼实例
 */
public final class PondFeatureGenerator {

    /** 园林感：仅圆角四/五/六边形，不再随机圆或椭圆 */
    private static final PondShapeType[] LANDSCAPE_POND_SHAPES = {
            PondShapeType.ROUND_RECT,
            PondShapeType.ROUND_PENTAGON,
            PondShapeType.ROUND_HEXAGON,
    };

    private static final int[] FISH_COLORS = {
            0xFFE74C3C,
            0xFFF39C12,
            0xFFF1C40F,
            0xFF2ECC71,
            0xFF1ABC9C,
            0xFF3498DB,
            0xFF9B59B6,
            0xFFE91E63,
            0xFFFF6B6B,
            0xFFFFD93D,
            0xFF6BCB77,
            0xFF4D96FF,
    };

    private PondFeatureGenerator() {
    }

    public static List<PondInstance> applyToMap(int mapId, int[][] mapData) {
        List<PondPlacement> placements = PondFeatureRegistry.getPlacements(mapId);
        if (placements.isEmpty() || mapData == null || mapData.length == 0) {
            return new ArrayList<>();
        }
        int tileSize = Constants.TILE_SIZE;
        int w = mapData[0].length;
        int h = mapData.length;
        List<PondInstance> instances = new ArrayList<>();

        if (mapId == MapSystem.MAP_ID_JIN_LING) {
            eraseScenicPondNearPlacements(mapData, placements, tileSize, w, h);
        }

        for (PondPlacement p : placements) {
            Random rng = new Random(p.seed);
            PondShapeType shape = p.preferredShape != null
                    ? p.preferredShape
                    : LANDSCAPE_POND_SHAPES[Math.floorMod(p.seed, LANDSCAPE_POND_SHAPES.length)];

            int halfATiles = p.radiusMinTiles + rng.nextInt(p.radiusMaxTiles - p.radiusMinTiles + 1);
            int halfBTiles;
            if (shape == PondShapeType.CIRCLE) {
                halfBTiles = halfATiles;
            } else if (shape == PondShapeType.OVAL) {
                halfBTiles = (int) (halfATiles * (0.65f + rng.nextFloat() * 0.35f));
            } else if (shape == PondShapeType.ROUND_RECT) {
                halfBTiles = (int) (halfATiles * (0.78f + rng.nextFloat() * 0.42f));
            } else {
                halfBTiles = (int) (halfATiles * (0.65f + rng.nextFloat() * 0.35f));
            }

            float angle = rng.nextFloat() * (float) Math.PI;
            float cornerFrac = 0.22f + rng.nextFloat() * 0.2f;
            int cx = p.anchorX / tileSize;
            int cy = p.anchorY / tileSize;

            PondShapeUtil.stampShape(mapData, w, h, cx, cy, shape, halfATiles, halfBTiles, angle,
                    MapGenerator.SCENIC_POND, true, p.allowCityRoad, cornerFrac);

            float worldCx = cx * tileSize + tileSize * 0.5f;
            float worldCy = cy * tileSize + tileSize * 0.5f;
            float worldRa = halfATiles * tileSize;
            float worldRb = halfBTiles * tileSize;

            PondInstance pond = new PondInstance(shape, worldCx, worldCy, worldRa, worldRb, angle, cornerFrac);

            int countMin = p.fishCountMin;
            int countMax = p.fishCountMax;
            int fishCount = countMin + rng.nextInt(Math.max(1, countMax - countMin + 1));

            float[] pt = new float[2];
            for (int i = 0; i < fishCount; i++) {
                Random fishRng = new Random(p.seed * 31L + i * 977L);
                pond.sampleSpawnPoint(fishRng, i, fishCount, pt);
                int color = FISH_COLORS[fishRng.nextInt(FISH_COLORS.length)];
                pond.addFish(new PondFish(pond, pt[0], pt[1], color, p.seed * 1009L + i));
            }
            instances.add(pond);
        }

        if (mapId == MapSystem.MAP_ID_JIN_LING) {
            restoreJinlingMainCrossroads(mapData, tileSize, w, h);
        }
        return instances;
    }

    /** 保证城心十字主干道不被观赏池占用（与 JinlingMapGenerator 道路半宽 150px 一致） */
    private static void restoreJinlingMainCrossroads(int[][] map, int tileSize, int w, int h) {
        int halfRoadTiles = (150 + tileSize - 1) / tileSize;
        int centerCol = JinlingMapGenerator.CITY_CENTER_X / tileSize;
        int centerRow = JinlingMapGenerator.CITY_CENTER_Y / tileSize;
        int ty1 = Math.max(0, JinlingMapGenerator.CITY_Y1 / tileSize);
        int ty2 = Math.min(h - 1, JinlingMapGenerator.CITY_Y2 / tileSize);
        int tx1 = Math.max(0, JinlingMapGenerator.CITY_X1 / tileSize);
        int tx2 = Math.min(w - 1, JinlingMapGenerator.CITY_X2 / tileSize);

        for (int ty = ty1; ty <= ty2; ty++) {
            for (int dx = -halfRoadTiles; dx <= halfRoadTiles; dx++) {
                int tx = centerCol + dx;
                if (tx >= 0 && tx < w) {
                    map[ty][tx] = MapGenerator.CITY_ROAD;
                }
            }
        }
        for (int tx = tx1; tx <= tx2; tx++) {
            for (int dy = -halfRoadTiles; dy <= halfRoadTiles; dy++) {
                int ty = centerRow + dy;
                if (ty >= 0 && ty < h) {
                    map[ty][tx] = MapGenerator.CITY_ROAD;
                }
            }
        }
    }

    /** 重盖章前清掉旧观赏池瓦片，避免二次加载仍保留旧尺寸 */
    private static void eraseScenicPondNearPlacements(int[][] map, List<PondPlacement> placements,
                                                        int tileSize, int w, int h) {
        for (PondPlacement p : placements) {
            int cx = p.anchorX / tileSize;
            int cy = p.anchorY / tileSize;
            int bound = p.radiusMaxTiles + 5;
            for (int dy = -bound; dy <= bound; dy++) {
                int ty = cy + dy;
                if (ty < 0 || ty >= h) continue;
                for (int dx = -bound; dx <= bound; dx++) {
                    int tx = cx + dx;
                    if (tx < 0 || tx >= w) continue;
                    if (map[ty][tx] == MapGenerator.SCENIC_POND) {
                        map[ty][tx] = MapGenerator.CITY_ROAD;
                    }
                }
            }
        }
    }
}