package com.mafart.gallery;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Окончательное удаление файлов с устройства.
 * Android сам показывает системное окно подтверждения (это то самое «ещё одно разрешение»).
 */
public class Deleter {
    public static final int REQ = 4242;
    private static List<Media> pending = new ArrayList<>();

    public static void confirmAndStart(Activity a, List<Media> items) {
        if (items.isEmpty()) return;
        new AlertDialog.Builder(a)
                .setTitle("Удалить навсегда?")
                .setMessage("Файлов: " + items.size() + ". Они будут удалены с устройства без возможности восстановления. "
                        + "Android попросит дополнительное разрешение на удаление — подтвердите его.")
                .setPositiveButton("Удалить", (d, w) -> start(a, items))
                .setNegativeButton("Отмена", null).show();
    }

    private static void start(Activity a, List<Media> items) {
        pending = new ArrayList<>(items);
        if (Build.VERSION.SDK_INT >= 30) {
            List<Uri> uris = new ArrayList<>();
            for (Media m : items) uris.add(m.uri);
            try {
                PendingIntent pi = MediaStore.createDeleteRequest(a.getContentResolver(), uris);
                a.startIntentSenderForResult(pi.getIntentSender(), REQ, null, 0, 0, 0);
            } catch (Exception e) {
                Toast.makeText(a, "Не удалось запросить удаление", Toast.LENGTH_LONG).show();
            }
        } else {
            continueDelete(a);
        }
    }

    private static void continueDelete(Activity a) {
        Iterator<Media> it = pending.iterator();
        while (it.hasNext()) {
            Media m = it.next();
            try {
                a.getContentResolver().delete(m.uri, null, null);
                Db.get(a).removeFromTrash(Collections.singleton(m.id));
                it.remove();
            } catch (SecurityException e) {
                if (Build.VERSION.SDK_INT >= 29 && e instanceof RecoverableSecurityException) {
                    try {
                        a.startIntentSenderForResult(((RecoverableSecurityException) e).getUserAction()
                                .getActionIntent().getIntentSender(), REQ, null, 0, 0, 0);
                    } catch (Exception ex) {
                        pending.clear();
                    }
                    return;
                }
                it.remove();
            }
        }
    }

    /** Вызывать из onActivityResult. Возвращает true, если результат наш. */
    public static boolean onResult(Activity a, int req, int res) {
        if (req != REQ) return false;
        if (res == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT >= 30) {
                List<Long> ids = new ArrayList<>();
                for (Media m : pending) ids.add(m.id);
                Db.get(a).removeFromTrash(ids);
                pending.clear();
            } else {
                continueDelete(a);
            }
        } else {
            pending.clear();
        }
        return true;
    }
}
