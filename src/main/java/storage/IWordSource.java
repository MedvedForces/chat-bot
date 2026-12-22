package storage;

public interface IWordSource {
    String getRandomWord(int length);

    String getRandomWord(int length, WordDifficulty difficulty);

    boolean isValidWord(String word, int length);
}
