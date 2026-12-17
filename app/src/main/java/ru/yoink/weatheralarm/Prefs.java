package ru.yoink.weatheralarm;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("weather_alarm", Context.MODE_PRIVATE);
    }
    public static boolean has(Context c, String k) { return sp(c).contains(k); }
    public static void putInt(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }
    public static int getInt(Context c, String k, int d) { return sp(c).getInt(k, d); }
    public static void putLong(Context c, String k, long v) { sp(c).edit().putLong(k, v).apply(); }
    public static long getLong(Context c, String k, long d) { return sp(c).getLong(k, d); }
    public static void putString(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }
    public static String getString(Context c, String k, String d) { return sp(c).getString(k, d); }
    public static void putBoolean(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    public static boolean getBoolean(Context c, String k, boolean d) { return sp(c).getBoolean(k, d); }
    public static void putDouble(Context c, String k, double v) { sp(c).edit().putLong(k, Double.doubleToRawLongBits(v)).apply(); }
    public static double getDouble(Context c, String k, double d) {
        return sp(c).contains(k) ? Double.longBitsToDouble(sp(c).getLong(k, 0)) : d;
    }
}