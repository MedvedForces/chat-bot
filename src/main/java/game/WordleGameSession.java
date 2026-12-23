package game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import storage.IWordSource;
import storage.WordDifficulty;
import storage.WordRules;

public class WordleGameSession {
    public static final int MAX_ATTEMPTS = 6;
    public static final List<Integer> SUPPORTED_LENGTHS = WordRules.SUPPORTED_LENGTHS;
    private static final Map<String, Command> COMMANDS = Map.of(
            "\\help", Command.HELP,
            "\\new", Command.NEW_GAME,
            "\\hint", Command.HINT,
            "\\exit", Command.EXIT,
            "\\level", Command.LEVEL,
            "\\difficulty", Command.DIFFICULTY,
            "exit", Command.EXIT
    );

    public static final String WELCOME_MESSAGE = "Привет! Я бот для игры в Wordle.\n" +
            "Угадай слово за " + MAX_ATTEMPTS + " попыток.\n" +
            "Подсказки: [буква] на месте, (буква) есть в слове, _ нет в слове.\n" +
            "Команда \\hint открывает случайную букву и тратит одну попытку.\n" +
            "Перед первой игрой выбери длину: введи число от " + WordRules.supportedLengthRange() +
            ". По умолчанию — " + WordRules.DEFAULT_LENGTH + " букв " +
            "(нажми Enter или сразу введи слово нужной длины).\n" +
            "Команды: \\help, \\new, \\hint, \\level " + WordRules.supportedLengthDescription() +
            ", \\difficulty easy|normal|hard, \\exit.\n" +
            "После завершения игры можно сразу ввести догадку для новой игры.";

    private final IWordSource wordSource;
    private final Random random;
    private final Set<Integer> hintedPositions = new HashSet<>();
    private String secretWord;
    private int attemptsLeft;
    private int wordLength = WordRules.DEFAULT_LENGTH;
    private WordDifficulty wordDifficulty = WordDifficulty.NORMAL;
    private boolean isGameOver;
    private boolean awaitingInitialLengthChoice = true;

    public WordleGameSession(IWordSource wordSource) {
        this(wordSource, new Random());
    }

    WordleGameSession(IWordSource wordSource, Random random) {
        this.wordSource = Objects.requireNonNull(wordSource, "wordSource");
        this.random = Objects.requireNonNull(random, "random");
        startNewGame();
    }

    public void startNewGame() {
        startNewGame(wordSource.getRandomWord(wordLength, wordDifficulty));
    }

    private void startNewGame(String newSecretWord) {
        this.secretWord = newSecretWord;
        this.attemptsLeft = MAX_ATTEMPTS;
        this.isGameOver = false;
        this.hintedPositions.clear();
    }

    public String getWelcomeMessage() {
        return WELCOME_MESSAGE;
    }

    public String processInput(String input) {
        return processTurn(input).message();
    }

    public TurnResult processTurn(String input) {
        if (input == null) {
            return result(GameOutcome.INVALID_INPUT, "Пожалуйста, введите слово.");
        }
        String trimmed = input.trim().toLowerCase(Locale.ROOT);
        ParsedCommand parsed = parseCommand(trimmed);
        if (parsed != null) {
            return processCommand(parsed.command(), parsed.argument());
        }
        if (awaitingInitialLengthChoice) {
            if (trimmed.isEmpty()) {
                awaitingInitialLengthChoice = false;
                startNewGame();
                return result(GameOutcome.NEW_GAME, "По умолчанию выбрано " + WordRules.DEFAULT_LENGTH +
                        " букв. Игра началась!");
            }
            if (isLengthSelection(trimmed)) {
                return changeLength(trimmed);
            }
            if (WordRules.isValidRussianWord(trimmed, WordRules.DEFAULT_LENGTH)) {
                awaitingInitialLengthChoice = false;
            } else {
                return result(GameOutcome.INVALID_INPUT,
                        "Выбери длину слова числом от " + WordRules.supportedLengthRange()
                                + " или оставь пустой ввод для " + WordRules.DEFAULT_LENGTH + " букв.");
            }
        }
        if (trimmed.startsWith("\\")) {
            return result(GameOutcome.INVALID_INPUT, "Неизвестная команда. Введи \\help для списка команд.");
        }
        if (isGameOver) {
            startNewGame();
        }
        if (!WordRules.isValidRussianWord(trimmed, wordLength)) {
            return result(GameOutcome.INVALID_INPUT,
                    "Слово должно состоять ровно из " + wordLength + " русских букв.");
        }
        if (!wordSource.isValidWord(trimmed, wordLength)) {
            return result(GameOutcome.UNKNOWN_WORD, "Я не знаю такого слова. Попробуй другое:");
        }

        attemptsLeft--;
        String feedback = evaluateGuess(trimmed, secretWord);
        if (WordRules.canonicalizeYo(trimmed).equals(WordRules.canonicalizeYo(secretWord))) {
            isGameOver = true;
            return result(GameOutcome.WON, "Поздравляю! Ты угадал слово: " + displayedSecretWord() +
                    ". Введи \\new или сразу догадку для следующей игры.");
        }
        if (attemptsLeft == 0) {
            isGameOver = true;
            return result(GameOutcome.LOST, "Результат:\n" + feedback + "\nПопытки закончились. Я загадал слово: " +
                    displayedSecretWord() + ". Введи \\new или сразу догадку для следующей игры.");
        }
        return result(GameOutcome.CONTINUE, "Результат:\n" + feedback + "\nОсталось попыток: " + attemptsLeft);
    }

