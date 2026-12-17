package ru.yoink.weatheralarm;

public class Sounds {
    public static int forCategory(WeatherClient.Category c) {
        switch (c) {
            case CLEAR:   return R.raw.birds;
            case CLOUDY:  return R.raw.clouds;
            case RAIN:    return R.raw.rain;
            case SNOW:    return R.raw.snow;
            case THUNDER: return R.raw.thunder;
            case FOG:     return R.raw.fog;
            default:      return R.raw.default_sound;
        }
    }
}