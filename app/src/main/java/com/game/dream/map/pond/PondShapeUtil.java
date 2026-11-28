package com.game.dream.map.pond;

import com.game.dream.map.TerrainStampUtil;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 池塘外形：命中测试、路径、地形盖章
 */
public final class PondShapeUtil {

    private static final int CORNER_ARC_SEGMENTS = 6;

    private PondShapeUtil() {
    }

    public static float cornerRadius(float halfW, float halfH, float cornerFrac) {
        return Math.min(halfW, halfH) * Math.max(0.12f, Math.min(cornerFrac, 0.48f));
    }

    public static float boundRadius(PondShapeType type, float halfW, float halfH) {
        switch (type) {
            case CIRCLE:
                float r = Math.max(halfW, halfH);
                return r + 40f;
            case ROUND_RECT:
                return (float) Math.hypot(halfW, halfH) + 40f;
            case ROUND_PENTAGON:
            case ROUND_HEXAGON:
            case OVAL:
            default:
                return Math.max(halfW, halfH) + 40f;
        }
    }

    private static int regularPolygonSides(PondShapeType type) {
        switch (type) {
            case ROUND_PENTAGON:
                return 5;
            case ROUND_HEXAGON:
                return 6;
            default:
                return 5;
        }
    }

    /** 局部坐标（原点为中心，可再旋转） */
    public static boolean containsLocal(PondShapeType type, float lx, float ly,
                                        float halfW, float halfH, float cornerFrac) {
        switch (type) {
            case CIRCLE: {
                float r = Math.max(halfW, halfH);
                return lx * lx + ly * ly <= r * r;
            }
            case ROUND_RECT:
                return inRoundedRect(lx, ly, halfW, halfH, cornerRadius(halfW, halfH, cornerFrac));
            case ROUND_PENTAGON:
            case ROUND_HEXAGON:
                return inRoundedPolygon(lx, ly, halfW, halfH, regularPolygonSides(type),
                        cornerRadius(halfW, halfH, cornerFrac));
            case OVAL:
            default:
                if (halfW <= 0f || halfH <= 0f) {
                    return false;
                }
                float val = (lx * lx) / (halfW * halfW) + (ly * ly) / (halfH * halfH);
                return val <= 1f;
        }
    }

    public static boolean containsWorld(PondShapeType type, float worldX, float worldY,
                                        float centerX, float centerY, float halfW, float halfH,
                                        float angle, float marginScale, float cornerFrac) {
        float lx;
        float ly;
        float[] local = worldToLocal(worldX, worldY, centerX, centerY, angle);
        lx = local[0] / marginScale;
        ly = local[1] / marginScale;
        return containsLocal(type, lx, ly, halfW, halfH, cornerFrac);
    }

    public static float[] worldToLocal(float worldX, float worldY,
                                       float centerX, float centerY, float angle) {
        float dx = worldX - centerX;
        float dy = worldY - centerY;
        float cos = (float) Math.cos(-angle);
        float sin = (float) Math.sin(-angle);
        return new float[]{dx * cos - dy * sin, dx * sin + dy * cos};
    }

