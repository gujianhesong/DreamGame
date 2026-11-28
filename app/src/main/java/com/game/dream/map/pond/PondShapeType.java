package com.game.dream.map.pond;

/**
 * 观赏池塘外形（园林以圆角多边为主；圆/椭圆保留作兼容，新池勿用）
 */
public enum PondShapeType {
    /** @deprecated 观赏池默认不再随机到该外形 */
    OVAL,
    /** @deprecated 观赏池默认不再随机到该外形 */
    CIRCLE,
    /** 圆角四边形（可随半轴略扁） */
    ROUND_RECT,
    /** 圆角五边形 */
    ROUND_PENTAGON,
    /** 圆角六边形 */
    ROUND_HEXAGON
}