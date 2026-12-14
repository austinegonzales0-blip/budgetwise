package com.example.utils;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import com.example.R;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CategoryCatalog {

    public static final String FOOD_AND_DRINKS = "Food and Drinks";
    public static final String TRANSPORTATION = "Transportation";
    public static final String EDUCATION = "Education";
    public static final String BILLS_AND_UTILITIES = "Bills and Utilities";
    public static final String SHOPPING = "Shopping";
    public static final String HEALTHCARE = "Healthcare";
    public static final String ENTERTAINMENT = "Entertainment";
    public static final String SAVINGS = "Savings";
    public static final String OTHER = "Other";
    public static final String SALARY_INCOME = "Salary & Income";

    private static final List<String> EXPENSE_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
        FOOD_AND_DRINKS,
        TRANSPORTATION,
        EDUCATION,
        BILLS_AND_UTILITIES,
        SHOPPING,
        HEALTHCARE,
        ENTERTAINMENT,
        SAVINGS,
        OTHER
    ));

    private static final List<String> ALL_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
        FOOD_AND_DRINKS,
        TRANSPORTATION,
        EDUCATION,
        BILLS_AND_UTILITIES,
        SHOPPING,
        HEALTHCARE,
        ENTERTAINMENT,
        SAVINGS,
        OTHER,
        SALARY_INCOME
    ));

    private CategoryCatalog() {
    }

    public static List<String> getExpenseCategories() {
        return EXPENSE_CATEGORIES;
    }

    public static List<String> getAllCategories() {
        return ALL_CATEGORIES;
    }

    @DrawableRes
    public static int getCategoryIcon(String category) {
        if (category == null) return R.drawable.ic_cat_other;
        switch (category) {
            case FOOD_AND_DRINKS:
                return R.drawable.ic_cat_food;
            case TRANSPORTATION:
                return R.drawable.ic_cat_transport;
            case EDUCATION:
                return R.drawable.ic_cat_education;
            case BILLS_AND_UTILITIES:
                return R.drawable.ic_cat_bills;
            case SHOPPING:
                return R.drawable.ic_cat_shopping;
            case HEALTHCARE:
                return R.drawable.ic_cat_health;
            case ENTERTAINMENT:
                return R.drawable.ic_cat_entertainment;
            case SAVINGS:
                return R.drawable.ic_cat_savings;
            case SALARY_INCOME:
                return R.drawable.ic_income;
            default:
                return R.drawable.ic_cat_other;
        }
    }

    @ColorInt
    public static int getCategoryColor(String category) {
        if (category == null) return 0xFF64748B;
        switch (category) {
            case FOOD_AND_DRINKS:
                return 0xFFEA580C; // Warm Orange
            case TRANSPORTATION:
                return 0xFF2563EB; // Royal Blue
            case EDUCATION:
                return 0xFF7C3AED; // Violet
            case BILLS_AND_UTILITIES:
                return 0xFF0891B2; // Cyan
            case SHOPPING:
                return 0xFFDB2777; // Rose
            case HEALTHCARE:
                return 0xFFDC2626; // Crimson
            case ENTERTAINMENT:
                return 0xFFD97706; // Amber
            case SAVINGS:
                return 0xFF20B486; // Emerald
            case SALARY_INCOME:
                return 0xFF16A34A; // Income Green
            default:
                return 0xFF475569; // Slate
        }
    }
}
