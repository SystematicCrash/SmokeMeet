package com.smokemeet.app.data.local.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.smokemeet.app.data.local.calls.CallSessionDao;
import com.smokemeet.app.data.local.calls.CallSessionEntity;
import com.smokemeet.app.data.local.users.UserDao;
import com.smokemeet.app.data.local.users.UserEntity;

/**
 * Local Room database storing cached users and complete call history.
 */
@Database(
        entities = {UserEntity.class, CallSessionEntity.class},
        version = 1,
        exportSchema = true
)
@TypeConverters(RoomTypeConverters.class)
public abstract class SmokeMeetDatabase extends RoomDatabase {

    public static final String DATABASE_NAME = "smokemeet.db";

    public abstract UserDao userDao();

    public abstract CallSessionDao callSessionDao();
}
