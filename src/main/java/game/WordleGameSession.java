package game;

import logging.GameLogger;
import storage.WordStorage;
import java.util.Locale;
import java.util.logging.Logger;

public class WordleGameSession {
    private static final Logger LOGGER = GameLogger.getLogger();
    public static final int MAX_ATTEMPTS = 6;
    public static final String WELCOME_MESSAGE = "Привет! Я бот для игры в Wordle.\n" +
            "Правила: я загадал слово из 5 букв. У тебя есть 6 попыток угадать его.\n" +
            "Обозначения в ответах:\n" +
            "  [буква] — буква на своем месте\n" +
            "  (буква) — буква есть в слове, но не на своем месте\n" +
            "  _ — буквы нет в слове\n\n" +
            "Команды:\n" +
            "  \\help — показать эту справку\n" +
            "  \\new — начать новую игру (можно также сразу ввести новое слово)\n" +
            "Введи слово из 5 букв, чтобы сделать первую попытку!";

    private final WordStorage wordStorage;
    private String secretWord;
    private int attemptsLeft;
    private boolean isGameOver;

    public WordleGameSession(WordStorage wordStorage) {
        this.wordStorage = wordStorage;
        startNewGame();
    }

    public void startNewGame() {
        this.secretWord = wordStorage.getRandomWord();
        this.attemptsLeft = MAX_ATTEMPTS;
        this.isGameOver = false;
        LOGGER.info("Начата новая игра");
    }

    public String getWelcomeMessage() {
        return WELCOME_MESSAGE;
    }

    public String processInput(String input) {
        if (input == null) {
            return "Пожалуйста, введите слово.";
        }
        String trimmed = input.trim().toLowerCase(Locale.ROOT);

        if (trimmed.equals("\\help")) {
            return getWelcomeMessage();
        }

        if (trimmed.equals("\\new")) {
            startNewGame();
            return "Начата новая игра! Я загадал новое слово из 5 букв. Жду твою попытку:";
        }

        if (isGameOver) {
            startNewGame();
        }

        if (trimmed.length() != 5 || !trimmed.matches("[а-яё]{5}")) {
            return "Слово должно состоять ровно из 5 букв! Попробуй еще раз:";
        }

        if (!wordStorage.isValidWord(trimmed)) {
            return "Я не знаю такого слова. Попробуй слово из моего словаря:";
        }

        attemptsLeft--;
        if (trimmed.equals(secretWord)) {
            isGameOver = true;
            return "Поздравляю! Ты угадал слово: " + secretWord +
                    "! Введи \\new или сразу новое слово для следующей игры.";
        }

        String feedback = evaluateGuess(trimmed, secretWord);
        if (attemptsLeft <= 0) {
            isGameOver = true;
            return "Результат:\n" + feedback + "\nПопытки закончились. Я загадал слово: " + secretWord +
                    ". Введи \\new или сразу новое слово для следующей игры.";
        }

        return "Результат:\n" + feedback + "\nОсталось попыток: " + attemptsLeft + ". Жду следующую попытку:";
    }

    private String evaluateGuess(String guess, String secret) {
        StringBuilder guessRow = new StringBuilder();
        StringBuilder feedbackRow = new StringBuilder();
        int[] remaining = new int[33];
        for (int i = 0; i < secret.length(); i++) {
            if (guess.charAt(i) != secret.charAt(i)) {
                remaining[letterIndex(secret.charAt(i))]++;
            }
        }
        for (int i = 0; i < 5; i++) {
            char gChar = guess.charAt(i);
            char sChar = secret.charAt(i);
            if (i > 0) {
                guessRow.append(' ');
                feedbackRow.append(' ');
            }
            guessRow.append(' ').append(gChar).append(' ');
            if (gChar == sChar) {
                appendFeedbackCell(feedbackRow, "[" + gChar + "]");
            } else if (remaining[letterIndex(gChar)] > 0) {
                appendFeedbackCell(feedbackRow, "(" + gChar + ")");
                remaining[letterIndex(gChar)]--;
            } else {
                appendFeedbackCell(feedbackRow, "_");
            }
        }
        return guessRow + "\n" + feedbackRow;
    }

    private void appendFeedbackCell(StringBuilder row, String marker) {
        if (marker.length() == 1) {
            row.append(' ').append(marker).append(' ');
        } else {
            row.append(marker);
        }
    }

    public boolean isGameOver() {
        return isGameOver;
    }

    private int letterIndex(char letter) {
        return letter == 'ё' ? 6 : letter - 'а' + (letter > 'ё' ? 1 : 0);
    }
}