    private TurnResult processCommand(Command command, String argument) {
        return switch (command) {
            case HELP -> result(GameOutcome.HELP, getWelcomeMessage());
            case NEW_GAME -> {
                awaitingInitialLengthChoice = false;
                startNewGame();
                yield result(GameOutcome.NEW_GAME, "Начата новая игра: " + wordLength + " букв, сложность " +
                        wordDifficulty.name().toLowerCase(Locale.ROOT) + ". Введи слово:");
            }
            case HINT -> giveHint();
            case LEVEL -> changeLength(argument);
            case DIFFICULTY -> changeWordDifficulty(argument);
            case EXIT -> result(GameOutcome.EXIT, "До свидания!");
        };
    }

    private TurnResult changeLength(String value) {
        try {
            int requestedLength = Integer.parseInt(value);
            if (!SUPPORTED_LENGTHS.contains(requestedLength)) {
                return result(GameOutcome.INVALID_INPUT,
                        "Длина должна быть от " + WordRules.supportedLengthRange() + " букв.");
            }
            String newSecretWord;
            try {
                newSecretWord = wordSource.getRandomWord(requestedLength, wordDifficulty);
            } catch (IllegalArgumentException exception) {
                return result(GameOutcome.INVALID_INPUT, "Для этой длины нет словаря.");
            }
            wordLength = requestedLength;
            awaitingInitialLengthChoice = false;
            startNewGame(newSecretWord);
            return result(GameOutcome.LENGTH_CHANGED,
                    "Установлена длина " + wordLength + ". Новая игра началась, введи слово:");
        } catch (NumberFormatException exception) {
            return result(GameOutcome.INVALID_INPUT,
                    "Используй команду \\level с числом от " + WordRules.supportedLengthRange() + ".");
        }
    }

    private TurnResult changeWordDifficulty(String value) {
        WordDifficulty requestedDifficulty = switch (value) {
            case "easy", "простая" -> WordDifficulty.EASY;
            case "normal", "обычная" -> WordDifficulty.NORMAL;
            case "hard", "сложная" -> WordDifficulty.HARD;
            default -> null;
        };
        if (requestedDifficulty == null) {
            return result(GameOutcome.INVALID_INPUT, "Сложность: easy, normal или hard.");
        }
        String newSecretWord;
        try {
            newSecretWord = wordSource.getRandomWord(wordLength, requestedDifficulty);
        } catch (IllegalArgumentException exception) {
            return result(GameOutcome.INVALID_INPUT, "Для этой длины пока нет слов такого уровня.");
        }
        wordDifficulty = requestedDifficulty;
        awaitingInitialLengthChoice = false;
        startNewGame(newSecretWord);
        return result(GameOutcome.DIFFICULTY_CHANGED, "Установлена сложность " + value + ". Новая игра началась.");
    }

