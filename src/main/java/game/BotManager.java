package game;

import logging.GameLogger;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.logging.Logger;
import storage.IWordSource;

public class BotManager {
    private static final long SESSION_IDLE_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(30);
    private static final Logger LOGGER = GameLogger.getLogger();

    private final IWordSource wordSource;
    private final LongSupplier nanoTime;
    private final ConcurrentMap<String, SessionEntry> sessions = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, PlayerStats> playerStats = new ConcurrentHashMap<>();

    public BotManager(IWordSource wordSource) {
        this(wordSource, System::nanoTime);
    }

    BotManager(IWordSource wordSource, LongSupplier nanoTime) {
        this.wordSource = Objects.requireNonNull(wordSource, "wordSource");
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
    }

    public String handleMessage(String userId, String message) {
        return handleTurn(userId, message).message();
    }

    public TurnResult handleTurn(String userId, String message) {
        long now = nanoTime.getAsLong();
        removeExpiredSessions(now);

        if (isCommand(message, "\\help")) {
            logInput(userId, message);
            TurnResult turn = new TurnResult(GameOutcome.HELP, getGeneralWelcomeMessage());
            logOutput(userId, turn);
            return turn;
        }
        if (message != null && message.trim().equalsIgnoreCase("\\stats")) {
            logInput(userId, message);
            TurnResult turn = new TurnResult(GameOutcome.STATISTICS,
                    playerStats.getOrDefault(userId, PlayerStats.EMPTY).asMessage());
            logOutput(userId, turn);
            return turn;
        }

        AtomicReference<TurnResult> response = new AtomicReference<>();
        sessions.compute(userId, (id, entry) -> {
            if (entry == null) {
                entry = new SessionEntry(new WordleGameSession(wordSource), now);
                logEvent(userId, "session_created");
            }
            synchronized (entry) {
                if (isExpired(entry, now)) {
                    entry = new SessionEntry(new WordleGameSession(wordSource), now);
                    logEvent(userId, "session_expired_restarted");
                }
                entry.lastActivityNanos = now;
                logInput(userId, message);
                TurnResult turn = entry.session.processTurn(message);
                GameOutcome outcome = turn.outcome();
                if (outcome == GameOutcome.WON || outcome == GameOutcome.LOST) {
                    playerStats.compute(userId, (key, stats) -> (stats == null ? PlayerStats.EMPTY : stats)
                            .record(outcome));
                }
                response.set(turn);
                logOutput(userId, turn);
                if (entry.session.isGameOver()) {
                    LOGGER.info("user=" + formatMessage(userId) + " event=game_finished outcome=" + turn.outcome());
                }
                return entry;
            }
        });
        return response.get();
    }

    private static boolean isCommand(String message, String command) {
        return message != null && message.trim().equalsIgnoreCase(command);
    }

    public String getGeneralWelcomeMessage() {
        return WordleGameSession.WELCOME_MESSAGE + "\nКоманда \\stats показывает статистику игр.";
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
                            logEvent(userId, "session_removed reason=idle");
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
        return "\"" + message.trim().replace("\\", "\\\\").replace("\r", "\\r")
                .replace("\n", "\\n").replace("\t", "\\t") + "\"";
    }

    private static boolean isExpired(SessionEntry entry, long now) {
        return now - entry.lastActivityNanos >= SESSION_IDLE_TIMEOUT_NANOS;
    }

    private static void logInput(String userId, String message) {
        LOGGER.info("user=" + formatMessage(userId) + " event=input message=" + formatMessage(message));
    }

    private static void logOutput(String userId, TurnResult turn) {
        LOGGER.info("user=" + formatMessage(userId) + " event=output outcome=" + turn.outcome()
                + " message=" + formatMessage(turn.message()));
    }

    private static void logEvent(String userId, String event) {
        LOGGER.info("user=" + formatMessage(userId) + " event=" + event);
    }

    private static final class SessionEntry {
        private final WordleGameSession session;
        private long lastActivityNanos;

        private SessionEntry(WordleGameSession session, long lastActivityNanos) {
            this.session = session;
            this.lastActivityNanos = lastActivityNanos;
        }
    }

    private record PlayerStats(int played, int wins, int losses, int currentStreak, int bestStreak) {
        private static final PlayerStats EMPTY = new PlayerStats(0, 0, 0, 0, 0);

        private PlayerStats record(GameOutcome outcome) {
            if (outcome == GameOutcome.WON) {
                int streak = currentStreak + 1;
                return new PlayerStats(played + 1, wins + 1, losses, streak, Math.max(bestStreak, streak));
            }
            return new PlayerStats(played + 1, wins, losses + 1, 0, bestStreak);
        }

        private String asMessage() {
            return "Статистика: игр " + played + ", побед " + wins + ", поражений " + losses
                    + ", текущая серия побед " + currentStreak + ", лучшая серия " + bestStreak + ".";
        }
    }
}
