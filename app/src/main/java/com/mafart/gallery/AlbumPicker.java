package com.mafart.gallery;

import android.content.Context;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

public class AlbumPicker {
    public interface Callback { void onPick(long albumId); }

    public static void pick(Context c, long exclude, Callback cb) {
        List<Db.Album> list = new ArrayList<>();
        for (Db.Album a : Db.get(c).albums()) if (a.id != exclude) list.add(a);
        String[] names = new String[list.size() + 1];
        names[0] = "＋ Новый альбом";
        for (int i = 0; i < list.size(); i++) names[i + 1] = list.get(i).name;
        new AlertDialog.Builder(c).setTitle("Выберите альбом")
                .setItems(names, (d, w) -> {
                    if (w == 0) newAlbum(c, cb);
                    else cb.onPick(list.get(w - 1).id);
                })
                .setNegativeButton("Отмена", null).show();
    }

    public static void newAlbum(Context c, Callback cb) {
        EditText e = new EditText(c);
        e.setHint("Название альбома");
        e.setSingleLine();
        new AlertDialog.Builder(c).setTitle("Новый альбом").setView(e)
                .setPositiveButton("Создать", (d, w) -> {
                    String name = e.getText().toString().trim();
                    if (name.isEmpty()) return;
                    long id = Db.get(c).createAlbum(name);
                    if (cb != null) cb.onPick(id);
                })
                .setNegativeButton("Отмена", null).show();
    }
}
