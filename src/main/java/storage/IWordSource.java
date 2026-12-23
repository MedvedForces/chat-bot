package storage;

public interface IWordSource {
    String getRandomWord(int length, WordDifficulty difficulty);

    boolean isValidWord(String word, int length);

    default String getDisplayWord(int length, String word) {
        return WordRules.canonicalizeYo(word);
    }
}
