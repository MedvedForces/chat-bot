package game;

import storage.WordStorage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

public class BotManager {
    private static final long SESSION_IDLE_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(30);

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
            }
            synchronized (entry) {
                if (isExpired(entry, now)) {
                    entry = new SessionEntry(new WordleGameSession(wordStorage), now);
                }
                entry.lastActivityNanos = now;
                response.set(entry.session.processInput(message));
                return entry.session.isGameOver() ? null : entry;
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
                        return isExpired(current, now) ? null : current;
                    }
                }));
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
