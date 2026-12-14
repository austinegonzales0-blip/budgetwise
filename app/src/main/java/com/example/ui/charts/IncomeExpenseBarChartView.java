package com.example.ui.charts;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.example.R;
import com.example.utils.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class IncomeExpenseBarChartView extends View {

    public static class BarGroup {
        public final String label;
        public final double income;
        public final double expense;

        public BarGroup(String label, double income, double expense) {
            this.label = label;
            this.income = income;
            this.expense = expense;
        }
    }

    private final List<BarGroup> groups = new ArrayList<>();
    private final Paint incomePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint expensePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private String currencyCode = "PHP";
    private float animProgress = 1f;

    public IncomeExpenseBarChartView(Context context) {
        super(context);
        init(context);
    }

    public IncomeExpenseBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public IncomeExpenseBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        incomePaint.setColor(ContextCompat.getColor(context, R.color.bw_income));
        expensePaint.setColor(ContextCompat.getColor(context, R.color.bw_expense));
        gridPaint.setColor(ContextCompat.getColor(context, R.color.bw_outline));
        gridPaint.setStrokeWidth(1.5f);

        labelPaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.bw_text_secondary));
        valuePaint.setTextAlign(Paint.Align.LEFT);
    }

    public void setData(List<BarGroup> newGroups, String currencyCode) {
        this.groups.clear();
        if (newGroups != null) this.groups.addAll(newGroups);
        this.currencyCode = currencyCode != null ? currencyCode : "PHP";

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(500);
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

        if (groups.isEmpty()) {
            labelPaint.setTextSize(14f * density);
            canvas.drawText("No comparison data yet", w / 2f, h / 2f, labelPaint);
            return;
        }

        double maxVal = 1.0;
        for (BarGroup g : groups) {
            maxVal = Math.max(maxVal, Math.max(g.income, g.expense));
        }

        float topPad = 28f * density;
        float bottomPad = 30f * density;
        float leftPad = 52f * density;
        float rightPad = 16f * density;
        float chartH = Math.max(40f, h - topPad - bottomPad);
        float chartW = Math.max(40f, w - leftPad - rightPad);

        // Legend at top
        labelPaint.setTextSize(11f * density);
        float legY = 14f * density;
        canvas.drawCircle(leftPad + 6f * density, legY - 4f * density, 5f * density, incomePaint);
        valuePaint.setTextSize(11f * density);
        canvas.drawText("Income", leftPad + 16f * density, legY, valuePaint);
        canvas.drawCircle(leftPad + 76f * density, legY - 4f * density, 5f * density, expensePaint);
        canvas.drawText("Expense", leftPad + 86f * density, legY, valuePaint);

        // Horizontal grid lines (0, 50%, 100%)
        valuePaint.setTextSize(10f * density);
        for (int i = 0; i <= 2; i++) {
            float frac = i / 2f;
            float y = topPad + chartH * (1f - frac);
            canvas.drawLine(leftPad, y, w - rightPad, y, gridPaint);
            canvas.drawText(
                CurrencyFormatter.formatCompact(maxVal * frac, currencyCode),
                4f * density,
                y + 3f * density,
                valuePaint
            );
        }

        float groupW = chartW / groups.size();
        float barW = Math.min(20f * density, groupW * 0.28f);
        float gap = 4f * density;
        float corner = 6f * density;

        for (int i = 0; i < groups.size(); i++) {
            BarGroup g = groups.get(i);
            float centerX = leftPad + groupW * i + groupW / 2f;

            float incH = (float) ((g.income / maxVal) * chartH) * animProgress;
            float expH = (float) ((g.expense / maxVal) * chartH) * animProgress;

            float baseLine = topPad + chartH;
            if (incH > 0) {
                barRect.set(centerX - barW - gap / 2f, baseLine - incH, centerX - gap / 2f, baseLine);
                canvas.drawRoundRect(barRect, corner, corner, incomePaint);
            }
            if (expH > 0) {
                barRect.set(centerX + gap / 2f, baseLine - expH, centerX + barW + gap / 2f, baseLine);
                canvas.drawRoundRect(barRect, corner, corner, expensePaint);
            }

            canvas.drawText(g.label, centerX, h - 8f * density, labelPaint);
        }
    }
}
