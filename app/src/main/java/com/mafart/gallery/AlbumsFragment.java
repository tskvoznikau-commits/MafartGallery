package com.mafart.gallery;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Outline;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AlbumsFragment extends Fragment {
    static class Card {
        long id;
        String name;
        int count;
        Media cover;
    }

    private final List<Card> cards = new ArrayList<>();
    private RecyclerView rv;
    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle s) {
        Context c = requireContext();
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout hd = new LinearLayout(c);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.setPadding(U.dp(c, 14), U.dp(c, 4), U.dp(c, 6), U.dp(c, 4));
        TextView t = U.text(c, "Альбомы", 20, U.TEXT, true);
        hd.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView add = U.button(c, "＋ Новый альбом");
        add.setOnClickListener(v -> AlbumPicker.newAlbum(requireContext(), id -> {
            reload();
            Intent i = new Intent(requireContext(), PickActivity.class);
            i.putExtra("album", id);
            startActivity(i);
        }));
        hd.addView(add);
        root.addView(hd);

        rv = new RecyclerView(c);
        rv.setLayoutManager(new GridLayoutManager(c, 2));
        rv.setAdapter(new Adapter());
        rv.setPadding(U.dp(c, 6), 0, U.dp(c, 6), U.dp(c, 12));
        root.addView(rv, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (!isAdded()) return;
        Context app = requireContext().getApplicationContext();
        ex.execute(() -> {
            List<Media> all = MediaRepo.loadAll(app);
            Db db = Db.get(app);
            Set<Long> trash = db.trashIds();
            List<Media> vis = new ArrayList<>();
            for (Media m : all) if (!trash.contains(m.id)) vis.add(m);

            List<Card> out = new ArrayList<>();
            Card video = new Card(), photo = new Card(), everything = new Card();
            video.id = Db.VIDEOS; video.name = "Видео";
            photo.id = Db.PHOTOS; photo.name = "Фотографии";
            everything.id = Db.ALL; everything.name = "Всё";
            for (Media m : vis) {
                everything.count++;
                if (everything.cover == null) everything.cover = m;
                Card k = m.video ? video : photo;
                k.count++;
                if (k.cover == null) k.cover = m;
            }
            out.add(everything);
            out.add(photo);
            out.add(video);
            for (Db.Album a : db.albums()) {
                Set<Long> ids = db.albumIds(a.id);
                Card k = new Card();
                k.id = a.id;
                k.name = a.name;
                for (Media m : vis)
                    if (ids.contains(m.id)) {
                        k.count++;
                        if (k.cover == null) k.cover = m;
                    }
                out.add(k);
            }
            h.post(() -> {
                if (!isAdded()) return;
                cards.clear();
                cards.addAll(out);
                rv.getAdapter().notifyDataSetChanged();
            });
        });
    }

    private void longPress(Card k) {
        if (k.id < 0) return;
        Context c = requireContext();
        new AlertDialog.Builder(c).setTitle(k.name)
                .setItems(new String[]{"Переименовать", "Удалить альбом"}, (d, w) -> {
                    if (w == 0) {
                        EditText e = new EditText(c);
                        e.setText(k.name);
                        new AlertDialog.Builder(c).setTitle("Название альбома").setView(e)
                                .setPositiveButton("Готово", (d2, w2) -> {
                                    String n = e.getText().toString().trim();
                                    if (n.isEmpty()) return;
                                    Db.get(c).renameAlbum(k.id, n);
                                    reload();
                                }).setNegativeButton("Отмена", null).show();
                    } else {
                        new AlertDialog.Builder(c).setTitle("Удалить альбом?")
                                .setMessage("Фото и видео останутся на устройстве.")
                                .setPositiveButton("Удалить", (d2, w2) -> {
                                    Db.get(c).deleteAlbum(k.id);
                                    reload();
                                }).setNegativeButton("Отмена", null).show();
                    }
                }).show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            final Square sq;
            final ImageView img;
            final TextView name, count, ph;

            VH(LinearLayout l, Square sq, ImageView img, TextView ph, TextView name, TextView count) {
                super(l);
                this.sq = sq; this.img = img; this.ph = ph; this.name = name; this.count = count;
            }
        }

        @Override
        public int getItemCount() { return cards.size(); }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup g, int t) {
            Context c = g.getContext();
            LinearLayout l = new LinearLayout(c);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setPadding(U.dp(c, 8), U.dp(c, 8), U.dp(c, 8), U.dp(c, 8));
            l.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            Square sq = new Square(c);
            sq.setBackground(U.roundBg(c, 0xFFE8EAED, 14));
            final int r = U.dp(c, 14);
            sq.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
            });
            sq.setClipToOutline(true);
            ImageView img = new ImageView(c);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            sq.addView(img, new FrameLayout.LayoutParams(-1, -1));
            TextView ph = U.text(c, "🖼", 34, U.GREY, false);
            ph.setGravity(Gravity.CENTER);
            sq.addView(ph, new FrameLayout.LayoutParams(-1, -1));
            l.addView(sq, new LinearLayout.LayoutParams(-1, -2));
            TextView name = U.text(c, "", 15, U.TEXT, true);
            name.setPadding(U.dp(c, 2), U.dp(c, 8), 0, 0);
            name.setSingleLine();
            TextView count = U.text(c, "", 13, U.GREY, false);
            count.setPadding(U.dp(c, 2), 0, 0, 0);
            l.addView(name);
            l.addView(count);
            return new VH(l, sq, img, ph, name, count);
        }

        @Override
        public void onBindViewHolder(@NonNull VH vh, int p) {
            Card k = cards.get(p);
            vh.name.setText(k.name);
            vh.count.setText(k.count + " элем.");
            if (k.cover != null) {
                vh.ph.setVisibility(View.GONE);
                Glide.with(vh.img).load(k.cover.uri).override(400, 400).centerCrop().into(vh.img);
            } else {
                vh.ph.setVisibility(View.VISIBLE);
                vh.img.setImageDrawable(null);
            }
            vh.itemView.setOnClickListener(v -> ((MainActivity) requireActivity()).openAlbum(k.id, k.name));
            vh.itemView.setOnLongClickListener(v -> {
                longPress(k);
                return true;
            });
        }
    }
}
