package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Gives events that share a key a fresh key (the event with the lowest id keeps the original) and adds a unique
 * constraint on event.key.
 *
 * <p>Duplicate keys were created by submitting the "new event" form twice, because the key generated when the form
 * was rendered was posted back and stored as-is. Lookups by key then failed with a NonUniqueResultException.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261130__Make_event_key_unique extends BaseJavaMigration {

    private static final String CONSTRAINT_NAME = "uk_event_key";

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        if (!eventTableExists(connection) || uniqueConstraintExists(connection)) {
            return;
        }

        try (PreparedStatement select = connection.prepareStatement("""
                SELECT id
                FROM (
                    SELECT id, row_number() OVER (PARTITION BY key ORDER BY id) AS rn
                    FROM public.event
                    WHERE key IS NOT NULL
                ) ranked
                WHERE rn > 1
                """);
             PreparedStatement update = connection.prepareStatement("UPDATE public.event SET key = ? WHERE id = ?");
             ResultSet rows = select.executeQuery()) {
            while (rows.next()) {
                update.setString(1, UUID.randomUUID().toString());
                update.setInt(2, rows.getInt("id"));
                update.addBatch();
            }
            update.executeBatch();
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE public.event ADD CONSTRAINT " + CONSTRAINT_NAME + " UNIQUE (key)");
        }
    }

    private boolean eventTableExists(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT to_regclass('public.event')");
             ResultSet result = statement.executeQuery()) {
            return result.next() && result.getString(1) != null;
        }
    }

    /**
     * Whether event.key already has a single-column unique constraint, e.g. one Hibernate created with ddl-auto.
     */
    private boolean uniqueConstraintExists(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM pg_constraint c
                JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)
                WHERE c.conrelid = 'public.event'::regclass
                  AND c.contype = 'u'
                  AND array_length(c.conkey, 1) = 1
                  AND a.attname = 'key'
                """);
             ResultSet result = statement.executeQuery()) {
            return result.next();
        }
    }
}
