package db.migration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Adds the fields for automatic reminder mails before events: the reminder setting and send moment per event, and the
 * opt-out per customer.
 *
 * <p>Existing events get no reminder (reminder_hours_before stays null), so no old event suddenly sends mail. Only
 * events created after this migration default to a reminder.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261210__Add_event_reminders extends BaseJavaMigration {

    /**
     * Executes this migration. The execution will automatically take place within a transaction, when the underlying
     * database supports it.
     *
     * @param context of type Context
     * @throws Exception when something is wrong
     */
    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("ALTER TABLE public.event ADD COLUMN IF NOT EXISTS reminder_hours_before INTEGER NULL");
            statement.execute("ALTER TABLE public.event ADD COLUMN IF NOT EXISTS reminder_sent_at TIMESTAMP NULL");
            statement.execute("ALTER TABLE public.customer "
                    + "ADD COLUMN IF NOT EXISTS reminder_opt_out BOOLEAN NOT NULL DEFAULT FALSE");
        }
    }
}
