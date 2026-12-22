package storage;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class WordRules {
    public static final List<Integer> SUPPORTED_LENGTHS = List.of(4, 5, 6, 7, 8, 9);
    public static final int DEFAULT_LENGTH = 5;
    private static final Pattern RUSSIAN_WORD = Pattern.compile("[а-яё]+");

    private WordRules() {
    }

    public static boolean isValidRussianWord(String word, int length) {
        if (word == null) {
            return false;
        }
        String normalized = word.trim().toLowerCase(Locale.ROOT);
        return normalized.length() == length && RUSSIAN_WORD.matcher(normalized).matches();
    }

    public static String canonicalizeYo(String word) {
        return word.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }
}
