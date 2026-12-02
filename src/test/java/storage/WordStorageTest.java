package storage;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WordStorageTest {
    @Test
    void loadsProjectDictionaryFromResources() {
        WordStorage storage = new WordStorage();
        for (int i = 0; i < 500; i++) {
            String word = storage.getRandomWord();
            assertNotNull(word);
            assertEquals(5, word.length());
            assertTrue(storage.isValidWord(word));
        }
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
                () -> new WordStorage(List.of("тест"), new Random(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new WordStorage(List.of("abcde"), new Random(0)));
    }
}
