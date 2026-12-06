package com.mafart.gallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.DiscretePathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Холст редактора: рисование тремя кистями + стикеры-смайлики (двигать и масштабировать). */
public class DrawView extends View {
    public static final int FELT = 0, BRUSH = 1, PENCIL = 2;

    private static abstract class Op { }

    private static class Stroke extends Op {
        Path path;
        Paint paint;
    }

    private static class Sticker extends Op {
        String emoji;
        float x, y, size;
    }

    public int color = Color.parseColor("#E53935");
    public int brush = FELT;
    public float size = 12;
    public boolean stickerMode = false;

    private Bitmap base;
    private final Matrix m = new Matrix(), inv = new Matrix();
    private final List<Op> ops = new ArrayList<>();
    private Path cur;
    private Paint curPaint;
    private Sticker sel;
    private float lastX, lastY;
    private boolean skip;
    private final ScaleGestureDetector sgd;
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DrawView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // нужно для мягкой «кисточки»
        textPaint.setTextAlign(Paint.Align.CENTER);
        selPaint.setStyle(Paint.Style.STROKE);
        selPaint.setColor(0xFF8AB4F8);
        sgd = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                if (sel != null && base != null) {
                    sel.size = Math.max(40, Math.min(base.getWidth(), sel.size * d.getScaleFactor()));
                    invalidate();
                }
                return true;
            }
        });
    }

    public void setBitmap(Bitmap b) {
        base = b;
        updateMatrix();
        invalidate();
    }

    public boolean hasEdits() { return !ops.isEmpty(); }

    public void undo() {
        if (!ops.isEmpty()) {
            ops.remove(ops.size() - 1);
            sel = null;
            invalidate();
        }
    }

    public void addSticker(String e) {
        if (base == null) return;
        Sticker s = new Sticker();
        s.emoji = e;
        s.x = base.getWidth() / 2f;
        s.y = base.getHeight() / 2f;
        s.size = base.getWidth() * 0.2f;
        ops.add(s);
        sel = s;
        stickerMode = true;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        updateMatrix();
    }

    private void updateMatrix() {
        if (base == null || getWidth() == 0) return;
        float s = Math.min(getWidth() / (float) base.getWidth(), getHeight() / (float) base.getHeight());
        m.reset();
        m.postScale(s, s);
        m.postTranslate((getWidth() - base.getWidth() * s) / 2f, (getHeight() - base.getHeight() * s) / 2f);
        m.invert(inv);
    }

    private float[] toImg(float x, float y) {
        float[] p = {x, y};
        inv.mapPoints(p);
        return p;
    }

    private Paint makePaint() {
        float unit = base.getWidth() / 1000f;
        float w = Math.max(1, size) * unit;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        switch (brush) {
            case BRUSH: // кисточка: мягкая, широкая
                p.setStrokeWidth(w * 1.8f);
                p.setMaskFilter(new BlurMaskFilter(Math.max(1f, w * 0.5f), BlurMaskFilter.Blur.NORMAL));
                p.setAlpha(225);
                break;
            case PENCIL: // карандаш: тонкий, шероховатый
                p.setStrokeWidth(Math.max(unit * 1.5f, w * 0.35f));
                p.setPathEffect(new DiscretePathEffect(unit * 3f, unit * 0.9f));
                p.setAlpha(190);
                break;
            default: // фломастер: ровная яркая линия
                p.setStrokeWidth(w);
                break;
        }
        return p;
    }

    private void drawOps(Canvas c) {
        for (Op o : ops) {
            if (o instanceof Stroke) c.drawPath(((Stroke) o).path, ((Stroke) o).paint);
            else {
                Sticker s = (Sticker) o;
                textPaint.setTextSize(s.size);
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                c.drawText(s.emoji, s.x, s.y - (fm.ascent + fm.descent) / 2f, textPaint);
            }
        }
        if (cur != null) c.drawPath(cur, curPaint);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFF111111);
        if (base == null) return;
        c.save();
        c.concat(m);
        c.drawBitmap(base, 0, 0, null);
        drawOps(c);
        if (stickerMode && sel != null) {
            float[] v = {1f, 0f};
            m.mapVectors(v);
            float scale = Math.abs(v[0]) < 0.0001f ? 1f : Math.abs(v[0]);
            selPaint.setStrokeWidth(2.5f / scale);
            selPaint.setPathEffect(new DashPathEffect(new float[]{12 / scale, 8 / scale}, 0));
            float r = sel.size * 0.6f;
            c.drawRect(sel.x - r, sel.y - r, sel.x + r, sel.y + r, selPaint);
        }
        c.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (base == null) return false;
        if (stickerMode) {
            sgd.onTouchEvent(e);
            int a = e.getActionMasked();
            float[] p = toImg(e.getX(), e.getY());
            if (a == MotionEvent.ACTION_DOWN) {
                Sticker hit = null;
                for (int i = ops.size() - 1; i >= 0; i--) {
                    if (ops.get(i) instanceof Sticker) {
                        Sticker s = (Sticker) ops.get(i);
                        if (Math.hypot(p[0] - s.x, p[1] - s.y) < s.size * 0.6f) {
                            hit = s;
                            break;
                        }
                    }
                }
                if (hit != null) sel = hit;
                lastX = p[0];
                lastY = p[1];
                skip = false;
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (e.getPointerCount() == 1 && !sgd.isInProgress() && sel != null && !skip) {
                    sel.x += p[0] - lastX;
                    sel.y += p[1] - lastY;
                }
                skip = false;
                lastX = p[0];
                lastY = p[1];
            } else if (a == MotionEvent.ACTION_POINTER_UP || a == MotionEvent.ACTION_POINTER_DOWN) {
                skip = true;
            }
            invalidate();
            return true;
        }
        float[] p = toImg(e.getX(), e.getY());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cur = new Path();
                curPaint = makePaint();
                cur.moveTo(p[0], p[1]);
                cur.lineTo(p[0] + 0.1f, p[1]);
                lastX = p[0];
                lastY = p[1];
                break;
            case MotionEvent.ACTION_MOVE:
                if (cur != null) {
                    cur.quadTo(lastX, lastY, (p[0] + lastX) / 2f, (p[1] + lastY) / 2f);
                    lastX = p[0];
                    lastY = p[1];
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (cur != null) {
                    cur.lineTo(lastX, lastY);
                    Stroke s = new Stroke();
                    s.path = cur;
                    s.paint = curPaint;
                    ops.add(s);
                    cur = null;
                }
                break;
        }
        invalidate();
        return true;
    }

    /** Итоговая картинка в полном размере. */
    public Bitmap render() {
        Bitmap out = base.copy(Bitmap.Config.ARGB_8888, true);
        drawOps(new Canvas(out));
        return out;
    }
}
