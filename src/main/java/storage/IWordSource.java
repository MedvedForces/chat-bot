package storage;

public interface IWordSource {
    String getRandomWord(int length);

    default String getRandomWord(int length, WordDifficulty difficulty) {
        return getRandomWord(length);
    }

    boolean isValidWord(String word, int length);
}
