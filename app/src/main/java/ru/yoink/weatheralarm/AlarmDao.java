package ru.yoink.weatheralarm;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

/** Все методы синхронные — вызывать только на AppDb.IO. */
@Dao
public interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour, minute, id")
    List<Alarm> getAll();

    @Query("SELECT * FROM alarms WHERE id = :id")
    Alarm getById(long id);

    @Insert
    long insert(Alarm a);

    @Update
    void update(Alarm a);

    @Delete
    void delete(Alarm a);

    @Query("UPDATE alarms SET enabled = :enabled WHERE id = :id")
    void setEnabled(long id, boolean enabled);

    @Query("SELECT COUNT(*) FROM alarms")
    int count();
}