package game;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import storage.WordStorage;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WordleGameSessionTest {
    private WordleGameSession session;

    @BeforeEach
    void setUp() {
        session = new WordleGameSession(new WordStorage(List.of("книга", "лампа"), new FirstChoiceRandom()));
    }

    @Test
    void helpReturnsWelcomeMessageWithoutSpendingAttempt() {
        assertEquals(WordleGameSession.WELCOME_MESSAGE, session.processInput("\\help"));
        assertTrue(session.processInput("книга").contains("Поздравляю"));
    }

    @Test
    void invalidInputDoesNotSpendAttempt() {
        session.processInput("");
        assertTrue(session.processInput("кот").contains("ровно из 5 русских букв"));
        assertTrue(session.processInput("xxxxx").contains("ровно из 5 русских букв"));
        assertTrue(session.processInput("книга").contains("Поздравляю"));
    }

    @Test
    void nullInputReturnsPromptWithoutEndingGame() {
        assertTrue(session.processInput(null).contains("введите слово"));
        assertFalse(session.isGameOver());
        assertTrue(session.processInput("книга").contains("Поздравляю"));
    }

    @Test
    void unknownFiveLetterWordDoesNotSpendAttempt() {
        assertTrue(session.processInput("песок").contains("не знаю такого слова"));
        assertTrue(session.processInput("книга").contains("Поздравляю"));
    }

    @Test
    void reportsWinAndRejectsFurtherGuesses() {
        assertTrue(session.processInput("КНИГА").contains("Поздравляю"));
        assertTrue(session.isGameOver());
        assertEquals(WordleGameSession.WELCOME_MESSAGE, session.processInput("\\help"));
        assertTrue(session.processInput("лампа").contains("Результат:"));
        assertFalse(session.isGameOver());
    }

    @Test
    void newCommandResetsAttemptsAndGameOverState() {
        session.processInput("книга");
        assertTrue(session.isGameOver());
        assertTrue(session.processInput("\\new").contains("Начата новая игра"));
        assertFalse(session.isGameOver());
        assertTrue(session.processInput("книга").contains("Поздравляю"));
    }

    @Test
    void lastFailedAttemptRevealsSecretWord() {
        WordStorage storage = new WordStorage(List.of("книга", "лампа"), new FirstChoiceRandom());
        session = new WordleGameSession(storage);
        for (int i = 0; i < WordleGameSession.MAX_ATTEMPTS - 1; i++) {
            session.processInput("лампа");
        }
        String last = session.processInput("лампа");
        assertTrue(last.contains("Результат:"));
        assertTrue(last.contains("\n л   а   м   п   а \n _   _   _   _  [а]"), last);
        assertTrue(last.contains("Попытки закончились"));
        assertTrue(last.contains("книга"));
        assertTrue(session.isGameOver());
    }

    @Test
    void nextGuessStartsANewGameAfterGameOver() {
        session.processInput("книга");
        assertTrue(session.isGameOver());

        String response = session.processInput("лампа");
        assertTrue(response.contains("Результат:"));
        assertTrue(response.contains("Осталось попыток: 5"));
        assertFalse(session.isGameOver());
    }

    @Test
    void repeatedLettersAreNotMarkedMoreOftenThanPresent() {
        WordStorage storage = new WordStorage(List.of("бвгая", "ааппп"), new LastChoiceRandom());
        session = new WordleGameSession(storage);
        String response = session.processInput("ааппп");
        assertTrue(response.contains(" а   а   п   п   п \n(а)  _   _   _   _ "), response);
    }

    @Test
    void feedbackTreatsYoAsItsCanonicalEVariant() {
        WordStorage storage = new WordStorage(List.of("орел", "ёжик", "поле", "книга"), new LastChoiceRandom());
        session = new WordleGameSession(storage);
        session.processInput("\\level 4");
        String response = session.processInput("ёжик");
        assertTrue(response.contains("(ё)"), response);
    }

    @Test
    void revealsYoWordWithOriginalYoSpelling() {
        WordStorage storage = new WordStorage(List.of("орёл", "домо", "книга"), new LastChoiceRandom());
        session = new WordleGameSession(storage);
        session.processInput("\\level 4");
        for (int i = 0; i < WordleGameSession.MAX_ATTEMPTS - 1; i++) {
            session.processInput("домо");
        }
        String response = session.processInput("домо");
        assertTrue(response.contains("орёл"), response);
    }

    @Test
    void levelCommandChangesRequiredWordLength() {
        session = new WordleGameSession(new WordStorage());
        TurnResult changed = session.processTurn("\\level 4");
        assertEquals(GameOutcome.LENGTH_CHANGED, changed.outcome());
        assertEquals(4, session.getWordLength());
        assertTrue(session.processInput("домик").contains("ровно из 4"));
        TurnResult guess = session.processTurn("зима");
        assertTrue(guess.outcome() == GameOutcome.CONTINUE || guess.outcome() == GameOutcome.WON);
    }

    @Test
    void asksForLengthBeforeTheFirstRoundAndAcceptsASelection() {
        session = new WordleGameSession(new WordStorage());
        assertTrue(session.getWelcomeMessage().contains("Перед первой игрой выбери длину"));
        TurnResult selected = session.processTurn("4");
        assertEquals(GameOutcome.LENGTH_CHANGED, selected.outcome());
        assertEquals(4, session.getWordLength());
    }

    @Test
    void emptyInitialSelectionUsesFiveLettersByDefault() {
        session = new WordleGameSession(new WordStorage());
        TurnResult selected = session.processTurn("");
        assertEquals(GameOutcome.NEW_GAME, selected.outcome());
        assertTrue(selected.message().contains("По умолчанию выбрано 5 букв"));
        assertEquals(5, session.getWordLength());
    }

    @Test
    void hintRevealsALetterAndCostsOneAttempt() {
        session = new WordleGameSession(
                new WordStorage(List.of("книга"), new FirstChoiceRandom()), new FirstChoiceRandom());
        TurnResult hint = session.processTurn("\\hint");
        assertEquals(GameOutcome.HINT, hint.outcome());
        assertTrue(hint.message().contains("Подсказка: позиция 1 — «к»"), hint.message());
        assertTrue(hint.message().contains("к _ _ _ _"), hint.message());
        assertTrue(hint.message().contains("Осталось попыток: 5"));
    }

    @Test
    void difficultyCommandStartsRoundFromSelectedPool() {
        WordStorage storage = new WordStorage(
                Map.of(5, Set.of("арбуз", "русак")), Set.of("арбуз"), new FirstChoiceRandom());
        session = new WordleGameSession(storage);
        TurnResult selected = session.processTurn("\\difficulty hard");
        assertEquals(GameOutcome.DIFFICULTY_CHANGED, selected.outcome());
        assertTrue(session.processInput("русак").contains("Поздравляю"));
    }

    @Test
    void unavailableDifficultyDoesNotResetCurrentGame() {
        WordStorage storage = new WordStorage(List.of("книга", "лампа"), new FirstChoiceRandom());
        session = new WordleGameSession(storage);
        session.processInput("лампа");

        TurnResult unavailable = session.processTurn("\\difficulty easy");
        assertEquals(GameOutcome.INVALID_INPUT, unavailable.outcome());
        assertTrue(session.processInput("лампа").contains("Осталось попыток: 4"));
    }

    @Test
    void unavailableLengthDoesNotResetCurrentGame() {
        WordStorage storage = new WordStorage(List.of("книга", "лампа"), new FirstChoiceRandom());
        session = new WordleGameSession(storage);
        session.processInput("лампа");

        TurnResult unavailable = session.processTurn("\\level 4");
        assertEquals(GameOutcome.INVALID_INPUT, unavailable.outcome());
        assertEquals(5, session.getWordLength());
        assertTrue(session.processInput("лампа").contains("Осталось попыток: 4"));
    }

    @Test
    void exitCommandReturnsExitOutcome() {
        TurnResult result = session.processTurn("\\exit");
        assertEquals(GameOutcome.EXIT, result.outcome());
        assertTrue(result.message().contains("До свидания"));
    }

    private static final class FirstChoiceRandom extends Random {
        @Override
        public int nextInt(int bound) {
            return 0;
        }
    }

    private static final class LastChoiceRandom extends Random {
        @Override
        public int nextInt(int bound) {
            return bound - 1;
        }
    }
}
