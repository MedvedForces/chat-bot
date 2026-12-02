package game;

import org.junit.jupiter.api.Test;
import storage.WordStorage;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BotManagerTest {
    @Test
    void createsIndependentSessionForEachUserAndRemovesFinishedSessions() {
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()));

        assertTrue(manager.getGeneralWelcomeMessage().contains("Привет!"));
        assertEquals(0, manager.getActiveSessionCount());
        assertTrue(manager.handleMessage("user-1", "лампа").contains("Результат:"));
        assertTrue(manager.handleMessage("user-2", "книга").contains("Результат:"));
        assertEquals(2, manager.getActiveSessionCount());

        assertTrue(manager.handleMessage("user-1", "книга").contains("Поздравляю"));
        assertEquals(1, manager.getActiveSessionCount());
        assertTrue(manager.handleMessage("user-2", "лампа").contains("Поздравляю"));
        assertEquals(0, manager.getActiveSessionCount());
    }

    private static final class SequenceRandom extends Random {
        private int next;

        @Override
        public int nextInt(int bound) {
            return next++ % bound;
        }
    }
}
