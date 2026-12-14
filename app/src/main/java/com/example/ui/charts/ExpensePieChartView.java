package com.example.ui.charts;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.R;
import com.example.utils.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExpensePieChartView extends View {

    public static class Slice {
        public final String label;
        public final double value;
        public final int color;

        public Slice(String label, double value, int color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subtitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint legendTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private String currencyCode = "PHP";
    private float animProgress = 1f;
    private int selectedIndex = -1;
    private double totalValue = 0.0;

    public ExpensePieChartView(Context context) {
        super(context);
        init(context);
    }

    public ExpensePieChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ExpensePieChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        arcPaint.setStyle(Paint.Style.FILL);
        centerBgPaint.setStyle(Paint.Style.FILL);
        centerBgPaint.setColor(ContextCompat.getColor(context, R.color.bw_surface));

        titlePaint.setColor(ContextCompat.getColor(context, R.color.bw_text_primary));
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setFakeBoldText(true);

        subtitlePaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        subtitlePaint.setTextAlign(Paint.Align.CENTER);

        legendTextPaint.setColor(ContextCompat.getColor(context, R.color.bw_text_primary));
        emptyPaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        emptyPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(List<Slice> newSlices, String currencyCode) {
        this.slices.clear();
        this.totalValue = 0.0;
        this.selectedIndex = -1;
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";
        if (newSlices != null) {
            for (Slice s : newSlices) {
                if (s.value > 0) {
                    this.slices.add(s);
                    this.totalValue += s.value;
                }
            }
        }
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(550);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            animProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float density = getResources().getDisplayMetrics().density;

        if (slices.isEmpty() || totalValue <= 0) {
            emptyPaint.setTextSize(14f * density);
            canvas.drawText("No expenses recorded for this period", w / 2f, h / 2f, emptyPaint);
            return;
        }

        // Donut on left, legend on right if wide enough, else top donut + bottom legend
        boolean horizontalLayout = w > h * 1.15f;
        float radius;
        float cx;
        float cy;
        if (horizontalLayout) {
            radius = Math.min(w * 0.24f, h * 0.42f);
            cx = radius + 16f * density;
            cy = h / 2f;
        } else {
            radius = Math.min(w * 0.34f, h * 0.28f);
            cx = w / 2f;
            cy = radius + 12f * density;
        }

        float startAngle = -90f;
        float totalSweep = 360f * animProgress;
        float drawnSweep = 0f;

        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            float sliceAngle = (float) ((slice.value / totalValue) * 360.0);
            float drawAngle = Math.min(sliceAngle, Math.max(0f, totalSweep - drawnSweep));
            if (drawAngle <= 0f) break;

            float expand = (i == selectedIndex) ? 6f * density : 0f;
            arcBounds.set(cx - radius - expand, cy - radius - expand, cx + radius + expand, cy + radius + expand);
            arcPaint.setColor(slice.color);
            canvas.drawArc(arcBounds, startAngle, Math.max(1f, drawAngle - 1.5f), true, arcPaint);

            startAngle += sliceAngle;
            drawnSweep += sliceAngle;
        }

        // Center donut cutout
        float innerRadius = radius * 0.62f;
        canvas.drawCircle(cx, cy, innerRadius, centerBgPaint);

        // Center label
        subtitlePaint.setTextSize(11f * density);
        titlePaint.setTextSize(14f * density);

        if (selectedIndex >= 0 && selectedIndex < slices.size()) {
            Slice sel = slices.get(selectedIndex);
            double pct = (sel.value / totalValue) * 100.0;
            canvas.drawText(sel.label, cx, cy - 8f * density, subtitlePaint);
            canvas.drawText(CurrencyFormatter.formatCompact(sel.value, currencyCode), cx, cy + 8f * density, titlePaint);
            canvas.drawText(String.format(Locale.US, "%.1f%%", pct), cx, cy + 23f * density, subtitlePaint);
        } else {
            canvas.drawText("Total Spent", cx, cy - 6f * density, subtitlePaint);
            canvas.drawText(CurrencyFormatter.formatCompact(totalValue, currencyCode), cx, cy + 12f * density, titlePaint);
        }

        // Legend
        legendTextPaint.setTextSize(12f * density);
        float lx = horizontalLayout ? (cx + radius + 24f * density) : 16f * density;
        float ly = horizontalLayout ? 24f * density : (cy + radius + 24f * density);
        float rowHeight = 20f * density;
        int maxRows = Math.min(slices.size(), horizontalLayout ? 7 : 5);

        for (int i = 0; i < maxRows; i++) {
            Slice s = slices.get(i);
            double pct = (s.value / totalValue) * 100.0;
            arcPaint.setColor(s.color);
            float dotY = ly + i * rowHeight;
            canvas.drawCircle(lx + 5f * density, dotY - 4f * density, 5f * density, arcPaint);

            String labelText = String.format(
                Locale.US,
                "%s (%.0f%%) • %s",
                s.label,
                pct,
                CurrencyFormatter.formatCompact(s.value, currencyCode)
            );
            canvas.drawText(labelText, lx + 16f * density, dotY, legendTextPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN && !slices.isEmpty() && totalValue > 0) {
            float w = getWidth();
            float h = getHeight();
            float density = getResources().getDisplayMetrics().density;
            boolean horizontalLayout = w > h * 1.15f;
            float radius = horizontalLayout ? Math.min(w * 0.24f, h * 0.42f) : Math.min(w * 0.34f, h * 0.28f);
            float cx = horizontalLayout ? radius + 16f * density : w / 2f;
            float cy = horizontalLayout ? h / 2f : radius + 12f * density;

            float dx = event.getX() - cx;
            float dy = event.getY() - cy;
            double dist = Math.hypot(dx, dy);
            if (dist >= radius * 0.55f && dist <= radius * 1.15f) {
                double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
                if (angle < 0) angle += 360.0;
                double acc = 0.0;
                for (int i = 0; i < slices.size(); i++) {
                    double sweep = (slices.get(i).value / totalValue) * 360.0;
                    if (angle >= acc && angle <= acc + sweep) {
                        selectedIndex = (selectedIndex == i) ? -1 : i;
                        invalidate();
                        performClick();
                        return true;
                    }
                    acc += sweep;
                }
            } else {
                selectedIndex = -1;
                invalidate();
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
