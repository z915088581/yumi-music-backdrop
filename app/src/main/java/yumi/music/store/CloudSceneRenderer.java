package yumi.music.store;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import yumi.music.CoverCache;

/**
 * v426：把 CloudScene 画成封面。
 *
 * 这是“任意封面造型”的执行器：新唱片/新场景只要发一个 scene JSON，
 * 客户端不再需要为每种造型写 Java 分支。
 */
public class CloudSceneRenderer {

    public static Bitmap render(Bitmap cover, CloudScene scene, String label,
                                      CloudAssetLoader loader, float density) {
        if (scene == null || scene.root == null) return null;
        int size = 900;
        try {
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(Color.TRANSPARENT);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (scene.background != null) {
                p.setStyle(Paint.Style.FILL);
                scene.background.applyPaint(p, new RectF(0, 0, size, size));
                c.drawRect(0, 0, size, size, p);
            }
            if (scene.root.children != null) {
                for (int i = 0; i < scene.root.children.size(); i++) {
                    drawNode(c, scene.root.children.get(i), cover, scene, label, loader, size, p, density);
                }
            }
            return out;
        } catch (OutOfMemoryError oom) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void drawNode(Canvas c, CloudNode n, Bitmap cover, CloudScene scene,
                                 String label, CloudAssetLoader loader, int size, Paint p, float density) {
        if (n == null) return;
        if (n.alpha <= 0f) return;
        int save = c.save();
        if (n.alpha < 1f) c.saveLayerAlpha(0, 0, size, size, (int) (255 * n.alpha));
        if (n.rotation != 0f) {
            c.rotate(n.rotation, n.x * size, n.y * size);
        }
        String t = n.type;
        if (CloudNode.T_FRAME.equals(t) || CloudNode.T_GROUP.equals(t)) {
            if (n.background != null) {
                RectF r = rect(n, size);
                p.setStyle(Paint.Style.FILL);
                n.background.applyPaint(p, r);
                c.drawRect(r, p);
            }
            if (n.children != null) {
                for (int i = 0; i < n.children.size(); i++) {
                    drawNode(c, n.children.get(i), cover, scene, label, loader, size, p, density);
                }
            }
        } else if (CloudNode.T_RECT.equals(t)) {
            RectF r = rect(n, size);
            float rad = Math.max(0f, n.radius * size);
            if (n.fill != null) {
                p.setStyle(Paint.Style.FILL);
                n.fill.applyPaint(p, r);
                c.drawRoundRect(r, rad, rad, p);
            }
            if (n.stroke != null && n.strokeWidth > 0f) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(n.strokeWidth * size);
                p.setShader(null);
                p.setColor(n.strokeColor);
                n.stroke.applyPaint(p, r);
                c.drawRoundRect(r, rad, rad, p);
            }
        } else if (CloudNode.T_CIRCLE.equals(t)) {
            float cx = n.x * size;
            float cy = n.y * size;
            float rad = n.r * size;
            if (n.fill != null) {
                p.setStyle(Paint.Style.FILL);
                n.fill.applyPaint(p, new RectF(cx - rad, cy - rad, cx + rad, cy + rad));
                c.drawCircle(cx, cy, rad, p);
            }
            if (n.strokeWidth > 0f) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(n.strokeWidth * size);
                p.setShader(null);
                p.setColor(n.strokeColor);
                c.drawCircle(cx, cy, rad, p);
            }
        } else if (CloudNode.T_RING.equals(t)) {
            float cx = n.x * size;
            float cy = n.y * size;
            float rad = n.r * size;
            p.setStyle(Paint.Style.STROKE);
            float sw = Math.max(1f, n.strokeWidth * size);
            p.setStrokeWidth(sw);
            p.setShader(null);
            p.setColor(n.strokeColor);
            if (n.fill != null) n.fill.applyPaint(p, new RectF(cx - rad, cy - rad, cx + rad, cy + rad));
            c.drawCircle(cx, cy, rad, p);
        } else if (CloudNode.T_LINE.equals(t)) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, n.strokeWidth * size));
            p.setShader(null);
            p.setColor(n.strokeColor);
            if (n.fill != null) {
                n.fill.applyPaint(p, new RectF(0, 0, size, size));
            }
            c.drawLine(n.x * size, n.y * size, n.x2 * size, n.y2 * size, p);
        } else if (CloudNode.T_POLYGON.equals(t)) {
            if (n.points != null && n.points.length >= 6) {
                android.graphics.Path path = new android.graphics.Path();
                path.moveTo(n.points[0] * size, n.points[1] * size);
                for (int i = 2; i + 1 < n.points.length; i += 2) {
                    path.lineTo(n.points[i] * size, n.points[i + 1] * size);
                }
                path.close();
                if (n.fill != null) {
                    p.setStyle(Paint.Style.FILL);
                    n.fill.applyPaint(p, new RectF(0, 0, size, size));
                    c.drawPath(path, p);
                }
                if (n.strokeWidth > 0f) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(n.strokeWidth * size);
                    p.setShader(null);
                    p.setColor(n.strokeColor);
                    c.drawPath(path, p);
                }
            }
        } else if (CloudNode.T_IMAGE.equals(t)) {
            drawImage(c, n, cover, loader, size, p, density);
        } else if (CloudNode.T_TEXT.equals(t)) {
            drawText(c, n, label, size, p);
        } else if (CloudNode.T_ARC.equals(t)) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, n.strokeWidth * size));
            p.setShader(null);
            p.setColor(n.strokeColor);
            float cx = n.x * size;
            float cy = n.y * size;
            float rad = n.r * size;
            c.drawArc(new RectF(cx - rad, cy - rad, cx + rad, cy + rad),
                    n.angleStart, n.angleSweep, false, p);
        }
        if (n.alpha < 1f) c.restoreToCount(save + 1);
        c.restoreToCount(save);
    }

    private static RectF rect(CloudNode n, int size) {
        return new RectF(n.x * size, n.y * size, (n.x + n.w) * size, (n.y + n.h) * size);
    }

    private static void drawImage(Canvas c, CloudNode n, Bitmap cover, CloudAssetLoader loader,
                                  int size, Paint p, float density) {
        Bitmap src = null;
        if ("cover".equals(n.src)) src = cover;
        else if ("mask".equals(n.src) && loader != null) src = loader.load("mask.png");
        else if (loader != null && n.src.length() > 0) src = loader.load(n.src);
        if (src == null) return;
        RectF dst = rect(n, size);
        int save = c.save();
        android.graphics.Path clip = new android.graphics.Path();
        if ("circle".equals(n.shape)) {
            clip.addCircle(dst.centerX(), dst.centerY(),
                    Math.min(dst.width(), dst.height()) / 2f, android.graphics.Path.Direction.CW);
            c.clipPath(clip);
        } else if ("rounded".equals(n.shape) || n.radius > 0f) {
            float rad = n.radius > 0f ? n.radius * size : 12f * density;
            clip.addRoundRect(dst, rad, rad, android.graphics.Path.Direction.CW);
            c.clipPath(clip);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(Color.WHITE);
        p.setAlpha(255);
        if ("stretch".equals(n.fit)) {
            c.drawBitmap(src, null, dst, p);
        } else if ("contain".equals(n.fit)) {
            float scale = Math.min(dst.width() / src.getWidth(), dst.height() / src.getHeight());
            int dw = (int) (src.getWidth() * scale);
            int dh = (int) (src.getHeight() * scale);
            RectF rr = new RectF(dst.centerX() - dw / 2f, dst.centerY() - dh / 2f,
                    dst.centerX() + dw / 2f, dst.centerY() + dh / 2f);
            c.drawBitmap(src, null, rr, p);
        } else {
            BitmapShader shader = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float scale = Math.max(dst.width() / src.getWidth(), dst.height() / src.getHeight());
            m.setScale(scale, scale);
            m.postTranslate(dst.centerX() - src.getWidth() * scale / 2f,
                    dst.centerY() - src.getHeight() * scale / 2f);
            shader.setLocalMatrix(m);
            p.setShader(shader);
            c.drawRect(dst, p);
        }
        if ("dst_in".equals(n.blend)) {
            // 遮罩层：只保留已经画过的内容
            p.setShader(null);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawRect(dst, p);
        }
        p.setXfermode(null);
        p.setShader(null);
        p.setAlpha(255);
        c.restoreToCount(save);
    }

    private static void drawText(Canvas c, CloudNode n, String label, int size, Paint p) {
        String s = n.text;
        if (s == null) s = "";
        s = s.replace("${label}", label == null ? "" : label);
        if (s.length() == 0) return;
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(n.color);
        p.setAlpha(255);
        p.setTextSize(Math.max(1f, n.size * size));
        p.setTypeface(n.bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setShadowLayer(0f, 0f, 0f, 0);
        if (n.shadow) p.setShadowLayer(6f, 0f, 3f, 0xCC000000);
        float x = n.x * size;
        float y = n.y * size;
        if ("center".equals(n.align)) {
            p.setTextAlign(Paint.Align.CENTER);
        } else if ("right".equals(n.align)) {
            p.setTextAlign(Paint.Align.RIGHT);
        } else {
            p.setTextAlign(Paint.Align.LEFT);
        }
        c.drawText(s, x, y, p);
    }
}
