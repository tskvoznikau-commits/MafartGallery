package com.mafart.gallery;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class U {
    public static final int BLUE = 0xFF1A73E8, TEXT = 0xFF202124, GREY = 0xFF5F6368, LINE = 0xFFDADCE0;
    public static final Locale RU = new Locale("ru");

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView button(Context c, String s) {
        TextView t = text(c, s, 14, BLUE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return t;
    }

    public static GradientDrawable roundBg(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    private static long startOfDay(Calendar c) {
        Calendar x = (Calendar) c.clone();
        x.set(Calendar.HOUR_OF_DAY, 0);
        x.set(Calendar.MINUTE, 0);
        x.set(Calendar.SECOND, 0);
        x.set(Calendar.MILLISECOND, 0);
        return x.getTimeInMillis();
    }

    /** "Сегодня, 6 декабря" / "Вчера, 5 декабря" / "Сб, 28 ноября" — пересчитывается при каждой загрузке. */
    public static String dayLabel(long ms) {
        Calendar now = Calendar.getInstance();
        Calendar d = Calendar.getInstance();
        d.setTimeInMillis(ms);
        long diff = Math.round((startOfDay(now) - startOfDay(d)) / 86400000.0);
        Date date = new Date(ms);
        String s;
        if (diff <= 0) s = "Сегодня, " + new SimpleDateFormat("d MMMM", RU).format(date);
        else if (diff == 1) s = "Вчера, " + new SimpleDateFormat("d MMMM", RU).format(date);
        else if (now.get(Calendar.YEAR) == d.get(Calendar.YEAR))
            s = new SimpleDateFormat("EEE, d MMMM", RU).format(date);
        else s = new SimpleDateFormat("d MMMM yyyy", RU).format(date);
        return s.substring(0, 1).toUpperCase(RU) + s.substring(1);
    }

    public static String time(long ms) {
        return new SimpleDateFormat("HH:mm", RU).format(new Date(ms));
    }

    public static String duration(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
