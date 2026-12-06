package com.mafart.gallery;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.io.File;

public class SettingsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundColor(Color.WHITE);
        l.setPadding(U.dp(this, 20), U.dp(this, 16), U.dp(this, 20), U.dp(this, 16));

        TextView back = U.button(this, "←  Настройки");
        back.setTextColor(U.TEXT);
        back.setTextSize(20);
        back.setPadding(0, U.dp(this, 8), 0, U.dp(this, 16));
        back.setOnClickListener(v -> finish());
        l.addView(back);

        l.addView(row("Очистить кэш", "Удалит временные миниатюры. Фото и видео не затрагиваются.", v -> clearCache()));
        l.addView(row("Очистить данные приложения",
                "Удалит альбомы и сбросит корзину (файлы из корзины вернутся в «Фото»). Сами фото и видео останутся на устройстве.",
                v -> new AlertDialog.Builder(this).setTitle("Очистить данные?")
                        .setMessage("Альбомы будут удалены, содержимое корзины вернётся в галерею.")
                        .setPositiveButton("Очистить", (d, w) -> clearData())
                        .setNegativeButton("Отмена", null).show()));
        l.addView(row("Настройки приложения в Android",
                "Разрешения, хранилище, экранное время (Digital Wellbeing) — как у любого приложения.",
                v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        TextView about = U.text(this, "Mafart Gallery", 13, U.GREY, false);
        about.setPadding(0, U.dp(this, 24), 0, 0);
        l.addView(about);
        setContentView(l);
    }

    private LinearLayout row(String title, String sub, android.view.View.OnClickListener c) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, U.dp(this, 12), 0, U.dp(this, 12));
        TextView t = U.text(this, title, 16, U.TEXT, true);
        TextView s = U.text(this, sub, 13, U.GREY, false);
        r.addView(t);
        r.addView(s);
        r.setOnClickListener(c);
        return r;
    }

    private void clearCache() {
        Glide.get(this).clearMemory();
        new Thread(() -> {
            Glide.get(getApplicationContext()).clearDiskCache();
            delete(getCacheDir());
            runOnUiThread(() -> Toast.makeText(this, "Кэш очищен", Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void delete(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) {
            if (k.isDirectory()) delete(k);
            k.delete();
        }
    }

    private void clearData() {
        Db.get(this).clearAll();
        getSharedPreferences("mafart", MODE_PRIVATE).edit().clear().apply();
        Toast.makeText(this, "Данные очищены", Toast.LENGTH_SHORT).show();
    }
}
