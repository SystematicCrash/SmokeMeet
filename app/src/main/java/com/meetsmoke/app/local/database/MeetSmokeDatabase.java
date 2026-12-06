package com.meetsmoke.app.local.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.meetsmoke.app.local.calls.CallSessionDao;
import com.meetsmoke.app.local.calls.CallSessionEntity;
import com.meetsmoke.app.local.users.UserDao;
import com.meetsmoke.app.local.users.UserEntity;

/**
 * Local Room database storing cached users and complete call history.
 */
@Database(
        entities = {UserEntity.class, CallSessionEntity.class},
        version = 1,
        exportSchema = true
)
@TypeConverters(RoomTypeConverters.class)
public abstract class MeetSmokeDatabase extends RoomDatabase {

    public static final String DATABASE_NAME = "meetsmoke.db";

    public abstract UserDao userDao();

    public abstract CallSessionDao callSessionDao();
}
