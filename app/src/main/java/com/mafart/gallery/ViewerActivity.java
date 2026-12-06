package com.mafart.gallery;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Просмотр: свайп влево — следующий (старее), вправо — предыдущий (новее). */
public class ViewerActivity extends AppCompatActivity {
    public static List<Media> items = new ArrayList<>();
    public static boolean trashMode;

    private ViewPager2 pager;
    private TextView title;
    private LinearLayout top, bottom;
    private PageAdapter adapter;
    private Media deleting;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (items.isEmpty()) {
            finish();
            return;
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);

        pager = new ViewPager2(this);
        adapter = new PageAdapter();
        pager.setAdapter(adapter);
        root.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0x88000000);
        TextView back = U.button(this, "←");
        back.setTextSize(22);
        back.setTextColor(Color.WHITE);
        back.setOnClickListener(v -> finish());
        title = U.text(this, "", 16, Color.WHITE, true);
        top.addView(back);
        top.addView(title);
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        bottom = new LinearLayout(this);
        bottom.setBackgroundColor(0x88000000);
        String[][] defs = trashMode
                ? new String[][]{{"Восстановить", "restore"}, {"Удалить", "purge"}}
                : new String[][]{{"Поделиться", "share"}, {"Изменить", "edit"}, {"В альбом", "album"}, {"В корзину", "trash"}};
        for (String[] d : defs) {
            TextView t = U.button(this, d[0]);
            t.setTextColor(Color.WHITE);
            t.setTextSize(13);
            t.setOnClickListener(v -> act(d[1]));
            bottom.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);

        int pos = Math.max(0, Math.min(getIntent().getIntExtra("pos", 0), items.size() - 1));
        pager.setCurrentItem(pos, false);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int p) { updateTitle(); }
        });
        updateTitle();
    }

    private Media cur() { return items.get(pager.getCurrentItem()); }

    private void updateTitle() {
        if (items.isEmpty()) return;
        Media m = cur();
        title.setText(U.dayLabel(m.date) + " · " + U.time(m.date));
    }

    private void act(String a) {
        if (items.isEmpty()) return;
        Media m = cur();
        Db db = Db.get(this);
        switch (a) {
            case "share": {
                Intent s = new Intent(Intent.ACTION_SEND);
                s.setType(m.video ? "video/*" : "image/*");
                s.putExtra(Intent.EXTRA_STREAM, m.uri);
                s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(s, "Поделиться"));
                break;
            }
            case "edit":
                if (m.video) {
                    Toast.makeText(this, "Видео пока нельзя редактировать", Toast.LENGTH_SHORT).show();
                } else {
                    Intent e = new Intent(this, EditorActivity.class);
                    e.setData(m.uri);
                    startActivity(e);
                }
                break;
            case "album":
                AlbumPicker.pick(this, -99, id -> {
                    db.addToAlbum(id, Collections.singleton(m.id));
                    Toast.makeText(this, "Добавлено в альбом", Toast.LENGTH_SHORT).show();
                });
                break;
            case "trash":
                db.moveToTrash(Collections.singleton(m.id));
                Toast.makeText(this, "Перемещено в корзину", Toast.LENGTH_SHORT).show();
                removeCurrent();
                break;
            case "restore":
                db.removeFromTrash(Collections.singleton(m.id));
                Toast.makeText(this, "Восстановлено", Toast.LENGTH_SHORT).show();
                removeCurrent();
                break;
            case "purge":
                deleting = m;
                Deleter.confirmAndStart(this, new ArrayList<>(Collections.singletonList(m)));
                break;
        }
    }

    private void removeCurrent() {
        int p = pager.getCurrentItem();
        items.remove(p);
        adapter.notifyItemRemoved(p);
        if (items.isEmpty()) finish();
        else pager.post(this::updateTitle);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (Deleter.onResult(this, req, res) && res == RESULT_OK && deleting != null) {
            int idx = items.indexOf(deleting);
            if (idx >= 0) {
                items.remove(idx);
                adapter.notifyItemRemoved(idx);
                if (items.isEmpty()) finish();
                else pager.post(this::updateTitle);
            }
            deleting = null;
        }
    }

    private class PageAdapter extends RecyclerView.Adapter<PageAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            final ImageView img;
            final TextView play;

            VH(FrameLayout f, ImageView i, TextView p) {
                super(f);
                img = i;
                play = p;
            }
        }

        @Override
        public int getItemCount() { return items.size(); }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup g, int t) {
            FrameLayout f = new FrameLayout(g.getContext());
            f.setLayoutParams(new RecyclerView.LayoutParams(-1, -1));
            ImageView i = new ImageView(g.getContext());
            i.setScaleType(ImageView.ScaleType.FIT_CENTER);
            f.addView(i, new FrameLayout.LayoutParams(-1, -1));
            TextView p = U.text(g.getContext(), "▶", 40, Color.WHITE, false);
            p.setGravity(Gravity.CENTER);
            p.setBackground(U.roundBg(g.getContext(), 0x88000000, 40));
            f.addView(p, new FrameLayout.LayoutParams(U.dp(g.getContext(), 80), U.dp(g.getContext(), 80), Gravity.CENTER));
            return new VH(f, i, p);
        }

        @Override
        public void onBindViewHolder(@NonNull VH vh, int p) {
            Media m = items.get(p);
            Glide.with(vh.img).load(m.uri).fitCenter().into(vh.img);
            vh.play.setVisibility(m.video ? View.VISIBLE : View.GONE);
            vh.itemView.setOnClickListener(v -> {
                if (m.video) {
                    Intent i = new Intent(ViewerActivity.this, VideoActivity.class);
                    i.setData(m.uri);
                    startActivity(i);
                } else {
                    int vis = top.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE;
                    top.setVisibility(vis);
                    bottom.setVisibility(vis);
                }
            });
        }
    }
}
