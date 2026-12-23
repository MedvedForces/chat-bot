package game;

import org.junit.jupiter.api.Test;
import storage.WordStorage;

import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class BotManagerTest {
    @Test
    void createsIndependentSessionsAndKeepsSettingsAcrossRounds() {
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()));

        assertTrue(manager.getGeneralWelcomeMessage().contains("Привет!"));
        assertTrue(manager.getGeneralWelcomeMessage().contains("\\stats"));
        assertEquals(0, manager.getActiveSessionCount());
        assertTrue(manager.handleMessage("user-1", "лампа").contains("Результат:"));
        assertTrue(manager.handleMessage("user-2", "книга").contains("Результат:"));
        assertEquals(2, manager.getActiveSessionCount());

        assertTrue(manager.handleMessage("user-1", "книга").contains("Поздравляю"));
        assertEquals(2, manager.getActiveSessionCount());
        assertTrue(manager.handleMessage("user-2", "лампа").contains("Поздравляю"));
        assertEquals(2, manager.getActiveSessionCount());
    }

    @Test
    void expiresIdleSessionsWhenNextMessageArrives() {
        AtomicLong nanoTime = new AtomicLong();
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()), nanoTime::get);

        assertTrue(manager.handleMessage("user-1", "лампа").contains("Результат:"));
        assertTrue(manager.handleMessage("user-2", "книга").contains("Результат:"));

        nanoTime.addAndGet(TimeUnit.MINUTES.toNanos(29));
        assertTrue(manager.handleMessage("user-1", "лампа").contains("Осталось попыток: 4"));
        assertTrue(manager.handleMessage("user-2", "книга").contains("Осталось попыток: 4"));

        nanoTime.addAndGet(TimeUnit.MINUTES.toNanos(30));
        String response = manager.handleMessage("user-1", "лампа");

        assertTrue(response.contains("Осталось попыток: 5"));
        assertEquals(1, manager.getActiveSessionCount());
    }

    @Test
    void tracksWinsAndLossesPerUser() {
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()));
        assertTrue(manager.handleMessage("user-1", "книга").contains("Поздравляю"));
        manager.handleMessage("user-1", "книга");
        for (int i = 0; i < 5; i++) {
            manager.handleMessage("user-1", "книга");
        }
        String stats = manager.handleMessage("user-1", "\\stats");
        assertTrue(stats.contains("игр 2, побед 1, поражений 1"), stats);
    }

    @Test
    void statisticsCommandDoesNotCreateAnEmptyGameSession() {
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()));
        String stats = manager.handleMessage("user-1", "\\stats");
        assertTrue(stats.contains("игр 0, побед 0, поражений 0"), stats);
        assertEquals(0, manager.getActiveSessionCount());
    }

    @Test
    void helpIncludesStatisticsAndDoesNotCreateAnEmptyGameSession() {
        BotManager manager = new BotManager(new WordStorage(
                List.of("книга", "лампа"), new SequenceRandom()));

        String help = manager.handleMessage("user-1", "  \\HELP  ");

        assertTrue(help.contains("\\stats"), help);
        assertEquals(manager.getGeneralWelcomeMessage(), help);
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
