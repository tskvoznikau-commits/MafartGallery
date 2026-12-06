package com.mafart.gallery;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Альбомы и корзина хранятся в приложении; сами файлы остаются в MediaStore. */
public class Db extends SQLiteOpenHelper {
    public static final long ALL = -1, PHOTOS = -2, VIDEOS = -3;

    public static class Album {
        public long id;
        public String name;
    }

    private static Db inst;

    public static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    private Db(Context c) { super(c, "mafart.db", null, 1); }

    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE albums(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)");
        d.execSQL("CREATE TABLE album_items(album_id INTEGER, media_id INTEGER, PRIMARY KEY(album_id, media_id))");
        d.execSQL("CREATE TABLE trash(media_id INTEGER PRIMARY KEY, deleted_at INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int o, int n) { }

    public synchronized long createAlbum(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        return getWritableDatabase().insert("albums", null, v);
    }

    public synchronized void renameAlbum(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        getWritableDatabase().update("albums", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void deleteAlbum(long id) {
        SQLiteDatabase d = getWritableDatabase();
        d.delete("albums", "id=?", new String[]{String.valueOf(id)});
        d.delete("album_items", "album_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized List<Album> albums() {
        List<Album> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("albums", null, null, null, null, null, "id")) {
            while (c.moveToNext()) {
                Album a = new Album();
                a.id = c.getLong(0);
                a.name = c.getString(1);
                out.add(a);
            }
        }
        return out;
    }

    public synchronized void addToAlbum(long album, Collection<Long> ids) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (long id : ids)
                d.execSQL("INSERT OR IGNORE INTO album_items(album_id, media_id) VALUES(?,?)", new Object[]{album, id});
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public synchronized void removeFromAlbum(long album, Collection<Long> ids) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (long id : ids)
                d.execSQL("DELETE FROM album_items WHERE album_id=? AND media_id=?", new Object[]{album, id});
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public synchronized Set<Long> albumIds(long album) {
        Set<Long> s = new HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT media_id FROM album_items WHERE album_id=?",
                new String[]{String.valueOf(album)})) {
            while (c.moveToNext()) s.add(c.getLong(0));
        }
        return s;
    }

    public synchronized Set<Long> trashIds() {
        Set<Long> s = new HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT media_id FROM trash", null)) {
            while (c.moveToNext()) s.add(c.getLong(0));
        }
        return s;
    }

    public synchronized void moveToTrash(Collection<Long> ids) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (long id : ids)
                d.execSQL("INSERT OR REPLACE INTO trash(media_id, deleted_at) VALUES(?,?)",
                        new Object[]{id, System.currentTimeMillis()});
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public synchronized void removeFromTrash(Collection<Long> ids) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (long id : ids) d.execSQL("DELETE FROM trash WHERE media_id=?", new Object[]{id});
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public synchronized void clearAll() {
        SQLiteDatabase d = getWritableDatabase();
        d.delete("albums", null, null);
        d.delete("album_items", null, null);
        d.delete("trash", null, null);
    }
}
