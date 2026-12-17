package ru.yoink.weatheralarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

public class WeatherSceneView extends View {

    private WeatherClient.Category category = WeatherClient.Category.DEFAULT;
    private float intensity = 1f;

    private final Paint bg = new Paint();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int w, h;
    private float dp;
    private LinearGradient bgGrad, fogBand;
    private RadialGradient glow, cloud;

    private static final int MAX = 90;
    private final float[] nx = new float[MAX], ny = new float[MAX],
            sp = new float[MAX], sz = new float[MAX], ph = new float[MAX];
    private int count;
    private final float[] cx = new float[5], cy = new float[5], cr = new float[5], cs = new float[5];

    private final long t0 = SystemClock.uptimeMillis();
    private float flash;
    private long nextFlash;
    private boolean animate = true;
    private final Random rnd = new Random();

    public WeatherSceneView(Context c) { super(c); init(); }
    public WeatherSceneView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        dp = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        try {
            animate = Settings.Global.getFloat(getContext().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
        } catch (Exception ignored) { }
    }

    public void setCategory(WeatherClient.Category c) {
        if (c == category) return;
        category = c;
        flash = 0;
        rebuild();
        invalidate();
    }

    public void setIntensity(float v) {
        intensity = Math.max(0.15f, Math.min(1f, v));
        rebuild();
        invalidate();
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        w = nw; h = nh;
        rebuild();
    }

