package ru.yoink.weatheralarm;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Один будильник. Только примитивы и строки — конвертеры не нужны. */
@Entity(tableName = "alarms")
public class Alarm {
    public static final int SOUND_WEATHER = 0;
    public static final int SOUND_FIXED = 1;

    public static final int DAYS_ALL = 0b1111111;     // Пн..Вс
    public static final int DAYS_WORK = 0b0011111;    // Пн..Пт
    public static final int DAYS_WEEKEND = 0b1100000; // Сб, Вс

    @PrimaryKey(autoGenerate = true)
    public long id;

    public int hour;               // 0..23
    public int minute;             // 0..59
    public int daysMask;           // бит 0 = Пн ... бит 6 = Вс; 0 = одноразовый
    @NonNull public String label = "";
    public int soundMode = SOUND_WEATHER;
    @NonNull public String fixedSound = "default_sound"; // имя в res/raw без расширения
    public boolean vibrate;        // флаг хранится уже сейчас; сама вибрация — шаг 2
    public int vibPattern;         // задел под шаг 2: 0 нарастающая, 1 импульсы, 2 ровная
    public boolean enabled;
    public long createdAt;

    public static String daysLabel(int mask) {
        if (mask == 0) return "Один раз";
        if (mask == DAYS_ALL) return "Ежедневно";
        if (mask == DAYS_WORK) return "Будни";
        if (mask == DAYS_WEEKEND) return "Выходные";
        String[] names = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((mask & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(names[i]);
            }
        }
        return sb.toString();
    }
}