    public static void localToWorld(float lx, float ly, float centerX, float centerY, float angle, float[] out) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        out[0] = centerX + lx * cos - ly * sin;
        out[1] = centerY + lx * sin + ly * cos;
    }

    public static void buildLocalPath(Path path, PondShapeType type, float halfW, float halfH, float cornerFrac) {
        path.reset();
        switch (type) {
            case CIRCLE: {
                float r = Math.max(halfW, halfH);
                path.addCircle(0, 0, r, Path.Direction.CW);
                break;
            }
            case ROUND_RECT: {
                float cr = cornerRadius(halfW, halfH, cornerFrac);
                RectF rect = new RectF(-halfW, -halfH, halfW, halfH);
                path.addRoundRect(rect, cr, cr, Path.Direction.CW);
                break;
            }
            case ROUND_PENTAGON:
            case ROUND_HEXAGON:
                appendRoundedRegularPolygon(path, halfW, halfH, regularPolygonSides(type),
                        cornerRadius(halfW, halfH, cornerFrac));
                break;
            case OVAL:
            default:
                path.addOval(new RectF(-halfW, -halfH, halfW, halfH), Path.Direction.CW);
                break;
        }
    }

    public static void drawLocalShape(Canvas canvas, PondShapeType type,
                                     float halfW, float halfH, float cornerFrac, Paint paint) {
        Path path = new Path();
        buildLocalPath(path, type, halfW, halfH, cornerFrac);
        canvas.drawPath(path, paint);
    }

    /**
     * 在 map 上盖章（halfW/H 为 tile 单位）
     */
    public static void stampShape(int[][] map, int w, int h, int cx, int cy,
                                  PondShapeType type, float halfWTiles, float halfHTiles,
                                  float angle, int terrain, boolean onlyPassable,
                                  boolean allowCityRoad, float cornerFrac) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        int bound = (int) Math.ceil(Math.max(halfWTiles, halfHTiles)) + 2;

        for (int dy = -bound; dy <= bound; dy++) {
            int ty = cy + dy;
            if (ty < 0 || ty >= h) continue;
            for (int dx = -bound; dx <= bound; dx++) {
                int tx = cx + dx;
                if (tx < 0 || tx >= w) continue;
                float lx = dx * cos + dy * sin;
                float ly = -dx * sin + dy * cos;
                if (!containsLocal(type, lx, ly, halfWTiles, halfHTiles, cornerFrac)) {
                    continue;
                }
                if (onlyPassable && !TerrainStampUtil.isPondOverwriteOk(map[ty][tx], allowCityRoad)) {
                    continue;
                }
                map[ty][tx] = terrain;
            }
        }
    }

    private static boolean inRoundedRect(float lx, float ly, float hw, float hh, float cr) {
        float ax = Math.abs(lx);
        float ay = Math.abs(ly);
        if (ax > hw || ay > hh) {
            return false;
        }
        cr = Math.min(cr, Math.min(hw, hh));
        float iw = hw - cr;
        float ih = hh - cr;
        if (ax <= iw || ay <= ih) {
            return true;
        }
        float dx = ax - iw;
        float dy = ay - ih;
        return dx * dx + dy * dy <= cr * cr;
    }

    private static boolean inRoundedPolygon(float lx, float ly, float halfW, float halfH,
                                            int sides, float cornerR) {
        float[][] poly = buildRoundedPolygonPoints(halfW, halfH, sides, cornerR);
        return pointInPolygon(lx, ly, poly);
    }

    private static void appendRoundedRegularPolygon(Path path, float halfW, float halfH,
                                                    int sides, float cornerR) {
        float[][] pts = buildRoundedPolygonPoints(halfW, halfH, sides, cornerR);
        if (pts.length < 3) {
            return;
        }
        path.moveTo(pts[0][0], pts[0][1]);
        for (int i = 1; i < pts.length; i++) {
            path.lineTo(pts[i][0], pts[i][1]);
        }
        path.close();
    }

    /**
     * 正多边形外接于椭圆 halfW/halfH，顶点处用短弧拼出圆角
     */
    private static float[][] buildRoundedPolygonPoints(float halfW, float halfH, int sides, float cornerR) {
        float[] vx = new float[sides];
        float[] vy = new float[sides];
        for (int i = 0; i < sides; i++) {
            double theta = -Math.PI / 2 + i * (2 * Math.PI / sides);
            vx[i] = halfW * (float) Math.cos(theta);
            vy[i] = halfH * (float) Math.sin(theta);
        }

        int totalPts = sides * (CORNER_ARC_SEGMENTS + 1);
        float[][] out = new float[totalPts][2];
        int idx = 0;
        cornerR = Math.min(cornerR, Math.min(halfW, halfH) * 0.35f);

        for (int i = 0; i < sides; i++) {
            int prev = (i + sides - 1) % sides;
            int next = (i + 1) % sides;
            float ex1 = vx[i] - vx[prev];
            float ey1 = vy[i] - vy[prev];
            float len1 = (float) Math.hypot(ex1, ey1);
            float ex2 = vx[next] - vx[i];
            float ey2 = vy[next] - vy[i];
            float len2 = (float) Math.hypot(ex2, ey2);
            if (len1 < 0.01f || len2 < 0.01f) {
                continue;
            }
            ex1 /= len1;
            ey1 /= len1;
            ex2 /= len2;
            ey2 /= len2;

            float sx = vx[i] - ex1 * cornerR;
            float sy = vy[i] - ey1 * cornerR;
            float ex = vx[i] + ex2 * cornerR;
            float ey = vy[i] + ey2 * cornerR;

            for (int s = 0; s <= CORNER_ARC_SEGMENTS; s++) {
                float t = s / (float) CORNER_ARC_SEGMENTS;
                float om = 1f - t;
                float px = om * om * sx + 2 * om * t * vx[i] + t * t * ex;
                float py = om * om * sy + 2 * om * t * vy[i] + t * t * ey;
                out[idx][0] = px;
                out[idx][1] = py;
                idx++;
            }
        }
        if (idx < out.length) {
            float[][] trimmed = new float[idx][2];
            System.arraycopy(out, 0, trimmed, 0, idx);
            return trimmed;
        }
        return out;
    }

    private static boolean pointInPolygon(float x, float y, float[][] poly) {
        boolean inside = false;
        int n = poly.length;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            float xi = poly[i][0], yi = poly[i][1];
            float xj = poly[j][0], yj = poly[j][1];
            boolean intersect = ((yi > y) != (yj > y))
                    && (x < (xj - xi) * (y - yi) / (yj - yi + 1e-6f) + xi);
            if (intersect) {
                inside = !inside;
            }
        }
        return inside;
    }
}