    private void rebuild() {
        if (w == 0 || h == 0) return;
        bgGrad = new LinearGradient(0, 0, 0, h, colors(),
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        bg.setShader(bgGrad);
        glow = new RadialGradient(0, 0, Math.max(w, h) * 0.55f,
                new int[]{0x66FFD36B, 0x00FFD36B}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        cloud = new RadialGradient(0, 0, 120 * dp,
                new int[]{0x2EFFFFFF, 0x00FFFFFF}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        fogBand = new LinearGradient(0, 0, w, 0,
                new int[]{0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);

        rnd.setSeed(category.ordinal() * 7919L + 13);
        count = Math.round(MAX * (0.35f + 0.65f * intensity));
        for (int i = 0; i < MAX; i++) {
            nx[i] = rnd.nextFloat(); ny[i] = rnd.nextFloat();
            sp[i] = 0.5f + rnd.nextFloat(); sz[i] = 0.5f + rnd.nextFloat();
            ph[i] = rnd.nextFloat() * 6.283f;
        }
        for (int i = 0; i < 5; i++) {
            cx[i] = rnd.nextFloat() * w;
            cy[i] = h * (0.12f + rnd.nextFloat() * 0.4f);
            cr[i] = (70 + rnd.nextFloat() * 90) * dp;
            cs[i] = (4 + rnd.nextFloat() * 9) * dp;
        }
        nextFlash = SystemClock.uptimeMillis() + 2500 + rnd.nextInt(4000);
    }

    private int[] colors() {
        switch (category) {
            case CLEAR:   return new int[]{0xFF1B2A6B, 0xFF7A4E9E, 0xFFFF9E5E};
            case CLOUDY:  return new int[]{0xFF10173A, 0xFF27325C, 0xFF46527A};
            case RAIN:    return new int[]{0xFF081128, 0xFF12294E, 0xFF1D4066};
            case SNOW:    return new int[]{0xFF131C40, 0xFF31446F, 0xFF5D729C};
            case THUNDER: return new int[]{0xFF0A0820, 0xFF251545, 0xFF43206B};
            case FOG:     return new int[]{0xFF121828, 0xFF2C3850, 0xFF54627C};
            default:      return new int[]{0xFF070B1E, 0xFF141B3C, 0xFF232A52};
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        if (w == 0 || h == 0) return;
        float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        canvas.drawRect(0, 0, w, h, bg);
        switch (category) {
            case CLEAR:   sun(canvas, t); motes(canvas, t); break;
            case CLOUDY:  stars(canvas, t, 0.4f); clouds(canvas, t); break;
            case RAIN:    clouds(canvas, t); rain(canvas, t, 0xFF8FD8FF); break;
            case SNOW:    stars(canvas, t, 0.3f); snow(canvas, t); break;
            case THUNDER: rain(canvas, t, 0xFFC9A6FF); lightning(canvas); break;
            case FOG:     stars(canvas, t, 0.25f); fog(canvas, t); break;
            default:      stars(canvas, t, 1f); break;
        }
        if (animate && isShown()) postInvalidateOnAnimation();
    }

    private void sun(Canvas c, float t) {
        float sx = w * 0.72f, sy = h * 0.26f, r = 34 * dp;
        c.save(); c.translate(sx, sy);
        p.setShader(glow); p.setAlpha((int) (200 * intensity));
        c.drawCircle(0, 0, Math.max(w, h) * 0.55f, p);
        p.setShader(null);
        stroke.setColor(0xFFFFD36B);
        stroke.setAlpha((int) (90 * intensity));
        stroke.setStrokeWidth(2.5f * dp);
        c.save(); c.rotate(t * 6f);
        for (int k = 0; k < 12; k++) {
            c.rotate(30f);
            c.drawLine(0, r * 1.4f, 0, r * (1.75f + 0.12f * (float) Math.sin(t * 2 + k)), stroke);
        }
        c.restore();
        p.setColor(0xFFFFD36B); p.setAlpha((int) (235 * intensity));
        c.drawCircle(0, 0, r, p);
        p.setColor(0xFFFFF3C4); p.setAlpha((int) (120 * intensity));
        c.drawCircle(-r * 0.25f, -r * 0.25f, r * 0.55f, p);
        c.restore();
        p.setAlpha(255); stroke.setAlpha(255);
    }

    private void stars(Canvas c, float t, float k) {
        p.setShader(null); p.setColor(0xFFFFFFFF);
        for (int i = 0; i < count; i++) {
            float a = (0.25f + 0.75f * Math.abs((float) Math.sin(t * 0.6f + ph[i]))) * k * intensity;
            p.setAlpha((int) (a * 200));
            c.drawCircle(nx[i] * w, ny[i] * h * 0.7f, sz[i] * 1.6f * dp, p);
        }
        p.setAlpha(255);
    }

    private void motes(Canvas c, float t) {
        p.setShader(null); p.setColor(0xFFFFD36B);
        for (int i = 0; i < count; i++) {
            float y = ((ny[i] * h - t * sp[i] * 8 * dp) % h + h) % h;
            float x = nx[i] * w + (float) Math.sin(t * 0.5f + ph[i]) * 10 * dp;
            p.setAlpha((int) (110 * intensity * (0.4f + 0.6f * Math.abs((float) Math.sin(t + ph[i])))));
            c.drawCircle(x, y, sz[i] * 2 * dp, p);
        }
        p.setAlpha(255);
    }

    private void clouds(Canvas c, float t) {
        p.setShader(cloud); p.setAlpha((int) (255 * intensity));
        for (int i = 0; i < 5; i++) {
            float span = w + cr[i] * 2;
            float x = ((cx[i] + t * cs[i]) % span) - cr[i];
            c.save(); c.translate(x, cy[i]);
            float s = cr[i] / (120 * dp);
            c.scale(s, s);
            c.drawCircle(0, 0, 120 * dp, p);
            c.restore();
        }
        p.setShader(null); p.setAlpha(255);
    }

    private void rain(Canvas c, float t, int color) {
        stroke.setColor(color);
        stroke.setStrokeWidth(1.8f * dp);
        stroke.setAlpha((int) (150 * intensity));
        for (int i = 0; i < count; i++) {
            float len = (14 + sz[i] * 14) * dp;
            float speed = (260 + sp[i] * 260) * dp;
            float y = ((ny[i] * h + t * speed) % (h + len)) - len;
            float x = nx[i] * w;
            c.drawLine(x, y, x - len * 0.18f, y + len, stroke);
        }
        stroke.setAlpha(255);
    }

    private void snow(Canvas c, float t) {
        p.setShader(null); p.setColor(0xFFFFFFFF);
        for (int i = 0; i < count; i++) {
            float speed = (26 + sp[i] * 40) * dp;
            float y = ((ny[i] * h + t * speed) % (h + 8 * dp)) - 4 * dp;
            float x = nx[i] * w + (float) Math.sin(t * 0.9f + ph[i]) * 14 * dp;
            p.setAlpha((int) ((120 + 110 * sz[i]) * intensity));
            c.drawCircle(x, y, (1.2f + sz[i] * 2.2f) * dp, p);
        }
        p.setAlpha(255);
    }

    private void fog(Canvas c, float t) {
        p.setShader(fogBand);
        for (int i = 0; i < 4; i++) {
            float y = h * (0.3f + i * 0.17f);
            float off = (float) Math.sin(t * 0.07f + i * 1.7f) * w * 0.15f;
            p.setAlpha((int) ((60 + i * 25) * intensity));
            c.drawRoundRect(-w * 0.2f + off, y, w * 1.2f + off, y + 34 * dp, 17 * dp, 17 * dp, p);
        }
        p.setShader(null); p.setAlpha(255);
    }

    private void lightning(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (now >= nextFlash) {
            flash = 0.85f;
            nextFlash = now + 3500 + rnd.nextInt(5000);
        }
        if (flash > 0.02f) {
            p.setShader(null); p.setColor(0xFFFFFFFF);
            p.setAlpha((int) (flash * 200 * intensity));
            c.drawRect(0, 0, w, h, p);
            p.setAlpha(255);
            flash *= 0.86f;
        }
    }
}