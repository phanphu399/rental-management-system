package com.rental.ai.infrastructure;

import java.text.Normalizer;
import java.time.YearMonth;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import com.rental.ai.domain.Intent;
import com.rental.ai.domain.IntentParams;
import com.rental.ai.domain.Interpretation;
import com.rental.ai.domain.NaturalLanguageInterpreterPort;
import com.rental.metering.domain.MeterType;

/**
 * Deterministic, offline Vietnamese/English intent interpreter (Phase 9). The
 * message is diacritic-normalized and matched against a closed keyword set; the
 * match order is CONSUMPTION_ANOMALY, ROOM_CONSUMPTION, ROOM_DEBTORS,
 * BUILDING_REVENUE, OCCUPANCY. No external calls, no stored prompts. Never
 * receives credentials/tokens/cookies.
 */
@Component
public class DeterministicNaturalLanguageInterpreter implements NaturalLanguageInterpreterPort {

    private static final Pattern YEAR_MONTH = Pattern.compile("\\b(\\d{4})[-/.](\\d{1,2})\\b");
    private static final Pattern BUILDING_ID = Pattern.compile("(?:toa nha|building|block)\\s*(?:so)?\\s*(\\d+)");
    private static final Pattern ROOM_ID = Pattern.compile("(?:phong|room)\\s*(?:so)?\\s*(\\d+)");

    private static final String[] ANOMALY = {"bat thuong", "dot bien", "anomaly", "spike", "sudden"};
    private static final String[] CONSUMPTION = {"tieu thu", "consumption", "consume", "chi so", "usage"};
    private static final String[] CONSUMPTION_UNIT = {"dien", "electric", "nuoc", "water"};
    private static final String[] DEBT = {"cong no", "con no", "debt", "no tien", "tien no", "con thieu"};
    private static final String[] REVENUE = {"doanh thu", "revenue"};
    private static final String[] OCCUPANCY = {"lap day", "occupancy", "phong trong", "ty le lap"};

    @Override
    public Interpretation interpret(String message) {
        if (message == null || message.isBlank()) {
            return new Interpretation.Unsupported();
        }
        String text = normalize(message);
        Intent intent = detectIntent(text);
        if (intent == null) {
            return new Interpretation.Unsupported();
        }
        IntentParams params = extractParams(text, intent);
        return new Interpretation.Recognized(intent, params);
    }

    private Intent detectIntent(String text) {
        if (containsAny(text, ANOMALY)) {
            return Intent.CONSUMPTION_ANOMALY;
        }
        if (containsAny(text, CONSUMPTION) || hasUnit(text)) {
            return Intent.ROOM_CONSUMPTION;
        }
        if (containsAny(text, DEBT)) {
            return Intent.ROOM_DEBTORS;
        }
        if (containsAny(text, REVENUE)) {
            return Intent.BUILDING_REVENUE;
        }
        if (containsAny(text, OCCUPANCY)) {
            return Intent.OCCUPANCY;
        }
        return null;
    }

    private boolean hasUnit(String text) {
        for (String unit : CONSUMPTION_UNIT) {
            if (hasWord(text, unit)) {
                return true;
            }
        }
        return false;
    }

    private IntentParams extractParams(String text, Intent intent) {
        Long buildingId = firstNumber(BUILDING_ID, text);
        Long roomId = firstNumber(ROOM_ID, text);
        MeterType meterType = detectMeterType(text);
        YearMonth yearMonth = firstYearMonth(text);
        if (intent == Intent.CONSUMPTION_ANOMALY) {
            return new IntentParams(buildingId, roomId, null, null, yearMonth, meterType);
        }
        return new IntentParams(buildingId, roomId, yearMonth, yearMonth, null, meterType);
    }

    private MeterType detectMeterType(String text) {
        boolean electric = text.contains("dien") || text.contains("electric");
        boolean water = text.contains("nuoc") || text.contains("water");
        if (electric && !water) {
            return MeterType.ELECTRICITY;
        }
        if (water && !electric) {
            return MeterType.WATER;
        }
        return null;
    }

    private boolean containsAny(String text, String[] keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasWord(String text, String word) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(word) + "(?![a-z0-9])").matcher(text).find();
    }

    private Long firstNumber(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Long.valueOf(matcher.group(1)) : null;
    }

    private YearMonth firstYearMonth(String text) {
        Matcher matcher = YEAR_MONTH.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int year = Integer.parseInt(matcher.group(1));
        int month = Integer.parseInt(matcher.group(2));
        if (month < 1 || month > 12 || year < 2000 || year > 2100) {
            return null;
        }
        return YearMonth.of(year, month);
    }

    static String normalize(String message) {
        String decomposed = Normalizer.normalize(message, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
        return decomposed.toLowerCase(Locale.ROOT).trim();
    }
}