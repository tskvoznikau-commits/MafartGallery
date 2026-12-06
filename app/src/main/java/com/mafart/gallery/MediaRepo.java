package com.mafart.gallery;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MediaRepo {

    /** Все фото и видео устройства (включая снятые другими приложениями), новые сверху. */
    public static List<Media> loadAll(Context c) {
        List<Media> out = new ArrayList<>();
        query(c, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, out);
        query(c, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, out);
        Collections.sort(out, (a, b) -> Long.compare(b.date, a.date));
        return out;
    }

    private static void query(Context c, Uri base, boolean video, List<Media> out) {
        String[] proj = video
                ? new String[]{MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATE_TAKEN, MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.DURATION}
                : new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED};
        try (Cursor cur = c.getContentResolver().query(base, proj, null, null, null)) {
            if (cur == null) return;
            while (cur.moveToNext()) {
                Media m = new Media();
                m.id = cur.getLong(0);
                m.name = cur.getString(1);
                long taken = cur.getLong(2);
                m.date = taken > 0 ? taken : cur.getLong(3) * 1000L;
                m.video = video;
                m.duration = video ? cur.getLong(4) : 0;
                m.uri = ContentUris.withAppendedId(base, m.id);
                out.add(m);
            }
        } catch (SecurityException ignored) {
        }
    }
}
