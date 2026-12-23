package storage;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import storage.WordDifficulty;

import static org.junit.jupiter.api.Assertions.*;

class WordStorageTest {
    @Test
    void loadsProjectDictionaryFromResources() {
        WordStorage storage = new WordStorage();
        assertNull(WordStorage.class.getResource("/dictionary.txt"));
        for (int length : WordStorage.SUPPORTED_LENGTHS) {
            for (int i = 0; i < 30; i++) {
                String word = storage.getRandomWord(length, WordDifficulty.NORMAL);
                assertNotNull(word);
                assertEquals(length, word.length());
                assertTrue(storage.isValidWord(word, length));
            }
        }
    }

    @Test
    void selectsSimpleAndHardWordsFromSeparatePools() {
        WordStorage storage = new WordStorage(
                Map.of(5, Set.of("арбуз", "русак")), Set.of("арбуз"), new Random(0));
        assertEquals("арбуз", storage.getRandomWord(5, WordDifficulty.EASY));
        assertEquals("русак", storage.getRandomWord(5, WordDifficulty.HARD));
    }

    @Test
    void everySupportedLengthHasEasyAndHardWordsInProjectDictionaries() {
        WordStorage storage = new WordStorage();
        for (int length : WordRules.SUPPORTED_LENGTHS) {
            String easy = storage.getRandomWord(length, WordDifficulty.EASY);
            String hard = storage.getRandomWord(length, WordDifficulty.HARD);
            assertEquals(length, easy.length());
            assertEquals(length, hard.length());
            assertTrue(storage.isValidWord(easy, length));
            assertTrue(storage.isValidWord(hard, length));
        }
    }

    @Test
    void easyWordResourceContainsMultipleValidWordsForLongLengths() throws Exception {
        WordStorage storage = new WordStorage();
        var resource = WordStorageTest.class.getResourceAsStream("/dictionaries/easy-words.txt");
        assertNotNull(resource);
        List<String> easyWords;
        try (resource) {
            easyWords = new String(resource.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
        for (int length : List.of(7, 8, 9)) {
            List<String> wordsOfLength = easyWords.stream()
                    .filter(word -> word.length() == length).toList();
            assertTrue(wordsOfLength.size() >= 2,
                    "Expected multiple easy words for length " + length);
            assertTrue(wordsOfLength.stream().allMatch(word -> storage.isValidWord(word, length)),
                    "All easy words must exist in dictionary for length " + length);
        }
    }

    @Test
    void randomWordAlwaysComesFromConfiguredDictionary() {
        List<String> words = List.of("книга", "лампа");
        WordStorage storage = new WordStorage(words, new Random(42));
        for (int i = 0; i < 100; i++) {
            assertTrue(words.contains(storage.getRandomWord(5, WordDifficulty.NORMAL)));
        }
    }

    @Test
    void validatesKnownRussianFiveLetterWordsCaseInsensitively() {
        WordStorage storage = new WordStorage(List.of("книга"), new Random(0));
        assertTrue(storage.isValidWord("книга", 5));
        assertTrue(storage.isValidWord(" КНИГА ", 5));
        assertFalse(storage.isValidWord("неизвестноеслово", 5));
        assertFalse(storage.isValidWord("xxxxx", 5));
        assertFalse(storage.isValidWord("книги", 5));
        assertFalse(storage.isValidWord(null, 5));
    }

    @Test
    void acceptsYoWhenDictionaryStoresTheCanonicalEVariant() {
        WordStorage storage = new WordStorage(List.of("орел"), new Random(0));
        assertTrue(storage.isValidWord("орёл", 4));
    }

    @Test
    void prefersYoSpellingWhenDictionaryContainsBothCanonicalVariants() {
        WordStorage storage = new WordStorage(Map.of(4, Set.of("орел", "орёл")), new Random(0));
        assertEquals("орёл", storage.getDisplayWord(4, "орел"));
    }

    @Test
    void projectDictionaryPreservesYoSpellingForDisplay() {
        WordStorage storage = new WordStorage();
        assertEquals("орёл", storage.getDisplayWord(4, "орел"));
    }

    @Test
    void rejectsEmptyOrInvalidDictionaries() {
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of(), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of("слово!"), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of("abcde"), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(Map.of(3, Set.of("кот")), new Random(0)));
    }
}
