package com.game.dream.map.pond;

import com.game.dream.system.MapSystem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 各地图观赏池塘锚点
 */
public final class PondFeatureRegistry {

    private PondFeatureRegistry() {
    }

    public static List<PondPlacement> getPlacements(int mapId) {
        if (mapId == MapSystem.MAP_ID_JIN_LING) {
            return jinlingPlacements(mapId);
        }
        if (mapId == MapSystem.MAP_ID_QING_XI) {
            return qingXiPlacements(mapId);
        }
        return Collections.emptyList();
    }

    private static List<PondPlacement> jinlingPlacements(int mapId) {
        List<PondPlacement> list = new ArrayList<>();
        // 城内：主城底色为 CITY_ROAD，须 allowCityRoad 才能盖 SCENIC_POND；城心十字街事后复原
        list.add(new PondPlacement(mapId, 30800, 31200, 12011, 26, 28, 7, 11,
                true, PondShapeType.ROUND_PENTAGON));
        list.add(new PondPlacement(mapId, 31400, 33600, 12002, 16, 22, 5, 9,
                true, PondShapeType.ROUND_HEXAGON));
        // 城外：未指定外形时按 seed 在圆角四/五/六边形间轮换
        list.add(new PondPlacement(mapId, 28200, 37800, 11001, 26, 40, 8, 13));
        list.add(new PondPlacement(mapId, 31800, 37900, 11002, 28, 42, 9, 14));
        list.add(new PondPlacement(mapId, 37850, 29600, 11003, 25, 38, 7, 12));
        list.add(new PondPlacement(mapId, 22150, 30400, 11004, 27, 41, 8, 13));
        list.add(new PondPlacement(mapId, 30100, 22600, 11005, 26, 39, 7, 12));
        return list;
    }

    /**
     * 清溪村观赏池塘：放在地图四角，避开村外农田带（约 x/y 2814~7190）
     */
    private static List<PondPlacement> qingXiPlacements(int mapId) {
        List<PondPlacement> list = new ArrayList<>();
        list.add(new PondPlacement(mapId, 1300, 1300, 21001, 14, 22, 6, 11));
        list.add(new PondPlacement(mapId, 8700, 1300, 21002, 15, 23, 6, 11));
        list.add(new PondPlacement(mapId, 1300, 8700, 21003, 13, 21, 5, 10));
        list.add(new PondPlacement(mapId, 8700, 8700, 21004, 14, 22, 6, 11));
        return list;
    }
}