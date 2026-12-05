package yumi.music;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * v363：主题商店 / 品景共用的全屏预览。
 *
 * 图片按原图加载；初始比例按屏幕方向决定：
 *  - 同方向（横图+横屏 / 竖图+竖屏）先完整显示；
 *  - 反方向（竖图+横屏 / 横图+竖屏）按比例铺满并居中裁切，绝不拉伸，
 *    也不会横屏里只出现一条竖屏图片。
 * 退出按钮打开后先显示 2 秒，随后贴边半隐藏；可拖到任意一边吸附。
 */
public class PreviewViewer {

    private static final int BG = 0xFF05070A;

    public static void showSource(Context context, String source, String title, ImageView fallback) {
        showSource(context, source, title, fallback, false);
    }

    /** v364：品景全屏专用：无标题、整屏铺满（cover），绝不拉伸。 */
    public static void showScenerySource(Context context, String source, ImageView fallback) {
        showSource(context, source, "", fallback, true);
    }

    private static void showSource(Context context, String source, String title,
                                   ImageView fallback, final boolean forceCover) {
        final Activity activity = context instanceof Activity ? (Activity) context : null;
        if (activity == null || activity.isFinishing()) return;
        String p = source == null ? "" : source.trim();
        if (p.startsWith("assets/")) p = p.substring("assets/".length());
        // v365：非默认壁纸大图已移出 APK，云端图打不开时退回缩略图
        final String thumbAsset = p.contains("wallpapers/thumbs/") ? p : null;
        if (thumbAsset != null) p = p.replace("wallpapers/thumbs/", "wallpapers/");
        if (p.length() == 0) {
            showFallback(activity, fallback, title, forceCover);
            return;
        }
        if (p.startsWith("http://") || p.startsWith("https://")) {
            toast(activity, "正在加载高清预览…");
            final String url = p;
            final String t = title;
            new Thread(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    HttpURLConnection conn = null;
                    InputStream in = null;
                    try {
                        conn = (HttpURLConnection) new URL(url).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(12000);
                        in = conn.getInputStream();
                        bmp = BitmapFactory.decodeStream(in);
                    } catch (Throwable ignored) {
                    } finally {
                        try { if (in != null) in.close(); } catch (Throwable ignored) { }
                        try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
                    }
                    final Bitmap fb = bmp;
                    post(activity, new Runnable() {
                        public void run() {
                            if (fb != null) showBitmap(activity, fb, t, forceCover);
                            else toast(activity, "高清预览加载失败");
                        }
                    });
                }
            }).start();
            return;
        }
        if (p.startsWith("file://")) p = p.substring("file://".length());
        File local = new File(p);
        if (local.isAbsolute() && local.exists()) {
            toast(activity, "正在加载高清预览…");
            final File file = local;
            final String t = title;
            new Thread(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    try {
                        BitmapFactory.Options bounds = new BitmapFactory.Options();
                        bounds.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
                        int max = Math.max(activity.getResources().getDisplayMetrics().widthPixels,
                                activity.getResources().getDisplayMetrics().heightPixels);
                        int sample = 1;
                        while (bounds.outWidth / sample > max * 2 || bounds.outHeight / sample > max * 2) {
                            sample *= 2;
                        }
                        BitmapFactory.Options opts = new BitmapFactory.Options();
                        opts.inSampleSize = sample;
                        bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
                    } catch (Throwable ignored) { }
                    final Bitmap fb = bmp;
                    post(activity, new Runnable() {
                        public void run() {
                            if (fb != null) showBitmap(activity, fb, t, forceCover);
                            else toast(activity, "高清预览加载失败");
                        }
                    });
                }
            }).start();
            return;
        }
        if (p.startsWith("wallpapers/")) {
            toast(activity, "正在加载高清预览…");
            final String asset = p;
            final String t = title;
            new Thread(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    InputStream in = null;
                    try {
                        in = activity.getAssets().open(asset);
                        bmp = BitmapFactory.decodeStream(in);
                    } catch (Throwable ignored) {
                    } finally {
                        try { if (in != null) in.close(); } catch (Throwable ignored) { }
                    }
                    if (bmp == null && thumbAsset != null) {
                        try {
                            in = activity.getAssets().open(thumbAsset);
                            bmp = BitmapFactory.decodeStream(in);
                        } catch (Throwable ignored) {
                        } finally {
                            try { if (in != null) in.close(); } catch (Throwable ignored) { }
                        }
                    }
                    final Bitmap fb = bmp;
                    post(activity, new Runnable() {
                        public void run() {
                            if (fb != null) showBitmap(activity, fb, t, forceCover);
                            else toast(activity, "高清预览加载失败");
                        }
                    });
                }
            }).start();
            return;
        }
        int rid = activity.getResources().getIdentifier(p, "drawable", activity.getPackageName());
        if (rid != 0) {
            try {
                showDrawable(activity, activity.getResources().getDrawable(rid), title, forceCover);
                return;
            } catch (Throwable ignored) { }
        }
        showFallback(activity, fallback, title, forceCover);
    }

    public static void showBitmap(Context context, Bitmap bitmap, String title) {
        if (bitmap == null) return;
        showDrawable(context, new BitmapDrawable(context.getResources(), bitmap), title, false);
    }

    /** v364：品景全屏：无标题、cover 铺满。 */
    public static void showSceneryBitmap(Context context, Bitmap bitmap) {
        if (bitmap == null) return;
        showDrawable(context, new BitmapDrawable(context.getResources(), bitmap), "", true);
    }

    private static void showBitmap(Context context, Bitmap bitmap, String title, boolean forceCover) {
        if (bitmap == null) return;
        showDrawable(context, new BitmapDrawable(context.getResources(), bitmap), title, forceCover);
    }

    public static void showDrawable(Context context, Drawable drawable, String title) {
        showDrawable(context, drawable, title, false);
    }

    /** v364：品景全屏：无标题、cover 铺满。 */
    public static void showSceneryDrawable(Context context, Drawable drawable) {
        showDrawable(context, drawable, "", true);
    }

    private static void showDrawable(Context context, Drawable drawable, String title,
                                     boolean forceCover) {
        final Activity activity = context instanceof Activity ? (Activity) context : null;
        if (activity == null || activity.isFinishing() || drawable == null) return;

        final Dialog dialog = new Dialog(activity,
                android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(BG);
        root.setClickable(true);

        final ZoomImageView image = new ZoomImageView(activity, forceCover);
        image.setBackgroundColor(BG);
        image.setContentDescription(title == null ? "图片预览" : title);
        image.setImageDrawable(drawable);
        root.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        String name = title == null ? "" : title.trim();
        if (name.length() > 0) {
            TextView head = new TextView(activity);
                head.setText(name);
            head.setTextSize(15);
            head.setTextColor(0xFFFFFFFF);
            head.setSingleLine(true);
            head.setEllipsize(android.text.TextUtils.TruncateAt.END);
            head.setPadding(dp(activity, 14), 0, dp(activity, 14), 0);
            GradientDrawable hbg = new GradientDrawable();
            hbg.setColor(0x99000000);
            hbg.setCornerRadius(dp(activity, 10));
            head.setBackgroundDrawable(hbg);
            FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 36));
            hlp.gravity = Gravity.LEFT | Gravity.TOP;
            hlp.leftMargin = dp(activity, 18);
            hlp.topMargin = dp(activity, 16);
            root.addView(head, hlp);
        }

        // 侧边退出：打开先显示 2 秒，随后半隐藏贴边；可拖到四边吸附。
        final TextView exit = new TextView(activity);
        exit.setText("×\n退出");
        exit.setTextSize(13);
        exit.setTextColor(0xFFFFFFFF);
        exit.setGravity(Gravity.CENTER);
        exit.setLineSpacing(0, 0.9f);
        GradientDrawable ebg = new GradientDrawable();
        ebg.setColor(0xCC10151A);
        ebg.setCornerRadius(dp(activity, 12));
        ebg.setStroke(dp(activity, 1), 0x66FFFFFF);
        exit.setBackgroundDrawable(ebg);
        exit.setClickable(true);
        exit.setFocusable(false);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                dp(activity, 58), dp(activity, 72));
        elp.gravity = Gravity.LEFT | Gravity.TOP;
        root.addView(exit, elp);

        final ExitHandle handle = new ExitHandle(activity, root, exit, dialog);
        exit.setOnTouchListener(handle);
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                int rw = r - l, rh = b - t;
                if (rw <= 0 || rh <= 0) return;
                if (rw != or - ol || rh != ob - ot || !handle.positioned) {
                    handle.positionInitial(rw, rh);
                }
            }
        });

        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(true);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(BG));
            w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= 19) {
                w.getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
        }
        dialog.show();
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }
        root.post(new Runnable() {
            public void run() {
                handle.positionInitial(root.getWidth(), root.getHeight());
            }
        });
    }

    private static void showFallback(Activity activity, ImageView fallback, String title,
                                     boolean forceCover) {
        if (fallback != null) {
            Drawable d = fallback.getDrawable();
            if (d != null) {
                showDrawable(activity, d, title, forceCover);
                return;
            }
        }
        toast(activity, "预览还没加载好");
    }

    private static void post(Activity activity, Runnable r) {
        new Handler(Looper.getMainLooper()).post(r);
    }

    private static void toast(Context c, String s) {
        try {
            Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    private static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 全屏退出按钮：拖拽 + 四边吸附 + 2 秒贴边隐藏。 */
    private static class ExitHandle implements View.OnTouchListener {
        private final Context ctx;
        private final FrameLayout root;
        private final TextView view;
        private final Dialog dialog;
        private final Handler handler = new Handler(Looper.getMainLooper());
        boolean positioned;
        private int edge = Gravity.RIGHT;
        private float downRawX, downRawY, startX, startY;
        private boolean dragging;
        private final Runnable hide = new Runnable() {
            public void run() {
                if (!view.isShown()) return;
                float w = view.getWidth(), h = view.getHeight();
                float tx = 0, ty = 0;
                if (edge == Gravity.LEFT) tx = -w * 0.46f;
                else if (edge == Gravity.RIGHT) tx = w * 0.46f;
                else if (edge == Gravity.TOP) ty = -h * 0.46f;
                else if (edge == Gravity.BOTTOM) ty = h * 0.46f;
                view.animate().alpha(0.18f).translationX(tx).translationY(ty)
                        .setDuration(220).start();
            }
        };

        ExitHandle(Context c, FrameLayout root, TextView view, Dialog dialog) {
            this.ctx = c;
            this.root = root;
            this.view = view;
            this.dialog = dialog;
        }

        void positionInitial(int rw, int rh) {
            if (rw <= 0 || rh <= 0) return;
            view.setAlpha(1f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            view.setX(rw - view.getWidth() - dp(ctx, 8));
            view.setY((rh - view.getHeight()) / 2f);
            edge = Gravity.RIGHT;
            positioned = true;
            scheduleHide();
        }

        private void scheduleHide() {
            handler.removeCallbacks(hide);
            handler.postDelayed(hide, 2000);
        }

        private void snap(int rw, int rh) {
            if (rw <= 0 || rh <= 0) return;
            float cx = view.getX() + view.getWidth() / 2f;
            float cy = view.getY() + view.getHeight() / 2f;
            float dl = cx, dr = rw - cx, dt = cy, db = rh - cy;
            int next = Gravity.RIGHT;
            float min = dr;
            if (dl < min) { min = dl; next = Gravity.LEFT; }
            if (dt < min) { min = dt; next = Gravity.TOP; }
            if (db < min) { next = Gravity.BOTTOM; }
            edge = next;
            int m = dp(ctx, 2);
            float x, y;
            if (edge == Gravity.LEFT) {
                x = m;
                y = clamp(cy - view.getHeight() / 2f, m, rh - view.getHeight() - m);
            } else if (edge == Gravity.RIGHT) {
                x = rw - view.getWidth() - m;
                y = clamp(cy - view.getHeight() / 2f, m, rh - view.getHeight() - m);
            } else if (edge == Gravity.TOP) {
                y = m;
                x = clamp(cx - view.getWidth() / 2f, m, rw - view.getWidth() - m);
            } else {
                y = rh - view.getHeight() - m;
                x = clamp(cx - view.getWidth() / 2f, m, rw - view.getWidth() - m);
            }
            view.setX(x);
            view.setY(y);
        }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    handler.removeCallbacks(hide);
                    view.animate().cancel();
                    view.setAlpha(1f);
                    view.setTranslationX(0f);
                    view.setTranslationY(0f);
                    downRawX = e.getRawX();
                    downRawY = e.getRawY();
                    startX = view.getX();
                    startY = view.getY();
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - downRawX;
                    float dy = e.getRawY() - downRawY;
                    if (!dragging && Math.abs(dx) + Math.abs(dy) > dp(ctx, 12)) dragging = true;
                    if (dragging) {
                        int rw = root.getWidth(), rh = root.getHeight();
                        view.setX(clamp(startX + dx, 0, rw - view.getWidth()));
                        view.setY(clamp(startY + dy, 0, rh - view.getHeight()));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        snap(root.getWidth(), root.getHeight());
                        scheduleHide();
                    } else {
                        dialog.dismiss();
                    }
                    return true;
            }
            return false;
        }

        private static float clamp(float v, float min, float max) {
            if (max < min) return min;
            return Math.max(min, Math.min(max, v));
        }
    }

    /** 支持双指缩放、双击放大与拖动；初始比例按图片/屏幕方向自动选择。 */
    private static class ZoomImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private final boolean forceCover;
        private final ScaleGestureDetector scaleDetector;
        private final GestureDetector tapDetector;
        private float baseScale = 1f;
        private float userScale = 1f;
        private int drawW, drawH;
        private float lastX, lastY;
        private boolean dragging;

        ZoomImageView(Context c, boolean forceCover) {
            super(c);
            this.forceCover = forceCover;
            setScaleType(ScaleType.MATRIX);
            setClickable(true);
            scaleDetector = new ScaleGestureDetector(c,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector detector) {
                            if (drawW <= 0 || drawH <= 0) return true;
                            float f = detector.getScaleFactor();
                            float target = userScale * f;
                            if (target < 1f) f = 1f / userScale;
                            if (target > 4f) f = 4f / userScale;
                            matrix.postScale(f, f, detector.getFocusX(), detector.getFocusY());
                            userScale *= f;
                            constrain();
                            setImageMatrix(matrix);
                            return true;
                        }
                    });
            tapDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(MotionEvent e) {
                    if (drawW <= 0 || drawH <= 0) return true;
                    if (userScale < 1.5f) {
                        float f = 2.5f / userScale;
                        matrix.postScale(f, f, e.getX(), e.getY());
                        userScale = 2.5f;
                    } else {
                        fit();
                        return true;
                    }
                    constrain();
                    setImageMatrix(matrix);
                    return true;
                }
            });
        }

        @Override
        public void setImageDrawable(Drawable d) {
            super.setImageDrawable(d);
            post(new Runnable() {
                public void run() { fit(); }
            });
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            fit();
        }

        private void fit() {
            Drawable d = getDrawable();
            if (d == null || getWidth() <= 0 || getHeight() <= 0) return;
            drawW = d.getIntrinsicWidth();
            drawH = d.getIntrinsicHeight();
            if (drawW <= 0 || drawH <= 0) {
                baseScale = 1f;
                matrix.reset();
                setImageMatrix(matrix);
                userScale = 1f;
                return;
            }
            float fit = Math.min(getWidth() / (float) drawW, getHeight() / (float) drawH);
            float cover = Math.max(getWidth() / (float) drawW, getHeight() / (float) drawH);
            boolean sameOrientation = (drawW >= drawH) == (getWidth() >= getHeight());
            // v364：品景全屏必须 cover 铺满；其他主题预览仍保持同向 fit、反向 cover。
            baseScale = forceCover ? cover : (sameOrientation ? fit : cover);
            userScale = 1f;
            matrix.reset();
            matrix.postScale(baseScale, baseScale);
            matrix.postTranslate((getWidth() - drawW * baseScale) / 2f,
                    (getHeight() - drawH * baseScale) / 2f);
            setImageMatrix(matrix);
        }

        private void constrain() {
            if (drawW <= 0 || drawH <= 0 || getWidth() <= 0 || getHeight() <= 0) return;
            float[] v = new float[9];
            matrix.getValues(v);
            float scale = v[Matrix.MSCALE_X];
            float sw = drawW * scale, sh = drawH * scale;
            float tx = v[Matrix.MTRANS_X], ty = v[Matrix.MTRANS_Y];
            float wantX = sw <= getWidth() ? (getWidth() - sw) / 2f
                    : Math.max(getWidth() - sw, Math.min(0, tx));
            float wantY = sh <= getHeight() ? (getHeight() - sh) / 2f
                    : Math.max(getHeight() - sh, Math.min(0, ty));
            matrix.postTranslate(wantX - tx, wantY - ty);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            scaleDetector.onTouchEvent(e);
            tapDetector.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX();
                    lastY = e.getY();
                    dragging = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!scaleDetector.isInProgress() && dragging) {
                        matrix.postTranslate(e.getX() - lastX, e.getY() - lastY);
                        constrain();
                        setImageMatrix(matrix);
                    }
                    lastX = e.getX();
                    lastY = e.getY();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    break;
            }
            return true;
        }
    }
}
