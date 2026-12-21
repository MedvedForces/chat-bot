package storage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

public class WordStorage implements IWordSource {
    private static final Pattern RUSSIAN_WORD = Pattern.compile("[а-яё]+");
    private static final Set<String> EASY_WORDS = Set.of(
            "арбуз", "белка", "берег", "билет", "блюдо", "ветер", "вилка",
            "вишня", "волна", "время", "груша", "дверь", "доска", "домик", "дорога",
            "жираф", "зебра", "зеркало", "зима", "игра", "карандаш", "карта", "касса",
            "книга", "кошка", "кресло", "лампа", "лимон", "ложка", "машина", "медведь",
            "молоко", "мостик", "облако", "огонь", "окно", "орёл", "осень", "пальто",
            "песок", "письмо", "плита", "поезд", "птица", "ручка", "рыба", "сапог",
            "сахар", "солнце", "стена", "стол", "трава", "утро", "флаг", "хлеб",
            "цветок", "чайник", "школа", "яблоко"
    );
    public static final List<Integer> SUPPORTED_LENGTHS = List.of(4, 5, 6, 7, 8, 9);

    private final Map<Integer, Set<String>> dictionaries;
    private final Random random;

    public WordStorage() {
        this(loadDictionaries(), new Random());
    }

    public WordStorage(List<String> words, Random random) {
        this(groupByLength(words), random);
    }

    public WordStorage(Map<Integer, Set<String>> dictionaries, Random random) {
        this.random = Objects.requireNonNull(random, "random");
        Objects.requireNonNull(dictionaries, "dictionaries");
        Map<Integer, Set<String>> validated = new HashMap<>();
        dictionaries.forEach((length, words) -> {
            if (length == null || length < 1 || words == null || words.isEmpty()
                    || words.stream().anyMatch(word -> word == null || word.length() != length
                    || !RUSSIAN_WORD.matcher(word).matches())) {
                throw new IllegalArgumentException("Словарь должен содержать русские слова нужной длины");
            }
            validated.put(length, Set.copyOf(words));
        });
        if (validated.isEmpty()) {
            throw new IllegalArgumentException("Словари не должны быть пустыми");
        }
        this.dictionaries = Map.copyOf(validated);
    }

    @Override
    public String getRandomWord(int length) {
        List<String> words = dictionaryFor(length).stream().sorted().toList();
        return words.get(random.nextInt(words.size()));
    }

    @Override
    public String getRandomWord(int length, WordDifficulty difficulty) {
        Objects.requireNonNull(difficulty, "difficulty");
        Set<String> words = dictionaryFor(length);
        List<String> filtered = words.stream().sorted()
                .filter(word -> switch (difficulty) {
                    case EASY -> EASY_WORDS.contains(word);
                    case NORMAL -> true;
                    case HARD -> !EASY_WORDS.contains(word);
                })
                .toList();
        if (filtered.isEmpty()) {
            throw new IllegalArgumentException("Для длины " + length + " нет слов уровня " + difficulty);
        }
        return filtered.get(random.nextInt(filtered.size()));
    }

    @Override
    public boolean isValidWord(String word, int length) {
        if (word == null) {
            return false;
        }
        String normalized = word.trim().toLowerCase(Locale.ROOT);
        return normalized.length() == length && RUSSIAN_WORD.matcher(normalized).matches()
                && dictionaries.getOrDefault(length, Set.of()).contains(normalized);
    }

    public String getRandomWord() {
        return getRandomWord(5);
    }

    public boolean isValidWord(String word) {
        return isValidWord(word, 5);
    }

    private Set<String> dictionaryFor(int length) {
        Set<String> words = dictionaries.get(length);
        if (words == null || words.isEmpty()) {
            throw new IllegalArgumentException("Нет словаря для длины " + length);
        }
        return words;
    }

    private static Map<Integer, Set<String>> groupByLength(List<String> words) {
        Objects.requireNonNull(words, "words");
        Map<Integer, Set<String>> result = new HashMap<>();
        for (String word : words) {
            if (word == null) {
                throw new IllegalArgumentException("Словарь не должен содержать null");
            }
            result.computeIfAbsent(word.length(), ignored -> new HashSet<>()).add(word);
        }
        return result;
    }

    private static Map<Integer, Set<String>> loadDictionaries() {
        Map<Integer, Set<String>> loaded = new HashMap<>();
        for (int length : SUPPORTED_LENGTHS) {
            String resource = "/dictionaries/" + length + "letters.txt";
            InputStream stream = WordStorage.class.getResourceAsStream(resource);
            if (stream == null) {
                throw new IllegalStateException("Не найден ресурс " + resource);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                Set<String> words = new HashSet<>();
                reader.lines().map(String::trim).map(word -> word.toLowerCase(Locale.ROOT))
                        .filter(word -> !word.isEmpty()).forEach(words::add);
                loaded.put(length, words);
            } catch (IOException exception) {
                throw new IllegalStateException("Не удалось прочитать " + resource, exception);
            }
        }
        return loaded;
    }
}
