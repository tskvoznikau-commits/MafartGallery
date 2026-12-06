package com.mafart.gallery;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

/** Встроенный видеоплеер: работает без сторонних приложений. */
public class VideoActivity extends AppCompatActivity {
    private VideoView vv;
    private int pos;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);

        vv = new VideoView(this);
        root.addView(vv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        MediaController mc = new MediaController(this);
        mc.setAnchorView(vv);
        vv.setMediaController(mc);
        vv.setOnPreparedListener(mp -> vv.start());
        vv.setOnErrorListener((mp, what, extra) -> {
            Toast.makeText(this, "Не удалось воспроизвести видео", Toast.LENGTH_LONG).show();
            return true;
        });
        vv.setVideoURI(getIntent().getData());

        TextView back = U.button(this, "←");
        back.setTextSize(24);
        back.setTextColor(Color.WHITE);
        back.setBackground(U.roundBg(this, 0x66000000, 24));
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        lp.setMargins(U.dp(this, 8), U.dp(this, 8), 0, 0);
        root.addView(back, lp);
        setContentView(root);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pos = vv.getCurrentPosition();
        vv.pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pos > 0) vv.seekTo(pos);
    }
}
