package com.mafart.gallery;

import android.os.Bundle;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;

/** Экран выбора фото и видео для добавления в альбом. */
public class PickActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout f = new FrameLayout(this);
        f.setId(R.id.container);
        setContentView(f);
        if (b == null) {
            long album = getIntent().getLongExtra("album", 0);
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, GridFragment.make(GridFragment.PICK, album, ""))
                    .commit();
        }
    }
}
