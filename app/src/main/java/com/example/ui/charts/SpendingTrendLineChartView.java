package com.example.ui.charts;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.R;
import com.example.utils.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class SpendingTrendLineChartView extends View {

    public static class Point {
        public final String label;
        public final double amount;

        public Point(String label, double amount) {
            this.label = label;
            this.amount = amount;
        }
    }

    private final List<Point> points = new ArrayList<>();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private String currencyCode = "PHP";
    private float animProgress = 1f;

    public SpendingTrendLineChartView(Context context) {
        super(context);
        init(context);
    }

    public SpendingTrendLineChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SpendingTrendLineChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        int secondary = ContextCompat.getColor(context, R.color.bw_secondary);
        linePaint.setColor(secondary);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        dotPaint.setColor(secondary);
        dotPaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(ContextCompat.getColor(context, R.color.bw_outline));
        gridPaint.setStrokeWidth(1.5f);

        labelPaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        axisPaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        axisPaint.setTextAlign(Paint.Align.LEFT);
    }

    public void setData(List<Point> newPoints, String currencyCode) {
        this.points.clear();
        if (newPoints != null) this.points.addAll(newPoints);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(550);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            animProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float density = getResources().getDisplayMetrics().density;

        if (points.isEmpty()) {
            labelPaint.setTextSize(14f * density);
            canvas.drawText("Add transactions to see spending trends", w / 2f, h / 2f, labelPaint);
            return;
        }

        linePaint.setStrokeWidth(3f * density);
        double maxVal = 1.0;
        for (Point p : points) {
            maxVal = Math.max(maxVal, p.amount);
        }

        float topPad = 16f * density;
        float bottomPad = 28f * density;
        float leftPad = 52f * density;
        float rightPad = 16f * density;
        float chartH = Math.max(40f, h - topPad - bottomPad);
        float chartW = Math.max(40f, w - leftPad - rightPad);

        axisPaint.setTextSize(10f * density);
        for (int i = 0; i <= 2; i++) {
            float frac = i / 2f;
            float y = topPad + chartH * (1f - frac);
            canvas.drawLine(leftPad, y, w - rightPad, y, gridPaint);
            canvas.drawText(
                CurrencyFormatter.formatCompact(maxVal * frac, currencyCode),
                4f * density,
                y + 3f * density,
                axisPaint
            );
        }

        linePath.reset();
        fillPath.reset();

        int n = points.size();
        float stepX = n > 1 ? chartW / (n - 1) : 0f;
        float baseLine = topPad + chartH;

        int secondary = ContextCompat.getColor(getContext(), R.color.bw_secondary);
        fillPaint.setShader(new LinearGradient(
            0, topPad, 0, baseLine,
            (secondary & 0x00FFFFFF) | 0x44000000,
            (secondary & 0x00FFFFFF) | 0x05000000,
            Shader.TileMode.CLAMP
        ));

        labelPaint.setTextSize(10.5f * density);
        for (int i = 0; i < n; i++) {
            Point pt = points.get(i);
            float x = n > 1 ? leftPad + i * stepX : leftPad + chartW / 2f;
            float y = baseLine - (float) ((pt.amount / maxVal) * chartH) * animProgress;
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, baseLine);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            if (i == n - 1) {
                fillPath.lineTo(x, baseLine);
                fillPath.close();
            }
        }

        if (n > 1) {
            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(linePath, linePaint);
        }

        int labelStep = Math.max(1, n / 5);
        for (int i = 0; i < n; i++) {
            Point pt = points.get(i);
            float x = n > 1 ? leftPad + i * stepX : leftPad + chartW / 2f;
            float y = baseLine - (float) ((pt.amount / maxVal) * chartH) * animProgress;
            canvas.drawCircle(x, y, 4f * density, dotPaint);
            if (i % labelStep == 0 || i == n - 1) {
                canvas.drawText(pt.label, x, h - 8f * density, labelPaint);
            }
        }
    }
}
