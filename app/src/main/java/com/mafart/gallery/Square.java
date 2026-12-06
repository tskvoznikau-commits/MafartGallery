package com.mafart.gallery;

import android.content.Context;
import android.widget.FrameLayout;

/** Квадратная ячейка: высота = ширине. */
public class Square extends FrameLayout {
    public Square(Context c) { super(c); }

    @Override
    protected void onMeasure(int w, int h) {
        super.onMeasure(w, w);
    }
}
