package com.rental.common.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

/**
 * Vietnamese currency formatting utilities.
 * Produces standard VN display: 2.762.500 ₫ and written-out amounts.
 */
public final class MoneyFormatter {

    private static final String[] UNITS = {
            "", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"
    };
    private static final String[] TENS = {
            "", "mười", "hai mươi", "ba mươi", "bốn mươi", "năm mươi",
            "sáu mươi", "bảy mươi", "tám mươi", "chín mươi"
    };

    private MoneyFormatter() {
    }

    public static String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        DecimalFormatSymbols syms = new DecimalFormatSymbols();
        syms.setGroupingSeparator('.');
        syms.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0", syms);
        return df.format(amount.stripTrailingZeros()) + " ₫";
    }

    public static String formatVndPlain(BigDecimal amount) {
        if (amount == null) return "0";
        DecimalFormatSymbols syms = new DecimalFormatSymbols();
        syms.setGroupingSeparator('.');
        syms.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0", syms);
        return df.format(amount.stripTrailingZeros());
    }

    public static String toVietnameseWords(BigDecimal amount) {
        if (amount == null || amount.signum() == 0) return "Đồng không chẵn";
        long v = amount.longValue();
        if (v < 0) return "Âm " + toVietnameseWords(BigDecimal.valueOf(-v));
        if (v == 0) return "Đồng không chẵn";
        return readNumber(v) + " đồng chẵn";
    }

    private static String readNumber(long n) {
        if (n == 0) return "không";

        long trieu = n / 1_000_000;
        long nghin = (n % 1_000_000) / 1_000;
        long tram = n % 1_000;

        StringBuilder sb = new StringBuilder();

        if (trieu > 0) {
            sb.append(readHundreds(trieu)).append(" triệu");
        }
        if (nghin > 0) {
            if (sb.length() > 0) sb.append(" ");
            if (nghin == 1) {
                sb.append("một nghìn");
            } else {
                sb.append(readHundreds(nghin)).append(" nghìn");
            }
        }
        if (tram > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(readHundreds(tram));
        }

        return sb.toString();
    }

    private static String readHundreds(long n) {
        int h = (int) (n / 100);
        int remainder = (int) (n % 100);
        int t = remainder / 10;
        int u = remainder % 10;

        StringBuilder sb = new StringBuilder();

        if (h > 0) {
            sb.append(UNITS[h]).append(" trăm");
        }
        if (t > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(TENS[t]);
        }
        if (u > 0) {
            if (sb.length() > 0) {
                if (t == 0 && h > 0) sb.append(" linh");
                sb.append(" ");
            }
            sb.append(UNITS[u]);
        }

        return sb.toString();
    }
}
