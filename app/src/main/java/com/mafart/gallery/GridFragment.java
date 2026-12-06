package com.mafart.gallery;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Сетка фото/видео: все фото, содержимое альбома или корзина. */
public class GridFragment extends Fragment {
    public static final int ALL = 0, ALBUM = 1, TRASH = 2, PICK = 3;

    public static GridFragment make(int mode, long albumId, String title) {
        GridFragment f = new GridFragment();
        Bundle b = new Bundle();
        b.putInt("mode", mode);
        b.putLong("album", albumId);
        b.putString("title", title);
        f.setArguments(b);
        return f;
    }

    static class Row {
        String header;
        Media m;
        int mi;
    }

    private int mode;
    private long albumId;
    private String title;
    private RecyclerView rv;
    private TextView empty, selCount, titleTv;
    private LinearLayout selBar;
    private final List<Row> rows = new ArrayList<>();
    private List<Media> media = new ArrayList<>();
    private final Set<Long> selected = new LinkedHashSet<>();
    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());
    private Adapter adapter;
    private OnBackPressedCallback backCb;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle s) {
        Context c = requireContext();
        Bundle a = requireArguments();
        mode = a.getInt("mode");
        albumId = a.getLong("album");
        title = a.getString("title", "");

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        if (mode != ALL) root.addView(buildHeader(c));
        selBar = buildSelBar(c);
        selBar.setVisibility(View.GONE);
        root.addView(selBar);

        FrameLayout body = new FrameLayout(c);
        rv = new RecyclerView(c);
        GridLayoutManager gl = new GridLayoutManager(c, 3);
        gl.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int p) {
                return p < rows.size() && rows.get(p).header != null ? 3 : 1;
            }
        });
        rv.setLayoutManager(gl);
        adapter = new Adapter();
        rv.setAdapter(adapter);
        body.addView(rv, new FrameLayout.LayoutParams(-1, -1));
        empty = U.text(c, "", 15, U.GREY, false);
        empty.setGravity(Gravity.CENTER);
        body.addView(empty, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        backCb = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() { clearSel(); }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCb);
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    // ---------- заголовок (альбом / корзина) ----------
    private View buildHeader(Context c) {
        LinearLayout hd = new LinearLayout(c);
        hd.setOrientation(LinearLayout.HORIZONTAL);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.setPadding(U.dp(c, 6), U.dp(c, 4), U.dp(c, 6), U.dp(c, 4));
        if (mode == PICK) {
            TextView x = U.button(c, "✕");
            x.setTextSize(18);
            x.setTextColor(U.TEXT);
            x.setOnClickListener(v -> requireActivity().finish());
            hd.addView(x);
        }
        if (mode == ALBUM) {
            TextView back = U.button(c, "←");
            back.setTextSize(22);
            back.setTextColor(U.TEXT);
            back.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
            hd.addView(back);
        }
        titleTv = U.text(c, mode == TRASH ? "Корзина" : mode == PICK ? "Выберите фото и видео" : title, 20, U.TEXT, true);
        titleTv.setPadding(U.dp(c, 8), 0, 0, 0);
        hd.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1));
        if (mode == PICK) {
            TextView ok = U.button(c, "Готово");
            ok.setOnClickListener(v -> {
                if (!selected.isEmpty()) {
                    Db.get(c).addToAlbum(albumId, new ArrayList<>(selected));
                    Toast.makeText(c, "Добавлено: " + selected.size(), Toast.LENGTH_SHORT).show();
                }
                requireActivity().finish();
            });
            hd.addView(ok);
        }
        if (mode == ALBUM && albumId > 0) {
            TextView plus = U.button(c, "＋");
            plus.setTextSize(22);
            plus.setTextColor(U.TEXT);
            plus.setOnClickListener(v -> addToThisAlbum());
            hd.addView(plus);
            TextView more = U.button(c, "⋮");
            more.setTextSize(22);
            more.setTextColor(U.TEXT);
            more.setOnClickListener(v -> albumMenu());
            hd.addView(more);
        }
        if (mode == TRASH) {
            TextView clear = U.button(c, "Очистить");
            clear.setOnClickListener(v -> {
                if (media.isEmpty()) Toast.makeText(c, "Корзина пуста", Toast.LENGTH_SHORT).show();
                else Deleter.confirmAndStart(requireActivity(), new ArrayList<>(media));
            });
            hd.addView(clear);
        }
        return hd;
    }

    private void addToThisAlbum() {
        Intent i = new Intent(requireContext(), PickActivity.class);
        i.putExtra("album", albumId);
        startActivity(i);
    }

    private void albumMenu() {
        Context c = requireContext();
        new AlertDialog.Builder(c).setItems(new String[]{"Добавить фото и видео", "Переименовать", "Удалить альбом"}, (d, w) -> {
            if (w == 0) {
                addToThisAlbum();
            } else if (w == 1) {
                EditText e = new EditText(c);
                e.setText(title);
                new AlertDialog.Builder(c).setTitle("Название альбома").setView(e)
                        .setPositiveButton("Готово", (d2, w2) -> {
                            String n = e.getText().toString().trim();
                            if (n.isEmpty()) return;
                            Db.get(c).renameAlbum(albumId, n);
                            title = n;
                            titleTv.setText(n);
                        }).setNegativeButton("Отмена", null).show();
            } else {
                new AlertDialog.Builder(c).setTitle("Удалить альбом?")
                        .setMessage("Фото и видео останутся на устройстве, удалится только альбом.")
                        .setPositiveButton("Удалить", (d2, w2) -> {
                            Db.get(c).deleteAlbum(albumId);
                            requireActivity().getSupportFragmentManager().popBackStack();
                        }).setNegativeButton("Отмена", null).show();
            }
        }).show();
    }

    // ---------- панель выбора ----------
    private LinearLayout buildSelBar(Context c) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(0xFFE8F0FE);
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView x = U.button(c, "✕");
        x.setTextColor(U.TEXT);
        x.setOnClickListener(v -> clearSel());
        selCount = U.text(c, "", 16, U.TEXT, true);
        top.addView(x);
        top.addView(selCount);
        bar.addView(top);

        String[][] defs;
        if (mode == TRASH) defs = new String[][]{{"Восстановить", "restore"}, {"Удалить навсегда", "purge"}};
        else if (mode == ALBUM && albumId > 0)
            defs = new String[][]{{"Копировать", "copy"}, {"Переместить", "move"}, {"Убрать", "remove"}, {"В корзину", "trash"}};
        else defs = new String[][]{{"В альбом", "copy"}, {"В корзину", "trash"}};
        LinearLayout row = new LinearLayout(c);
        for (String[] d : defs) {
            TextView b = U.button(c, d[0]);
            b.setTextSize(13);
            b.setOnClickListener(v -> act(d[1]));
            row.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        }
        bar.addView(row);
        return bar;
    }

    private List<Media> selectedMedia() {
        List<Media> l = new ArrayList<>();
        for (Media m : media) if (selected.contains(m.id)) l.add(m);
        return l;
    }

    private void act(String a) {
        Context c = requireContext();
        Db db = Db.get(c);
        List<Long> ids = new ArrayList<>(selected);
        if (ids.isEmpty()) return;
        switch (a) {
            case "trash":
                db.moveToTrash(ids);
                done("Перемещено в корзину: " + ids.size());
                break;
            case "restore":
                db.removeFromTrash(ids);
                done("Восстановлено: " + ids.size());
                break;
            case "purge":
                Deleter.confirmAndStart(requireActivity(), selectedMedia());
                break;
            case "remove":
                db.removeFromAlbum(albumId, ids);
                done("Убрано из альбома");
                break;
            case "copy":
                AlbumPicker.pick(requireActivity(), albumId, id -> {
                    db.addToAlbum(id, ids);
                    done("Добавлено в альбом");
                });
                break;
            case "move":
                AlbumPicker.pick(requireActivity(), albumId, id -> {
                    db.addToAlbum(id, ids);
                    db.removeFromAlbum(albumId, ids);
                    done("Перемещено в альбом");
                });
                break;
        }
    }

    private void done(String msg) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        clearSel();
        reload();
    }

    private boolean selecting() { return mode == PICK || !selected.isEmpty(); }

    private void clearSel() {
        selected.clear();
        updateSelUi();
        adapter.notifyDataSetChanged();
    }

    private void updateSelUi() {
        if (selBar == null) return;
        boolean show = mode != PICK && !selected.isEmpty();
        selBar.setVisibility(show ? View.VISIBLE : View.GONE);
        selCount.setText("Выбрано: " + selected.size());
        backCb.setEnabled(show);
        if (mode == PICK && titleTv != null)
            titleTv.setText(selected.isEmpty() ? "Выберите фото и видео" : "Выбрано: " + selected.size());
    }

    private void toggle(long id) {
        if (!selected.remove(id)) selected.add(id);
        updateSelUi();
        adapter.notifyDataSetChanged();
    }

    // ---------- загрузка ----------
    private void reload() {
        if (!isAdded()) return;
        Context app = requireContext().getApplicationContext();
        final int md = mode;
        final long al = albumId;
        ex.execute(() -> {
            List<Media> all = MediaRepo.loadAll(app);
            Db db = Db.get(app);
            Set<Long> trash = db.trashIds();
            Set<Long> inAlbum = (md == ALBUM && al > 0) ? db.albumIds(al) : new HashSet<>();
            List<Media> res = new ArrayList<>();
            for (Media m : all) {
                boolean t = trash.contains(m.id);
                if (md == TRASH) {
                    if (t) res.add(m);
                } else {
                    if (t) continue;
                    if (md == ALBUM) {
                        if (al == Db.PHOTOS && m.video) continue;
                        if (al == Db.VIDEOS && !m.video) continue;
                        if (al > 0 && !inAlbum.contains(m.id)) continue;
                    }
                    res.add(m);
                }
            }
            h.post(() -> {
                if (isAdded() && getView() != null) apply(res);
            });
        });
    }

    private void apply(List<Media> list) {
        media = list;
        rows.clear();
        String last = null;
        Set<Long> present = new HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            Media m = list.get(i);
            present.add(m.id);
            String label = U.dayLabel(m.date);
            if (!label.equals(last)) {
                Row hr = new Row();
                hr.header = label;
                rows.add(hr);
                last = label;
            }
            Row r = new Row();
            r.m = m;
            r.mi = i;
            rows.add(r);
        }
        selected.retainAll(present);
        adapter.notifyDataSetChanged();
        empty.setText(mode == TRASH ? "Корзина пуста" : mode == ALBUM ? (albumId > 0 ? "В альбоме пока пусто.\nНажмите ＋, чтобы добавить фото и видео" : "В альбоме пока пусто")
                : "Здесь пока нет фото и видео");
        empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        updateSelUi();
    }

    private void open(int index) {
        ViewerActivity.items = new ArrayList<>(media);
        ViewerActivity.trashMode = mode == TRASH;
        Intent i = new Intent(requireContext(), ViewerActivity.class);
        i.putExtra("pos", index);
        startActivity(i);
    }

    // ---------- адаптер ----------
    private static class Cell extends RecyclerView.ViewHolder {
        final ImageView img;
        final TextView dur, check;

        Cell(Square s) {
            super(s);
            Context c = s.getContext();
            s.setPadding(U.dp(c, 1), U.dp(c, 1), U.dp(c, 1), U.dp(c, 1));
            img = new ImageView(c);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackgroundColor(0xFFEEEEEE);
            s.addView(img, new FrameLayout.LayoutParams(-1, -1));
            dur = U.text(c, "", 11, Color.WHITE, true);
            dur.setPadding(U.dp(c, 5), U.dp(c, 2), U.dp(c, 5), U.dp(c, 2));
            dur.setBackground(U.roundBg(c, 0x99000000, 8));
            FrameLayout.LayoutParams dp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            dp.setMargins(0, U.dp(c, 6), U.dp(c, 6), 0);
            s.addView(dur, dp);
            check = U.text(c, "", 14, Color.WHITE, true);
            check.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(U.dp(c, 24), U.dp(c, 24), Gravity.TOP | Gravity.START);
            cp.setMargins(U.dp(c, 6), U.dp(c, 6), 0, 0);
            s.addView(check, cp);
        }
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override
        public int getItemCount() { return rows.size(); }

        @Override
        public int getItemViewType(int p) { return rows.get(p).header != null ? 0 : 1; }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup g, int t) {
            Context c = g.getContext();
            if (t == 0) {
                TextView tv = U.text(c, "", 15, U.TEXT, true);
                tv.setPadding(U.dp(c, 14), U.dp(c, 18), U.dp(c, 14), U.dp(c, 6));
                tv.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
                return new RecyclerView.ViewHolder(tv) { };
            }
            Square s = new Square(c);
            s.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new Cell(s);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder vh, int p) {
            Row r = rows.get(p);
            if (r.header != null) {
                ((TextView) vh.itemView).setText(r.header);
                return;
            }
            Cell cell = (Cell) vh;
            Media m = r.m;
            boolean sel = selected.contains(m.id);
            Context c = cell.itemView.getContext();
            int pad = sel ? U.dp(c, 12) : 0;
            cell.img.setPadding(pad, pad, pad, pad);
            Glide.with(cell.img).load(m.uri).override(320, 320).centerCrop().into(cell.img);
            cell.dur.setVisibility(m.video ? View.VISIBLE : View.GONE);
            if (m.video) cell.dur.setText("▶ " + U.duration(m.duration));
            cell.check.setVisibility(selecting() ? View.VISIBLE : View.GONE);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(sel ? U.BLUE : 0x55000000);
            g.setStroke(U.dp(c, 2), Color.WHITE);
            cell.check.setBackground(g);
            cell.check.setText(sel ? "✓" : "");
            cell.itemView.setOnClickListener(v -> {
                if (selecting()) toggle(m.id);
                else open(r.mi);
            });
            cell.itemView.setOnLongClickListener(v -> {
                toggle(m.id);
                return true;
            });
        }
    }
}
