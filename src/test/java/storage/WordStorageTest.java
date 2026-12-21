package storage;

import org.junit.jupiter.api.Test;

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
        for (int length : WordStorage.SUPPORTED_LENGTHS) {
            for (int i = 0; i < 30; i++) {
                String word = storage.getRandomWord(length);
                assertNotNull(word);
                assertEquals(length, word.length());
                assertTrue(storage.isValidWord(word, length));
            }
        }
    }

    @Test
    void selectsSimpleAndHardWordsFromSeparatePools() {
        WordStorage storage = new WordStorage(
                Map.of(5, Set.of("арбуз", "русак")), new Random(0));
        assertEquals("арбуз", storage.getRandomWord(5, WordDifficulty.EASY));
        assertEquals("русак", storage.getRandomWord(5, WordDifficulty.HARD));
    }

    @Test
    void randomWordAlwaysComesFromConfiguredDictionary() {
        List<String> words = List.of("книга", "лампа");
        WordStorage storage = new WordStorage(words, new Random(42));
        for (int i = 0; i < 100; i++) {
            assertTrue(words.contains(storage.getRandomWord()));
        }
    }

    @Test
    void validatesKnownRussianFiveLetterWordsCaseInsensitively() {
        WordStorage storage = new WordStorage(List.of("книга"), new Random(0));
        assertTrue(storage.isValidWord("книга"));
        assertTrue(storage.isValidWord(" КНИГА "));
        assertFalse(storage.isValidWord("неизвестноеслово"));
        assertFalse(storage.isValidWord("xxxxx"));
        assertFalse(storage.isValidWord("книги"));
        assertFalse(storage.isValidWord(null));
    }

    @Test
    void rejectsEmptyOrInvalidDictionaries() {
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of(), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of("слово!"), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of("abcde"), new Random(0)));
    }
}
