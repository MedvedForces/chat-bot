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

public class WordStorage implements IWordSource {
    public static final List<Integer> SUPPORTED_LENGTHS = WordRules.SUPPORTED_LENGTHS;

    private final Map<Integer, Set<String>> dictionarySets;
    private final Map<Integer, Map<String, String>> displayWords;
    private final Map<Integer, Map<WordDifficulty, List<String>>> difficultyPools;
    private final Set<String> easyWords;
    private final Random random;

    public WordStorage() {
        this(loadResources(), new Random());
    }

    private WordStorage(Resources resources, Random random) {
        this(resources.words(), resources.easyWords(), random);
    }

    public WordStorage(List<String> words, Random random) {
        this(groupByLength(words), Set.of(), random);
    }

    public WordStorage(Map<Integer, Set<String>> words, Random random) {
        this(words, Set.of(), random);
    }

    public WordStorage(Map<Integer, Set<String>> words, Set<String> easyWords, Random random) {
        Objects.requireNonNull(words, "words");
        this.random = Objects.requireNonNull(random, "random");
        Objects.requireNonNull(easyWords, "easyWords");
        this.easyWords = easyWords.stream().map(String::trim).map(WordRules::canonicalizeYo)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        Map<Integer, Set<String>> cachedWordSets = new HashMap<>();
        Map<Integer, Map<String, String>> cachedDisplayWords = new HashMap<>();
        Map<Integer, Map<WordDifficulty, List<String>>> cachedPools = new HashMap<>();
        words.forEach((length, set) -> {
            if (length == null || !WordRules.SUPPORTED_LENGTHS.contains(length)
                    || set == null || set.isEmpty()
                    || set.stream().anyMatch(word -> !WordRules.isValidRussianWord(word, length))) {
                throw new IllegalArgumentException("Словарь должен содержать русские слова нужной длины");
            }
            Map<String, String> displays = new HashMap<>();
            set.stream().map(String::trim).forEach(word -> {
                String canonical = WordRules.canonicalizeYo(word);
                String display = word.toLowerCase(Locale.ROOT);
                displays.merge(canonical, display, (existing, candidate) ->
                        candidate.indexOf('ё') >= 0 ? candidate : existing);
            });
            List<String> all = set.stream().map(String::trim).map(WordRules::canonicalizeYo)
                    .distinct().sorted().toList();
            List<String> easy = all.stream().filter(this.easyWords::contains).toList();
            List<String> hard = all.stream().filter(word -> !this.easyWords.contains(word)).toList();
            Map<WordDifficulty, List<String>> pools = Map.of(
                    WordDifficulty.EASY, easy,
                    WordDifficulty.NORMAL, all,
                    WordDifficulty.HARD, hard);
            cachedWordSets.put(length, Set.copyOf(all));
            cachedDisplayWords.put(length, Map.copyOf(displays));
            cachedPools.put(length, pools);
        });
        if (cachedWordSets.isEmpty()) {
            throw new IllegalArgumentException("Словари не должны быть пустыми");
        }
        this.dictionarySets = Map.copyOf(cachedWordSets);
        this.displayWords = Map.copyOf(cachedDisplayWords);
        this.difficultyPools = Map.copyOf(cachedPools);
    }

    @Override
    public String getRandomWord(int length, WordDifficulty difficulty) {
        Objects.requireNonNull(difficulty, "difficulty");
        List<String> pool = difficultyPools.getOrDefault(length, Map.of()).getOrDefault(difficulty, List.of());
        if (pool.isEmpty()) {
            throw new IllegalArgumentException("Для длины " + length + " нет слов уровня " + difficulty);
        }
        return randomFrom(pool);
    }

    @Override
    public boolean isValidWord(String word, int length) {
        if (!WordRules.isValidRussianWord(word, length)) {
            return false;
        }
        return dictionarySets.getOrDefault(length, Set.of())
                .contains(WordRules.canonicalizeYo(word.trim()));
    }

    @Override
    public String getDisplayWord(int length, String word) {
        if (word == null) {
            return null;
        }
        String canonical = WordRules.canonicalizeYo(word.trim());
        return displayWords.getOrDefault(length, Map.of()).getOrDefault(canonical, canonical);
    }

    private String randomFrom(List<String> pool) {
        return pool.get(random.nextInt(pool.size()));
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

    private static Resources loadResources() {
        Map<Integer, Set<String>> loaded = new HashMap<>();
        for (int length : WordRules.SUPPORTED_LENGTHS) {
            String resource = "/dictionaries/" + length + "letters.txt";
            loaded.put(length, readWords(resource));
        }
        Set<String> easyWords = readWords("/dictionaries/easy-words.txt");
        return new Resources(loaded, easyWords);
    }

    private static Set<String> readWords(String resource) {
        InputStream stream = WordStorage.class.getResourceAsStream(resource);
        if (stream == null) {
            throw new IllegalStateException("Не найден ресурс " + resource);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            Set<String> words = new HashSet<>();
            reader.lines().map(String::trim).map(word -> word.toLowerCase(Locale.ROOT))
                    .filter(word -> !word.isEmpty()).forEach(words::add);
            return words;
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось прочитать " + resource, exception);
        }
    }

    private record Resources(Map<Integer, Set<String>> words, Set<String> easyWords) {
    }
}
