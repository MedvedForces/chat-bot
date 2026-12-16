package game;

import logging.GameLogger;
import storage.WordStorage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

public class BotManager {
    private static final long SESSION_IDLE_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(30);
    private static final Logger LOGGER = GameLogger.getLogger();

    private final WordStorage wordStorage;
    private final LongSupplier nanoTime;
    private final ConcurrentMap<String, SessionEntry> sessions = new ConcurrentHashMap<>();

    public BotManager(WordStorage wordStorage) {
        this(wordStorage, System::nanoTime);
    }

    BotManager(WordStorage wordStorage, LongSupplier nanoTime) {
        this.wordStorage = wordStorage;
        this.nanoTime = nanoTime;
    }

    public String handleMessage(String userId, String message) {
        long now = nanoTime.getAsLong();
        removeExpiredSessions(now);

        AtomicReference<String> response = new AtomicReference<>();
        sessions.compute(userId, (id, entry) -> {
            if (entry == null) {
                entry = new SessionEntry(new WordleGameSession(wordStorage), now);
                LOGGER.info("Создана новая игровая сессия для пользователя " + userId);
            }
            synchronized (entry) {
                if (isExpired(entry, now)) {
                    entry = new SessionEntry(new WordleGameSession(wordStorage), now);
                    LOGGER.info("Сессия пользователя " + userId + " истекла и была перезапущена");
                }
                entry.lastActivityNanos = now;
                LOGGER.info("Сообщение от пользователя " + userId + ": " + formatMessage(message));
                response.set(entry.session.processInput(message));
                LOGGER.info("Ответ пользователю " + userId + ": " + response.get());
                if (entry.session.isGameOver()) {
                    LOGGER.info("Игровая сессия пользователя " + userId + " завершена");
                    return null;
                }
                return entry;
            }
        });
        return response.get();
    }

    public String getGeneralWelcomeMessage() {
        return WordleGameSession.WELCOME_MESSAGE;
    }

    public int getActiveSessionCount() {
        removeExpiredSessions(nanoTime.getAsLong());
        return sessions.size();
    }

    private void removeExpiredSessions(long now) {
        sessions.forEach((userId, entry) ->
                sessions.computeIfPresent(userId, (id, current) -> {
                    if (current != entry) {
                        return current;
                    }
                    synchronized (current) {
                        if (isExpired(current, now)) {
                            LOGGER.info("Удалена устаревшая сессия пользователя " + userId);
                            return null;
                        }
                        return current;
                    }
                }));
    }

    private static String formatMessage(String message) {
        if (message == null) {
            return "<null>";
        }
        return "\"" + message.trim().replace('\n', ' ') + "\"";
    }

    private static boolean isExpired(SessionEntry entry, long now) {
        return now - entry.lastActivityNanos >= SESSION_IDLE_TIMEOUT_NANOS;
    }

    private static final class SessionEntry {
        private final WordleGameSession session;
        private long lastActivityNanos;

        private SessionEntry(WordleGameSession session, long lastActivityNanos) {
            this.session = session;
            this.lastActivityNanos = lastActivityNanos;
        }
    }
}
