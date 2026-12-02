package storage; 

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

public class WordStorage {
    private final List<String> dictionary;
    private final Random random;

    public WordStorage() {
        this(loadDictionary(), new Random());
    }

    public WordStorage(List<String> dictionary, Random random) {
        Objects.requireNonNull(dictionary, "dictionary");
        this.random = Objects.requireNonNull(random, "random");
        if (dictionary.isEmpty() || dictionary.stream().anyMatch(word ->
                word == null || word.length() != 5 || !word.matches("[а-яё]{5}"))) {
            throw new IllegalArgumentException("Словарь должен содержать русские слова из 5 букв");
        }
        this.dictionary = List.copyOf(dictionary);
    }

    private static List<String> loadDictionary() {
        InputStream stream = WordStorage.class.getResourceAsStream("/dictionaries/5letters.txt");
        if (stream == null) {
            throw new IllegalStateException("Не найден ресурс dictionaries/5letters.txt");
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(word -> !word.isEmpty())
                    .map(word -> word.toLowerCase(Locale.ROOT))
                    .distinct()
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось прочитать dictionaries/5letters.txt", exception);
        }
    }

    public String getRandomWord() {
        return dictionary.get(random.nextInt(dictionary.size()));
    }

    public boolean isValidWord(String word) {
        if (word == null) {
            return false;
        }
        String normalized = word.trim().toLowerCase(Locale.ROOT);
        return normalized.length() == 5 && normalized.matches("[а-яё]{5}")
                && dictionary.contains(normalized);
    }
}
