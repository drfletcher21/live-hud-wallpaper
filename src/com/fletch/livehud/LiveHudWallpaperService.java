package com.fletch.livehud;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class LiveHudWallpaperService extends WallpaperService {
    @Override public Engine onCreateEngine() { return new HudEngine(); }

    private class HudEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean visible = false;
        private int width = 0, height = 0;
        private final long start = System.currentTimeMillis();
        private final Random rng = new Random(666);
        private final float[] bars = new float[48];
        private final float[] blips = new float[24]; // angle, dist, born
        private final float[] stars = new float[220 * 3]; // angle, radius, size
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final SimpleDateFormat clockFmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE yyyy-MM-dd", Locale.US);

        private final Runnable frame = new Runnable() {
            @Override public void run() {
                draw();
                if (visible) handler.postDelayed(this, 42); // ~24 fps, battery-kind
            }
        };

        HudEngine() {
            for (int i = 0; i < bars.length; i++) bars[i] = rng.nextFloat();
            for (int i = 0; i < blips.length; i += 3) {
                blips[i] = rng.nextFloat() * 360f;
                blips[i + 1] = 0.2f + rng.nextFloat() * 0.75f;
                blips[i + 2] = rng.nextFloat() * 8f;
            }
            for (int i = 0; i < stars.length; i += 3) {
                stars[i] = rng.nextFloat() * 360f;
                stars[i + 1] = (float) Math.sqrt(rng.nextFloat());
                stars[i + 2] = 0.5f + rng.nextFloat() * 1.6f;
            }
            p.setTypeface(Typeface.MONOSPACE);
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            handler.removeCallbacks(frame);
            if (v) handler.post(frame);
        }
        @Override public void onSurfaceChanged(SurfaceHolder h, int f, int w, int ht) {
            width = w; height = ht; draw();
        }
        @Override public void onSurfaceDestroyed(SurfaceHolder h) {
            visible = false; handler.removeCallbacks(frame);
        }
        @Override public void onDestroy() {
            visible = false; handler.removeCallbacks(frame);
        }

        private int teal(int a) { return Color.argb(a, 25, 211, 218); }
        private int dim(int a) { return Color.argb(a, 18, 110, 118); }
        private int orange(int a) { return Color.argb(a, 255, 90, 42); }

        private void panel(Canvas c, float x, float y, float w, float h, String label, float u) {
            p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(140, 3, 18, 21));
            c.drawRect(x, y, x + w, y + h, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1f, u * 0.12f));
            p.setColor(dim(200)); c.drawRect(x, y, x + w, y + h, p);
            // corner ticks
            p.setColor(teal(255)); float t = u * 1.6f;
            c.drawLine(x, y + t, x, y, p); c.drawLine(x, y, x + t, y, p);
            c.drawLine(x + w - t, y, x + w, y, p); c.drawLine(x + w, y, x + w, y + t, p);
            c.drawLine(x, y + h - t, x, y + h, p); c.drawLine(x, y + h, x + t, y + h, p);
            c.drawLine(x + w - t, y + h, x + w, y + h, p); c.drawLine(x + w, y + h - t, x + w, y + h, p);
            p.setStyle(Paint.Style.FILL); p.setColor(teal(220));
            p.setTextSize(u * 1.5f);
            c.drawText(label, x + u * 0.8f, y + u * 2.1f, p);
        }

        private double noise(double x, double y, double t) {
            return Math.sin(x * 1.7 + t * 0.21) + Math.sin(y * 2.3 - t * 0.16)
                 + Math.sin((x + y) * 1.1 + t * 0.11) + Math.sin(Math.hypot(x - 3, y - 2) * 1.9 - t * 0.27);
        }

        private void contours(Canvas c, float x, float y, float w, float h, double t, float u) {
            c.save(); c.clipRect(x, y, x + w, y + h);
            // grid
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(dim(70));
            for (int i = 1; i < 10; i++) {
                c.drawLine(x + w * i / 10f, y, x + w * i / 10f, y + h, p);
                c.drawLine(x, y + h * i / 10f, x + w, y + h * i / 10f, p);
            }
            // marching-squares-ish isolines on a coarse field
            int cols = 56, rows = Math.max(24, (int) (56 * h / w));
            double[][] f = new double[rows + 1][cols + 1];
            for (int j = 0; j <= rows; j++)
                for (int i = 0; i <= cols; i++)
                    f[j][i] = noise(i * 6.0 / cols, j * 6.0 / rows, t);
            p.setStrokeWidth(Math.max(1f, u * 0.09f));
            for (int level = -3; level <= 3; level++) {
                p.setColor(level == 0 ? orange(190) : teal(90 + Math.abs(level) * 28));
                path.reset();
                for (int j = 0; j < rows; j++) {
                    for (int i = 0; i < cols; i++) {
                        double a = f[j][i], b = f[j][i + 1], d = f[j + 1][i + 1], e = f[j + 1][i];
                        float x0 = x + w * i / cols, x1 = x + w * (i + 1) / cols;
                        float y0 = y + h * j / rows, y1 = y + h * (j + 1) / rows;
                        // linear-interpolated edge crossings
                        float[] px = new float[4], py = new float[4]; int n = 0;
                        if ((a - level) * (b - level) < 0) { px[n] = x0 + (x1 - x0) * (float) ((level - a) / (b - a)); py[n++] = y0; }
                        if ((b - level) * (d - level) < 0) { px[n] = x1; py[n++] = y0 + (y1 - y0) * (float) ((level - b) / (d - b)); }
                        if ((e - level) * (d - level) < 0) { px[n] = x0 + (x1 - x0) * (float) ((level - e) / (d - e)); py[n++] = y1; }
                        if ((a - level) * (e - level) < 0) { px[n] = x0; py[n++] = y0 + (y1 - y0) * (float) ((level - a) / (e - a)); }
                        if (n >= 2) { path.moveTo(px[0], py[0]); path.lineTo(px[1], py[1]); }
                        if (n == 4) { path.moveTo(px[2], py[2]); path.lineTo(px[3], py[3]); }
                    }
                }
                c.drawPath(path, p);
            }
            // plotted route + travelling marker
            p.setColor(Color.argb(235, 220, 250, 250)); p.setStrokeWidth(Math.max(1.5f, u * 0.16f));
            path.reset();
            int pts = 60;
            for (int i = 0; i <= pts; i++) {
                float fx = i / (float) pts;
                float px = x + w * (0.08f + 0.84f * fx);
                float py = y + h * (0.82f - 0.62f * fx + 0.10f * (float) Math.sin(fx * 9 + 1.3));
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            c.drawPath(path, p);
            float mf = (float) ((t * 0.05) % 1.0);
            float mx = x + w * (0.08f + 0.84f * mf);
            float my = y + h * (0.82f - 0.62f * mf + 0.10f * (float) Math.sin(mf * 9 + 1.3));
            p.setStyle(Paint.Style.FILL); p.setColor(orange(255));
            c.drawCircle(mx, my, u * 0.55f, p);
            p.setStyle(Paint.Style.STROKE); p.setColor(orange(160));
            c.drawCircle(mx, my, u * (1.1f + 0.5f * (float) Math.sin(t * 3)), p);
            c.restore();
        }

        private void waveform(Canvas c, float x, float y, float w, float h, double t, float u, int color) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.2f, u * 0.14f));
            p.setColor(color); path.reset();
            int pts = 120;
            for (int i = 0; i <= pts; i++) {
                float fx = i / (float) pts;
                double v = Math.sin(fx * 22 + t * 2.4) * 0.45 + Math.sin(fx * 47 - t * 3.7) * 0.28
                         + Math.sin(fx * 9 + t * 1.1) * 0.27;
                float px = x + w * fx, py = y + h / 2 - (float) v * h * 0.42f;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            c.drawPath(path, p);
            p.setColor(dim(120)); p.setStrokeWidth(1f);
            c.drawLine(x, y + h / 2, x + w, y + h / 2, p);
        }

        private void spectrum(Canvas c, float x, float y, float w, float h, double t, float u) {
            float bw = w / bars.length;
            for (int i = 0; i < bars.length; i++) {
                double target = 0.5 + 0.5 * Math.sin(t * 2.2 + i * 0.55) * Math.sin(t * 0.9 + i * 0.13);
                bars[i] += (float) ((target - bars[i]) * 0.25);
                float bh = Math.max(u * 0.3f, bars[i] * h);
                p.setStyle(Paint.Style.FILL);
                p.setColor(bars[i] > 0.82f ? orange(235) : teal(200));
                c.drawRect(x + i * bw + 1, y + h - bh, x + (i + 1) * bw - 1, y + h, p);
            }
        }

        private void radar(Canvas c, float cx, float cy, float r, double t, float u) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1f, u * 0.1f));
            for (int i = 1; i <= 3; i++) { p.setColor(dim(160)); c.drawCircle(cx, cy, r * i / 3f, p); }
            p.setColor(dim(110));
            c.drawLine(cx - r, cy, cx + r, cy, p); c.drawLine(cx, cy - r, cx, cy + r, p);
            double sweep = (t * 55) % 360;
            // fading sweep trail
            for (int i = 0; i < 36; i++) {
                double ang = Math.toRadians(sweep - i * 2.2);
                p.setColor(teal(Math.max(0, 200 - i * 6)));
                p.setStrokeWidth(Math.max(1f, u * 0.14f));
                c.drawLine(cx, cy, cx + r * (float) Math.cos(ang), cy + r * (float) Math.sin(ang), p);
            }
            for (int i = 0; i < blips.length; i += 3) {
                double diff = ((sweep - blips[i]) % 360 + 360) % 360;
                int alpha = (int) Math.max(0, 255 - diff * 1.1);
                if (alpha <= 0) continue;
                double ang = Math.toRadians(blips[i]);
                p.setStyle(Paint.Style.FILL); p.setColor(orange(alpha));
                c.drawCircle(cx + r * blips[i + 1] * (float) Math.cos(ang),
                             cy + r * blips[i + 1] * (float) Math.sin(ang), u * 0.4f, p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(teal(255));
            c.drawCircle(cx, cy, u * 0.35f, p);
        }

        private void telemetry(Canvas c, float x, float y, float w, double t, float u) {
            p.setStyle(Paint.Style.FILL); p.setTextSize(u * 1.55f);
            String[] labels = {"SIG", "CH-A", "CH-B", "TEMP", "BUS", "SYNC", "SEED", "FPS"};
            for (int i = 0; i < labels.length; i++) {
                double v = 0.5 + 0.5 * Math.sin(t * (0.6 + i * 0.23) + i * 1.7);
                float ry = y + i * u * 2.55f;
                p.setColor(dim(255)); c.drawText(labels[i], x, ry, p);
                float bx = x + u * 6.2f, bw = w - u * 11.5f;
                p.setColor(Color.argb(90, 18, 110, 118));
                c.drawRect(bx, ry - u * 1.15f, bx + bw, ry - u * 0.25f, p);
                p.setColor(v > 0.85 ? orange(240) : teal(225));
                c.drawRect(bx, ry - u * 1.15f, bx + bw * (float) v, ry - u * 0.25f, p);
                p.setColor(teal(230));
                c.drawText(String.format(Locale.US, "%5.1f", v * 100), bx + bw + u * 0.6f, ry, p);
            }
        }


        private String batteryText() {
            try {
                Intent i = getApplicationContext().registerReceiver(null,
                        new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i == null) return "BAT --%";
                int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                if (level < 0 || scale <= 0) return "BAT --%";
                int pct = Math.round(level * 100f / scale);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                return "BAT " + pct + "%" + (charging ? " CHG" : "");
            } catch (Exception e) { return "BAT --%"; }
        }

        private void firmament(Canvas c, float x, float y, float w, float h, double t, float u) {
            c.save(); c.clipRect(x, y, x + w, y + h);
            float cx = x + w / 2f, cy = y + h * 0.42f;
            float R = Math.min(w, h) * 0.62f;
            double rot = t * 0.7; // slow celestial rotation, degrees
            // dome rings
            p.setStyle(Paint.Style.STROKE);
            for (int i = 1; i <= 4; i++) {
                p.setColor(dim(55 + i * 22)); p.setStrokeWidth(Math.max(1f, u * 0.08f));
                c.drawCircle(cx, cy, R * i / 4f, p);
            }
            // stars rotating around Polaris
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < stars.length; i += 3) {
                double ang = Math.toRadians(stars[i] + rot);
                float rr = stars[i + 1] * R;
                float sx = cx + rr * (float) Math.cos(ang);
                float sy = cy + rr * (float) Math.sin(ang) * 0.82f;
                int a = 90 + (int) (120 * (0.5 + 0.5 * Math.sin(t * 2 + i)));
                p.setColor(Color.argb(a, 220, 245, 250));
                c.drawCircle(sx, sy, stars[i + 2] * u * 0.16f, p);
            }
            // constellations: normalized points around Polaris, rotating with field
            float[][][] cons = {
                {{-0.18f,-0.55f},{-0.34f,-0.62f},{-0.48f,-0.52f},{-0.62f,-0.58f},{-0.70f,-0.42f},{-0.56f,-0.34f},{-0.42f,-0.40f}}, // Ursa Major
                {{0.30f,-0.58f},{0.44f,-0.46f},{0.56f,-0.58f},{0.68f,-0.44f},{0.80f,-0.52f}}, // Cassiopeia W
                {{-0.55f,0.38f},{-0.40f,0.30f},{-0.28f,0.42f},{-0.16f,0.34f},{-0.22f,0.55f},{-0.42f,0.58f}} // Orion-ish
            };
            String[] names = {"URSA MAJOR", "CASSIOPEIA", "ORION"};
            double rr2 = Math.toRadians(rot);
            for (int k = 0; k < cons.length; k++) {
                p.setStyle(Paint.Style.STROKE); p.setColor(teal(190));
                p.setStrokeWidth(Math.max(1f, u * 0.12f)); path.reset();
                float lx = 0, ly = 0;
                for (int j = 0; j < cons[k].length; j++) {
                    float px0 = cons[k][j][0] * R, py0 = cons[k][j][1] * R * 0.82f;
                    float px = cx + (float) (px0 * Math.cos(rr2) - py0 * Math.sin(rr2));
                    float py = cy + (float) (px0 * Math.sin(rr2) + py0 * Math.cos(rr2));
                    if (j == 0) path.moveTo(px, py); else path.lineTo(px, py);
                    lx = px; ly = py;
                    p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(240, 235, 250, 250));
                    c.drawCircle(px, py, u * 0.28f, p);
                    p.setStyle(Paint.Style.STROKE); p.setColor(teal(190));
                }
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL); p.setColor(teal(210)); p.setTextSize(u * 1.25f);
                c.drawText(names[k], lx + u * 0.7f, ly, p);
            }
            // Polaris marker at rotation center
            p.setStyle(Paint.Style.FILL); p.setColor(orange(255));
            c.drawCircle(cx, cy, u * 0.5f, p);
            p.setStyle(Paint.Style.STROKE); p.setColor(orange(170));
            p.setStrokeWidth(Math.max(1f, u * 0.12f));
            float pr = u * (1.5f + 0.4f * (float) Math.sin(t * 2.4));
            c.drawCircle(cx, cy, pr, p);
            c.drawLine(cx - pr * 1.7f, cy, cx + pr * 1.7f, cy, p);
            c.drawLine(cx, cy - pr * 1.7f, cx, cy + pr * 1.7f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(245, 255, 190, 150));
            p.setTextSize(u * 1.5f);
            c.drawText("POLARIS * N", cx + u * 2.2f, cy - u * 1.2f, p);
            // ice-ring horizon arc
            p.setStyle(Paint.Style.STROKE); p.setColor(Color.argb(230, 190, 235, 245));
            p.setStrokeWidth(Math.max(2f, u * 0.35f));
            RectF arc = new RectF(x - w * 0.25f, y + h * 0.55f, x + w * 1.25f, y + h * 1.75f);
            c.drawArc(arc, 180, 180, false, p);
            p.setStrokeWidth(Math.max(1f, u * 0.12f)); p.setColor(teal(200));
            for (int i = 0; i <= 24; i++) {
                double ang = Math.toRadians(180 + i * 7.5);
                float ax = arc.centerX() + arc.width() / 2f * (float) Math.cos(ang);
                float ay = arc.centerY() + arc.height() / 2f * (float) Math.sin(ang);
                c.drawLine(ax, ay, ax, ay - u * (i % 6 == 0 ? 2.2f : 1.1f), p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(225, 200, 240, 248));
            p.setTextSize(u * 1.35f);
            String ice = "ICE RING // FIRMAMENT";
            c.drawText(ice, x + w / 2f - p.measureText(ice) / 2f, y + h - u * 1.2f, p);
            c.restore();
        }

        private void mainField(Canvas c, float x, float y, float w, float h, double t, float u) {
            int mode = ((int) (t / 24)) % 2; // 24s cycle: topo <-> firmament
            panel(c, x, y, w, h, mode == 0 ? "TOPO FIELD // ROUTE" : "FIRMAMENT // CONSTELLATIONS", u);
            if (mode == 0) contours(c, x + u, y + u * 3f, w - 2 * u, h - u * 4f, t, u);
            else firmament(c, x + u, y + u * 3f, w - 2 * u, h - u * 4f, t, u);
        }

        private void draw() {
            if (width == 0 || height == 0) return;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c == null) return;
                double t = (System.currentTimeMillis() - start) / 1000.0;
                float W = width, H = height;
                float u = Math.min(W, H) / 100f;
                float m = u * 2.2f;
                c.drawColor(Color.rgb(1, 6, 8));
                // faint scanlines
                p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(16, 25, 211, 218));
                for (float yy = 0; yy < H; yy += u * 1.1f) c.drawRect(0, yy, W, yy + 1, p);

                // header
                p.setColor(teal(255)); p.setTextSize(u * 3.4f);
                c.drawText("LIVE HUD", m, m + u * 3.2f, p);
                Date now = new Date();
                p.setTextSize(u * 3.0f); p.setColor(Color.argb(240, 220, 250, 250));
                String clock = clockFmt.format(now);
                c.drawText(clock, W - m - p.measureText(clock), m + u * 3.2f, p);
                p.setTextSize(u * 1.6f); p.setColor(dim(255));
                c.drawText(dateFmt.format(now) + "  //  DIRTY IRWIN MEDIA", m, m + u * 5.8f, p);
                String loc = "WINONA MN  //  " + batteryText();
                c.drawText(loc, W - m - p.measureText(loc), m + u * 5.8f, p);

                float top = m + u * 8f;
                boolean landscape = W > H;
                if (landscape) {
                    float mapW = W * 0.52f, mapH = H * 0.56f;
                    mainField(c, m, top, mapW, mapH, t, u);

                    float rx = m + mapW + m, rw = W - rx - m;
                    panel(c, rx, top, rw, mapH, "RADAR // SIM", u);
                    radar(c, rx + rw / 2, top + mapH / 2 + u, Math.min(rw, mapH) * 0.38f, t, u);

                    float by = top + mapH + m, bh = H - by - m;
                    panel(c, m, by, mapW * 0.62f, bh, "WAVEFORM // SIM", u);
                    waveform(c, m + u, by + u * 3.4f, mapW * 0.62f - 2 * u, bh - u * 4.4f, t, u, teal(235));
                    float sx = m + mapW * 0.62f + m * 0.6f;
                    panel(c, sx, by, mapW * 0.38f - m * 0.6f, bh, "SPECTRUM // SIM", u);
                    spectrum(c, sx + u, by + u * 3.4f, mapW * 0.38f - m * 0.6f - 2 * u, bh - u * 4.4f, t, u);
                    panel(c, rx, by, rw, bh, "TELEMETRY // SIM", u);
                    telemetry(c, rx + u, by + u * 5.6f, rw - 2 * u, t, u);
                } else {
                    float mapH = H * 0.40f;
                    mainField(c, m, top, W - 2 * m, mapH, t, u);

                    float y2 = top + mapH + m, h2 = H * 0.20f;
                    float half = (W - 3 * m) / 2f;
                    panel(c, m, y2, half, h2, "RADAR // SIM", u);
                    radar(c, m + half / 2, y2 + h2 / 2 + u, Math.min(half, h2) * 0.38f, t, u);
                    panel(c, 2 * m + half, y2, half, h2, "TELEMETRY // SIM", u);
                    telemetry(c, 2 * m + half + u, y2 + u * 5.6f, half - 2 * u, t, u);

                    float y3 = y2 + h2 + m, h3 = H - y3 - m;
                    panel(c, m, y3, half, h3, "WAVEFORM // SIM", u);
                    waveform(c, m + u, y3 + u * 3.4f, half - 2 * u, h3 - u * 4.4f, t, u, teal(235));
                    panel(c, 2 * m + half, y3, half, h3, "SPECTRUM // SIM", u);
                    spectrum(c, 2 * m + half + u, y3 + u * 3.4f, half - 2 * u, h3 - u * 4.4f, t, u);
                }
                p.setStyle(Paint.Style.FILL); p.setColor(Color.argb(215, 255, 150, 90));
                p.setTextSize(u * 1.45f);
                String tag = "IT'S ALWAYS WEDNESDAY IN FLETCHADELPHIA ;^)";
                c.drawText(tag, W / 2f - p.measureText(tag) / 2f, H - u * 0.7f, p);
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try { holder.unlockCanvasAndPost(c); } catch (Exception ignored) { }
                }
            }
        }
    }
}