    private TurnResult giveHint() {
        awaitingInitialLengthChoice = false;
        if (isGameOver) {
            startNewGame();
        }
        if (attemptsLeft <= 1) {
            return result(GameOutcome.INVALID_INPUT, "Подсказка стоит одну попытку; для неё нужна ещё одна попытка.");
        }
        List<Integer> available = new ArrayList<>();
        for (int i = 0; i < wordLength; i++) {
            if (!hintedPositions.contains(i)) {
                available.add(i);
            }
        }
        if (available.isEmpty()) {
            return result(GameOutcome.INVALID_INPUT, "Все буквы уже открыты подсказками.");
        }
        int position = available.get(random.nextInt(available.size()));
        hintedPositions.add(position);
        attemptsLeft--;
        StringBuilder masked = new StringBuilder();
        String displayedSecret = wordSource.getDisplayWord(wordLength, secretWord);
        for (int i = 0; i < wordLength; i++) {
            if (i > 0) masked.append(' ');
            masked.append(hintedPositions.contains(i) ? displayedSecret.charAt(i) : '_');
        }
        return result(GameOutcome.HINT, "Подсказка: позиция " + (position + 1) + " — «" +
                displayedSecret.charAt(position) + "». " + masked + "\nОсталось попыток: " + attemptsLeft);
    }

    private String evaluateGuess(String guess, String secret) {
        String comparableGuess = WordRules.canonicalizeYo(guess);
        String comparableSecret = WordRules.canonicalizeYo(secret);
        LetterStatus[] statuses = new LetterStatus[wordLength];
        int[] remaining = new int[Alphabet.LETTERS.length()];
        for (int i = 0; i < wordLength; i++) {
            if (comparableGuess.charAt(i) != comparableSecret.charAt(i)) {
                remaining[Alphabet.indexOf(comparableSecret.charAt(i))]++;
            }
        }
        for (int i = 0; i < wordLength; i++) {
            char guessed = comparableGuess.charAt(i);
            if (guessed == comparableSecret.charAt(i)) {
                statuses[i] = LetterStatus.CORRECT_POSITION;
            } else if (remaining[Alphabet.indexOf(guessed)] > 0) {
                statuses[i] = LetterStatus.PRESENT;
                remaining[Alphabet.indexOf(guessed)]--;
            } else {
                statuses[i] = LetterStatus.ABSENT;
            }
        }
        return formatRows(guess, statuses);
    }

    private String formatRows(String word, LetterStatus[] statuses) {
        StringBuilder letters = new StringBuilder();
        StringBuilder hints = new StringBuilder();
        for (int i = 0; i < wordLength; i++) {
            if (i > 0) {
                letters.append(' ');
                hints.append(' ');
            }
            letters.append(' ').append(word.charAt(i)).append(' ');
            hints.append(statuses[i].marker(word.charAt(i)));
            if (statuses[i] == LetterStatus.ABSENT) {
                hints.insert(hints.length() - 1, ' ');
                hints.append(' ');
            }
        }
        return letters + "\n" + hints;
    }

    private static TurnResult result(GameOutcome outcome, String message) {
        return new TurnResult(outcome, message);
    }

    public boolean isGameOver() {
        return isGameOver;
    }

    public int getWordLength() {
        return wordLength;
    }

    private static boolean isLengthSelection(String value) {
        try {
            return SUPPORTED_LENGTHS.contains(Integer.parseInt(value));
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private ParsedCommand parseCommand(String trimmed) {
        int separator = trimmed.indexOf(' ');
        String name = separator < 0 ? trimmed : trimmed.substring(0, separator);
        String argument = separator < 0 ? "" : trimmed.substring(separator + 1).trim();
        Command command = COMMANDS.get(name);
        if (command == null) {
            command = COMMANDS.get(trimmed);
        }
        return command == null ? null : new ParsedCommand(command, argument);
    }

    private String displayedSecretWord() {
        return wordSource.getDisplayWord(wordLength, secretWord);
    }

    private enum Command { HELP, NEW_GAME, HINT, LEVEL, DIFFICULTY, EXIT }

    private record ParsedCommand(Command command, String argument) {
    }

    private static final class Alphabet {
        private static final String LETTERS = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";

        private static int indexOf(char letter) {
            int index = LETTERS.indexOf(letter);
            if (index < 0) throw new IllegalArgumentException("Недопустимая буква: " + letter);
            return index;
        }
    }
}
