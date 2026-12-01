package com.game.dream.map.farmland;

import com.game.dream.map.JinlingMapGenerator;
import com.game.dream.system.MapSystem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 各地图农田锚点（村庄东南西北外侧，每向 2 排×3 列对齐）
 */
public final class FarmlandFeatureRegistry {

    private static final int QINGXI_VILLAGE_MIN = 3334;
    private static final int QINGXI_VILLAGE_MAX = 6667;
    /** 村界外到首排农田中心 */
    private static final int EDGE_MARGIN = 150;
    /** 两排农田中心间距（两块田厚度 + 垄间空地，避免重叠） */
    private static final int ROW_PITCH = 460;
    private static final int TILE_PX = 20;
    /** 南北向田：宽×高（瓦片），约 640×360 像素 */
    private static final int FIELD_W_NS = 32;
    private static final int FIELD_H_NS = 18;
    /** 东西向田：宽×高（瓦片），约 360×640 像素 */
    private static final int FIELD_W_EW = 18;
    private static final int FIELD_H_EW = 32;

    private FarmlandFeatureRegistry() {
    }

    public static List<FarmlandPlacement> getPlacements(int mapId) {
        if (mapId == MapSystem.MAP_ID_QING_XI) {
            return qingXiPlacements();
        }
        if (mapId == MapSystem.MAP_ID_JIN_LING) {
            return jinlingPlacements();
        }
        return Collections.emptyList();
    }

    private static List<FarmlandPlacement> qingXiPlacements() {
        int mapId = MapSystem.MAP_ID_QING_XI;
        List<FarmlandPlacement> list = new ArrayList<>();
        addRingAroundRect(list, mapId,
                QINGXI_VILLAGE_MIN, QINGXI_VILLAGE_MIN,
                QINGXI_VILLAGE_MAX, QINGXI_VILLAGE_MAX, 32001);
        return list;
    }

    /** 金陵四角村庄：碧波渡、云岩寨、稻香屯、翠微庄，各 24 块田 */
    private static List<FarmlandPlacement> jinlingPlacements() {
        int mapId = MapSystem.MAP_ID_JIN_LING;
        List<FarmlandPlacement> list = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            int[] b = JinlingMapGenerator.getVillageBounds(i);
            addRingAroundRect(list, mapId, b[0], b[1], b[2], b[3], 52000 + i * 300);
        }
        return list;
    }

    /**
     * 围绕矩形村界铺 4 向各 2 排×3 列农田（24 块）
     */
    private static void addRingAroundRect(List<FarmlandPlacement> list, int mapId,
                                          int vLeft, int vTop, int vRight, int vBottom,
                                          int baseSeed) {
        int cx = (vLeft + vRight) / 2;
        int cy = (vTop + vBottom) / 2;
        int vW = vRight - vLeft;
        int vH = vBottom - vTop;
        int colSpanX = columnSpan(vW);
        int colSpanY = columnSpan(vH);
        int[] colX = {cx - colSpanX, cx, cx + colSpanX};
        int[] colY = {cy - colSpanY, cy, cy + colSpanY};

        int halfHNs = FIELD_H_NS * TILE_PX / 2;
        int halfWEw = FIELD_W_EW * TILE_PX / 2;

        int northRowNear = vTop - EDGE_MARGIN - halfHNs;
        int northRowFar = northRowNear - ROW_PITCH;
        addHorizonRow(list, mapId, colX, northRowFar, baseSeed);
        addHorizonRow(list, mapId, colX, northRowNear, baseSeed + 3);

        int southRowNear = vBottom + EDGE_MARGIN + halfHNs;
        int southRowFar = southRowNear + ROW_PITCH;
        addHorizonRow(list, mapId, colX, southRowNear, baseSeed + 10);
        addHorizonRow(list, mapId, colX, southRowFar, baseSeed + 13);

        int westRowNear = vLeft - EDGE_MARGIN - halfWEw;
        int westRowFar = westRowNear - ROW_PITCH;
        addVerticalRow(list, mapId, colY, westRowFar, baseSeed + 20);
        addVerticalRow(list, mapId, colY, westRowNear, baseSeed + 23);

        int eastRowNear = vRight + EDGE_MARGIN + halfWEw;
        int eastRowFar = eastRowNear + ROW_PITCH;
        addVerticalRow(list, mapId, colY, eastRowFar, baseSeed + 30);
        addVerticalRow(list, mapId, colY, eastRowNear, baseSeed + 33);
    }

    /** 三列中心间距：大村按清溪比例，小村至少容纳三块田宽 + 垄沟 */
    private static int columnSpan(int villageSpanPx) {
        int proportional = villageSpanPx * 1080 / 3333;
        int minSpan = FIELD_W_NS * TILE_PX + 60;
        return Math.max(proportional, minSpan);
    }

    private static void addHorizonRow(List<FarmlandPlacement> list, int mapId, int[] colX, int centerY, int baseSeed) {
        for (int i = 0; i < 3; i++) {
            list.add(new FarmlandPlacement(mapId, colX[i], centerY, baseSeed + i,
                    FIELD_W_NS, FIELD_H_NS));
        }
    }

    private static void addVerticalRow(List<FarmlandPlacement> list, int mapId, int[] colY, int centerX, int baseSeed) {
        for (int i = 0; i < 3; i++) {
            list.add(new FarmlandPlacement(mapId, centerX, colY[i], baseSeed + i,
                    FIELD_W_EW, FIELD_H_EW));
        }
    }
}