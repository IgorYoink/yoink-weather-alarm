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

    public static int byName(String name) {
        if (name == null) return R.raw.default_sound;
        switch (name) {
            case "birds":   return R.raw.birds;
            case "clouds":  return R.raw.clouds;
            case "rain":    return R.raw.rain;
            case "snow":    return R.raw.snow;
            case "thunder": return R.raw.thunder;
            case "fog":     return R.raw.fog;
            default:        return R.raw.default_sound;
        }
    }

    public static String labelForName(String name) {
        if (name == null) return "Обычный";
        switch (name) {
            case "birds":   return "Птицы";
            case "clouds":  return "Облака";
            case "rain":    return "Дождь";
            case "snow":    return "Снег";
            case "thunder": return "Гроза";
            case "fog":     return "Туман";
            default:        return "Обычный";
        }
    }
}