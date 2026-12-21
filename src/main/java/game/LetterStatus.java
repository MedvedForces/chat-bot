package game;

public enum LetterStatus {
    CORRECT_POSITION,
    PRESENT,
    ABSENT;

    public String marker(char letter) {
        return switch (this) {
            case CORRECT_POSITION -> "[" + letter + "]";
            case PRESENT -> "(" + letter + ")";
            case ABSENT -> "_";
        };
    }
}
