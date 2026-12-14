package com.example.utils;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class CurrencyFormatter {

    private static final Map<String, String> CURRENCY_SYMBOLS = new LinkedHashMap<>();

    static {
        CURRENCY_SYMBOLS.put("PHP", "₱");
        CURRENCY_SYMBOLS.put("USD", "$");
        CURRENCY_SYMBOLS.put("EUR", "€");
        CURRENCY_SYMBOLS.put("GBP", "£");
        CURRENCY_SYMBOLS.put("JPY", "¥");
        CURRENCY_SYMBOLS.put("CAD", "CA$");
        CURRENCY_SYMBOLS.put("AUD", "A$");
        CURRENCY_SYMBOLS.put("INR", "₹");
        CURRENCY_SYMBOLS.put("SGD", "S$");
    }

    private CurrencyFormatter() {
    }

    public static String[] getSupportedCurrencyCodes() {
        return CURRENCY_SYMBOLS.keySet().toArray(new String[0]);
    }

    public static String[] getSupportedCurrencyLabels() {
        String[] codes = getSupportedCurrencyCodes();
        String[] labels = new String[codes.length];
        for (int i = 0; i < codes.length; i++) {
            labels[i] = codes[i] + " (" + CURRENCY_SYMBOLS.get(codes[i]) + ")";
        }
        return labels;
    }

    public static String getSymbol(String currencyCode) {
        String symbol = CURRENCY_SYMBOLS.get(currencyCode);
        return symbol != null ? symbol : "₱";
    }

    public static String format(double amount, String currencyCode) {
        String symbol = getSymbol(currencyCode);
        boolean isNegative = amount < 0;
        double abs = Math.abs(amount);

        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        String pattern = "JPY".equals(currencyCode) ? "#,##0" : "#,##0.00";
        DecimalFormat df = new DecimalFormat(pattern, symbols);
        String formatted = df.format(abs);
        return (isNegative ? "-" : "") + symbol + formatted;
    }

    public static String formatCompact(double amount, String currencyCode) {
        String symbol = getSymbol(currencyCode);
        double abs = Math.abs(amount);
        String prefix = amount < 0 ? "-" + symbol : symbol;
        if (abs >= 1_000_000) {
            return String.format(Locale.US, "%s%.1fM", prefix, abs / 1_000_000.0);
        } else if (abs >= 1_000) {
            return String.format(Locale.US, "%s%.1fk", prefix, abs / 1_000.0);
        }
        return format(amount, currencyCode);
    }
}
