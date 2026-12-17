package ru.yoink.weatheralarm;

import android.content.Context;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public class WeatherClient {

    public enum Category { CLEAR, CLOUDY, RAIN, SNOW, THUNDER, FOG, DEFAULT }

    public static class Weather {
        public Category category = Category.DEFAULT;
        public double temp = Double.NaN;
        public boolean live;
    }

    public static Category fromWmo(int code) {
        if (code == 0 || code == 1) return Category.CLEAR;
        if (code == 2 || code == 3) return Category.CLOUDY;
        if (code == 45 || code == 48) return Category.FOG;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return Category.RAIN;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return Category.SNOW;
        if (code >= 95) return Category.THUNDER;
        return Category.DEFAULT;
    }

    public static String label(Category c) {
        switch (c) {
            case CLEAR: return "Ясно";
            case CLOUDY: return "Облачно";
            case RAIN: return "Дождь";
            case SNOW: return "Снег";
            case THUNDER: return "Гроза";
            case FOG: return "Туман";
            default: return "Погода недоступна";
        }
    }

    /** Погода + температура, с кэшем и фолбэком. Не из main-потока. */
    public static Weather currentWeather(Context c) {
        Weather out = new Weather();
        double lat = Prefs.getDouble(c, "lat", 0), lon = Prefs.getDouble(c, "lon", 0);
        if (lat != 0 || lon != 0) {
            try {
                String body = httpGet("https://api.open-meteo.com/v1/forecast?latitude=" + lat
                        + "&longitude=" + lon + "&current=weather_code,temperature_2m&timezone=auto");
                JSONObject cur = new JSONObject(body).getJSONObject("current");
                out.category = fromWmo(cur.getInt("weather_code"));
                out.temp = cur.getDouble("temperature_2m");
                out.live = true;
                Prefs.putString(c, "last_category", out.category.name());
                Prefs.putDouble(c, "last_temp", out.temp);
                return out;
            } catch (Exception ignored) { }
        }
        try { out.category = Category.valueOf(Prefs.getString(c, "last_category", "DEFAULT")); }
        catch (Exception e) { out.category = Category.DEFAULT; }
        out.temp = Prefs.getDouble(c, "last_temp", Double.NaN);
        return out;
    }

    public static Category currentWithFallback(Context c) {
        return currentWeather(c).category;
    }

    /** Город -> координаты. Null, если не найден. Не из main-потока. */
    public static double[] geocode(String city) {
        try {
            String body = httpGet("https://geocoding-api.open-meteo.com/v1/search?name="
                    + URLEncoder.encode(city, "UTF-8") + "&count=1&language=ru&format=json");
            JSONObject r = new JSONObject(body).getJSONArray("results").getJSONObject(0);
            return new double[]{r.getDouble("latitude"), r.getDouble("longitude")};
        } catch (Exception e) { return null; }
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } finally { conn.disconnect(); }
    }
}