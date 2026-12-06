package com.mafart.gallery;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final int RC_CAM = 1, RC_MEDIA = 2, RC_CAM_LAUNCH = 4, REQ_SHOT = 3;

    private SharedPreferences prefs;
    private String state = "";
    private boolean mediaDenied;
    private Uri pendingShot;
    private int tab = 0;
    private TextView[] labels = new TextView[3];
    private View[] lines = new View[3];

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs == null) prefs = getSharedPreferences("mafart", MODE_PRIVATE);
        route();
    }

    // ---------- два разрешения ----------
    private boolean hasCamera() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean granted(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasMedia() {
        if (Build.VERSION.SDK_INT >= 33)
            return granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VIDEO)
                    || (Build.VERSION.SDK_INT >= 34 && granted("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"));
        return granted(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private String[] mediaPerms() {
        if (Build.VERSION.SDK_INT >= 34)
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO,
                    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
        if (Build.VERSION.SDK_INT >= 33)
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO};
        if (Build.VERSION.SDK_INT >= 29) return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE};
    }

    private void route() {
        if (!prefs.getBoolean("askedCam", false) && !hasCamera()) {
            if (!state.equals("cam")) showStep(1);
        } else if (!hasMedia()) {
            String s = mediaDenied ? "media-denied" : "media";
            if (!state.equals(s)) showStep(2);
        } else if (!state.equals("main")) {
            showMain();
        }
    }

    private void showStep(int step) {
        state = step == 1 ? "cam" : mediaDenied ? "media-denied" : "media";
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(Color.WHITE);
        l.setPadding(U.dp(this, 32), U.dp(this, 32), U.dp(this, 32), U.dp(this, 32));
        TextView icon = U.text(this, step == 1 ? "📷" : "🖼", 64, U.TEXT, false);
        icon.setGravity(Gravity.CENTER);
        TextView stepTv = U.text(this, "Шаг " + step + " из 2", 13, U.GREY, false);
        stepTv.setGravity(Gravity.CENTER);
        stepTv.setPadding(0, U.dp(this, 12), 0, 0);
        TextView title = U.text(this, step == 1 ? "Доступ к камере" : "Доступ к фото и видео", 22, U.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, U.dp(this, 8), 0, U.dp(this, 12));
        TextView body = U.text(this, step == 1
                ? "Mafart Gallery использует камеру, чтобы вы могли снимать фото и видео прямо из галереи."
                : mediaDenied
                ? "Без доступа галерея не сможет показать ваши снимки. Откройте настройки приложения и разрешите доступ к фото и видео."
                : "Разрешите доступ, чтобы перенести в Mafart Gallery все фото и видео с устройства, "
                + "в том числе из другой галереи. Они появятся здесь автоматически.", 15, U.GREY, false);
        body.setGravity(Gravity.CENTER);
        TextView main = U.text(this, step == 1 ? "Разрешить камеру"
                : mediaDenied ? "Открыть настройки" : "Разрешить доступ", 16, Color.WHITE, true);
        main.setGravity(Gravity.CENTER);
        main.setBackground(U.roundBg(this, U.BLUE, 24));
        main.setPadding(U.dp(this, 24), U.dp(this, 14), U.dp(this, 24), U.dp(this, 14));
        main.setOnClickListener(v -> {
            if (step == 1) requestPermissions(new String[]{Manifest.permission.CAMERA}, RC_CAM);
            else if (mediaDenied) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
            else requestPermissions(mediaPerms(), RC_MEDIA);
        });
        l.addView(icon);
        l.addView(stepTv);
        l.addView(title);
        l.addView(body);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
        mp.topMargin = U.dp(this, 28);
        l.addView(main, mp);
        if (step == 1) {
            TextView skip = U.button(this, "Не сейчас");
            skip.setOnClickListener(v -> {
                prefs.edit().putBoolean("askedCam", true).apply();
                route();
            });
            l.addView(skip);
        }
        setContentView(l);
    }

    @Override
    public void onRequestPermissionsResult(int rc, @NonNull String[] perms, @NonNull int[] res) {
        super.onRequestPermissionsResult(rc, perms, res);
        if (rc == RC_CAM) {
            prefs.edit().putBoolean("askedCam", true).apply();
            route();
        } else if (rc == RC_CAM_LAUNCH) {
            if (hasCamera()) launchCamera();
        } else if (rc == RC_MEDIA) {
            mediaDenied = !hasMedia();
            route();
        }
    }

    // ---------- главный экран ----------
    private void showMain() {
        state = "main";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(U.dp(this, 16), U.dp(this, 4), U.dp(this, 6), U.dp(this, 4));
        TextView name = U.text(this, "Mafart Gallery", 22, U.TEXT, true);
        bar.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        TextView cam = U.button(this, "📷");
        cam.setTextSize(20);
        cam.setOnClickListener(v -> {
            if (hasCamera()) launchCamera();
            else requestPermissions(new String[]{Manifest.permission.CAMERA}, RC_CAM_LAUNCH);
        });
        TextView set = U.button(this, "⚙");
        set.setTextSize(20);
        set.setTextColor(U.GREY);
        set.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        bar.addView(cam);
        bar.addView(set);
        root.addView(bar);

        FrameLayout container = new FrameLayout(this);
        container.setId(R.id.container);
        root.addView(container, new LinearLayout.LayoutParams(-1, 0, 1));

        View line = new View(this);
        line.setBackgroundColor(U.LINE);
        root.addView(line, new LinearLayout.LayoutParams(-1, 1));
        LinearLayout nav = new LinearLayout(this);
        String[] names = {"Фото", "Альбомы", "Корзина"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            FrameLayout cell = new FrameLayout(this);
            LinearLayout in = new LinearLayout(this);
            in.setOrientation(LinearLayout.VERTICAL);
            in.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView t = U.text(this, names[i], 14, U.GREY, true);
            t.setPadding(U.dp(this, 6), U.dp(this, 12), U.dp(this, 6), U.dp(this, 6));
            View u = new View(this);
            in.addView(t);
            in.addView(u, new LinearLayout.LayoutParams(-1, U.dp(this, 3)));
            cell.addView(in, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            cell.setOnClickListener(v -> selectTab(idx));
            nav.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            labels[i] = t;
            lines[i] = u;
        }
        root.addView(nav);
        setContentView(root);
        tab = 0;
        selectTab(0);
    }

    private void selectTab(int i) {
        tab = i;
        for (int k = 0; k < 3; k++) {
            labels[k].setTextColor(k == i ? U.BLUE : U.GREY);
            lines[k].setBackground(U.roundBg(this, k == i ? U.BLUE : Color.TRANSPARENT, 2));
        }
        Fragment f = i == 0 ? GridFragment.make(GridFragment.ALL, Db.ALL, "Фото")
                : i == 1 ? new AlbumsFragment()
                : GridFragment.make(GridFragment.TRASH, 0, "Корзина");
        FragmentManager fm = getSupportFragmentManager();
        fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fm.beginTransaction().replace(R.id.container, f).commitAllowingStateLoss();
    }

    public void openAlbum(long id, String name) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, GridFragment.make(GridFragment.ALBUM, id, name))
                .addToBackStack(null).commit();
    }

    // ---------- камера ----------
    private void launchCamera() {
        try {
            String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_" + ts + ".jpg");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= 29) v.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera");
            else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Camera");
                dir.mkdirs();
                v.put(MediaStore.Images.Media.DATA, new File(dir, "IMG_" + ts + ".jpg").getAbsolutePath());
            }
            pendingShot = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingShot);
            startActivityForResult(i, REQ_SHOT);
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось открыть камеру", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (Deleter.onResult(this, req, res)) return;
        if (req == REQ_SHOT && res != RESULT_OK && pendingShot != null) {
            getContentResolver().delete(pendingShot, null, null);
            pendingShot = null;
        }
    }
}
