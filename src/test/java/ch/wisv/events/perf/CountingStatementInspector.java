package ch.wisv.events.perf;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.hibernate.resource.jdbc.spi.StatementInspector;

/**
 * Hibernate StatementInspector that counts every SQL statement Hibernate prepares, grouped by statement text.
 * Used by {@link PageMeasurementTest} to spot N+1 patterns (the same SELECT repeated many times per request).
 */
public class CountingStatementInspector implements StatementInspector {

    private static final Map<String, AtomicInteger> COUNTS = new ConcurrentHashMap<>();

    @Override
    public String inspect(String sql) {
        String normalized = sql.replaceAll("\\s+", " ").trim();
        COUNTS.computeIfAbsent(normalized, k -> new AtomicInteger()).incrementAndGet();
        return sql;
    }

    static void reset() {
        COUNTS.clear();
    }

    static Map<String, Integer> snapshot() {
        Map<String, Integer> copy = new ConcurrentHashMap<>();
        COUNTS.forEach((sql, count) -> copy.put(sql, count.get()));
        return copy;
    }
}
