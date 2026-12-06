package com.mafart.gallery;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class EditorActivity extends AppCompatActivity {
    static final String[] EMOJI = {
            "😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎", "🤩", "🥳",
            "😜", "🤪", "😇", "🥰", "😏", "😢", "😭", "😡", "🤯", "😱",
            "🤔", "🙄", "😴", "🤗", "🥺", "❤️", "💔", "🔥", "⭐", "✨",
            "🎉", "🎈", "🌈", "☀️", "🌙", "⚡", "🌸", "🍕", "🍔", "🍦",
            "🐱", "🐶", "🦄", "👍", "👏", "🙏", "💪", "👑", "💎", "🚀"};
    static final int[] PALETTE = {0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA,
            0xFFD81B60, 0xFF000000, 0xFFFFFFFF, 0xFF795548, 0xFF00ACC1, 0xFF9E9E9E};

    private DrawView dv;
    private final TextView[] brushBtns = new TextView[3];
    private TextView stickerBtn;
    private Uri uri;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        uri = getIntent().getData();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF202124);
        root.setFitsSystemWindows(true);

        // верхняя панель
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = U.button(this, "✕");
        close.setTextColor(Color.WHITE);
        close.setTextSize(18);
        close.setOnClickListener(v -> onBackPressed());
        TextView ttl = U.text(this, "Изменить", 18, Color.WHITE, true);
        TextView undo = U.button(this, "↩ Отменить");
        undo.setTextColor(Color.WHITE);
        undo.setOnClickListener(v -> dv.undo());
        TextView save = U.button(this, "Сохранить");
        save.setOnClickListener(v -> save());
        top.addView(close);
        top.addView(ttl, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(undo);
        top.addView(save);
        root.addView(top);

        dv = new DrawView(this);
        root.addView(dv, new LinearLayout.LayoutParams(-1, 0, 1));

        // нижняя панель
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(U.dp(this, 8), U.dp(this, 6), U.dp(this, 8), U.dp(this, 8));

        LinearLayout brushes = new LinearLayout(this);
        String[] bn = {"Фломастер", "Кисточка", "Карандаш"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = U.text(this, bn[i], 14, Color.WHITE, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, U.dp(this, 10), 0, U.dp(this, 10));
            t.setOnClickListener(v -> {
                dv.brush = idx;
                dv.stickerMode = false;
                dv.invalidate();
                refresh();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(U.dp(this, 3), 0, U.dp(this, 3), 0);
            brushes.addView(t, lp);
            brushBtns[i] = t;
        }
        panel.addView(brushes);

        SeekBar sb = new SeekBar(this);
        sb.setMax(58);
        sb.setProgress(10);
        dv.size = 12;
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) { dv.size = p + 2; }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) { }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = U.dp(this, 6);
        panel.addView(sb, sp);

        LinearLayout actions = new LinearLayout(this);
        TextView colorBtn = U.text(this, "🎨 Цвет кисти", 14, Color.WHITE, true);
        colorBtn.setGravity(Gravity.CENTER);
        colorBtn.setPadding(0, U.dp(this, 10), 0, U.dp(this, 10));
        colorBtn.setOnClickListener(v -> pickColor());
        stickerBtn = U.text(this, "😀 Смайлики", 14, Color.WHITE, true);
        stickerBtn.setGravity(Gravity.CENTER);
        stickerBtn.setPadding(0, U.dp(this, 10), 0, U.dp(this, 10));
        stickerBtn.setOnClickListener(v -> pickEmoji());
        actions.addView(colorBtn, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(stickerBtn, new LinearLayout.LayoutParams(0, -2, 1));
        panel.addView(actions);
        root.addView(panel);
        setContentView(root);
        refresh();

        new Thread(() -> {
            Bitmap bmp = loadBitmap(uri);
            runOnUiThread(() -> {
                if (bmp == null) {
                    Toast.makeText(this, "Не удалось открыть фото", Toast.LENGTH_SHORT).show();
                    finish();
                } else dv.setBitmap(bmp);
            });
        }).start();
    }

    private void refresh() {
        for (int i = 0; i < 3; i++) {
            boolean on = !dv.stickerMode && dv.brush == i;
            brushBtns[i].setBackground(U.roundBg(this, on ? U.BLUE : 0xFF3C4043, 18));
        }
        stickerBtn.setBackground(U.roundBg(this, dv.stickerMode ? U.BLUE : Color.TRANSPARENT, 18));
    }

    @Override
    public void onBackPressed() {
        if (dv != null && dv.hasEdits()) {
            new AlertDialog.Builder(this).setTitle("Выйти без сохранения?")
                    .setPositiveButton("Выйти", (d, w) -> finish())
                    .setNegativeButton("Остаться", null).show();
        } else finish();
    }

    // ---------- цвет ----------
    private void pickColor() {
        final int[] rgb = {Color.red(dv.color), Color.green(dv.color), Color.blue(dv.color)};
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(U.dp(this, 20), U.dp(this, 12), U.dp(this, 20), 0);
        final View sw = new View(this);
        l.addView(sw, new LinearLayout.LayoutParams(-1, U.dp(this, 40)));
        final SeekBar[] bars = new SeekBar[3];
        final Runnable upd = () -> sw.setBackground(U.roundBg(this, Color.rgb(rgb[0], rgb[1], rgb[2]), 10));
        String[] nm = {"Красный", "Зелёный", "Синий"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView t = U.text(this, nm[i], 12, U.GREY, false);
            SeekBar s = new SeekBar(this);
            s.setMax(255);
            s.setProgress(rgb[i]);
            s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int p, boolean u) {
                    rgb[k] = p;
                    upd.run();
                }

                @Override
                public void onStartTrackingTouch(SeekBar sb) { }

                @Override
                public void onStopTrackingTouch(SeekBar sb) { }
            });
            bars[i] = s;
            l.addView(t);
            l.addView(s);
        }
        LinearLayout pal = new LinearLayout(this);
        pal.setPadding(0, U.dp(this, 10), 0, 0);
        for (int c : PALETTE) {
            View v = new View(this);
            v.setBackground(U.roundBg(this, c, 14));
            v.setOnClickListener(x -> {
                rgb[0] = Color.red(c);
                rgb[1] = Color.green(c);
                rgb[2] = Color.blue(c);
                for (int i = 0; i < 3; i++) bars[i].setProgress(rgb[i]);
                upd.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, U.dp(this, 28), 1);
            lp.setMargins(2, 0, 2, 0);
            pal.addView(v, lp);
        }
        l.addView(pal);
        upd.run();
        new AlertDialog.Builder(this).setTitle("Цвет кисти").setView(l)
                .setPositiveButton("Готово", (d, w) -> {
                    dv.color = Color.rgb(rgb[0], rgb[1], rgb[2]);
                    if (dv.stickerMode) {
                        dv.stickerMode = false;
                        dv.invalidate();
                        refresh();
                    }
                })
                .setNegativeButton("Отмена", null).show();
    }

    // ---------- смайлики ----------
    private void pickEmoji() {
        final Context ctx = this;
        GridView gv = new GridView(this);
        gv.setNumColumns(5);
        gv.setAdapter(new ArrayAdapter<String>(this, 0, EMOJI) {
            @Override
            public View getView(int p, View v, ViewGroup g) {
                TextView t = new TextView(ctx);
                t.setText(getItem(p));
                t.setTextSize(30);
                t.setGravity(Gravity.CENTER);
                t.setPadding(0, U.dp(ctx, 8), 0, U.dp(ctx, 8));
                return t;
            }
        });
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Выберите смайлик").setView(gv)
                .setNegativeButton("Закрыть", null).create();
        gv.setOnItemClickListener((parent, view, pos, id) -> {
            dv.addSticker(EMOJI[pos]);
            refresh();
            dlg.dismiss();
            Toast.makeText(this, "Перетащите и сведите пальцы, чтобы изменить размер", Toast.LENGTH_LONG).show();
        });
        dlg.show();
    }

    // ---------- загрузка / сохранение ----------
    private Bitmap loadBitmap(Uri u) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            int max = Math.max(o.outWidth, o.outHeight), s = 1;
            while (max / s > 2400) s *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = s;
            Bitmap bmp;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                bmp = BitmapFactory.decodeStream(in, null, o);
            }
            if (bmp == null) return null;
            int rot = 0;
            try (InputStream in = getContentResolver().openInputStream(u)) {
                int ori = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (ori == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
            } catch (Exception ignored) {
            }
            if (rot != 0) {
                Matrix mx = new Matrix();
                mx.postRotate(rot);
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), mx, true);
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private void save() {
        Toast.makeText(this, "Сохранение…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean ok = false;
            try {
                Bitmap out = dv.render();
                String name = "Mafart_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                if (Build.VERSION.SDK_INT >= 29) {
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MafartGallery");
                    v.put(MediaStore.Images.Media.IS_PENDING, 1);
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "MafartGallery");
                    dir.mkdirs();
                    v.put(MediaStore.Images.Media.DATA, new File(dir, name).getAbsolutePath());
                }
                Uri dst = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                try (OutputStream os = getContentResolver().openOutputStream(dst)) {
                    out.compress(Bitmap.CompressFormat.JPEG, 95, os);
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues f = new ContentValues();
                    f.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(dst, f, null, null);
                }
                ok = true;
            } catch (Exception ignored) {
            }
            final boolean res = ok;
            runOnUiThread(() -> {
                Toast.makeText(this, res ? "Сохранено как новая копия" : "Не удалось сохранить", Toast.LENGTH_LONG).show();
                if (res) finish();
            });
        }).start();
    }
}
