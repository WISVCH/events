package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Cleans up order lines with an absurd quantity and the tickets they produced.
 *
 * <p>Before order quantities were limited to 1-1000 per product, one free order asked for 9223372036854775806 tickets.
 * Ticket creation ran until the request died, leaving that single order with about 83,000 tickets, which made the
 * event's ticket overview take tens of seconds to load. For every order line above the limit this keeps the first
 * ticket, deletes the rest, sets the quantity to 1 and marks the order's tickets as created.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261208__Remove_tickets_of_oversized_order_lines extends BaseJavaMigration {

    /** Same limit as OrderValidationServiceImpl.MAX_AMOUNT_PER_PRODUCT. */
    private static final long MAX_AMOUNT_PER_PRODUCT = 1000;

    private static final String OVERSIZED_LINES = """
            SELECT oop.order_id, op.product_id
            FROM public.order_product op
            JOIN public.orders_order_products oop ON oop.order_products_id = op.id
            WHERE op.amount > ?
            """;

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        if (!tableExists(connection, "public.ticket") || !tableExists(connection, "public.order_product")) {
            return;
        }

        try (PreparedStatement delete = connection.prepareStatement("""
                WITH oversized AS (%s),
                keep AS (
                    SELECT min(t.id) AS id
                    FROM public.ticket t
                    JOIN oversized o ON o.order_id = t.order_id AND o.product_id = t.product_id
                    GROUP BY t.order_id, t.product_id
                )
                DELETE FROM public.ticket t
                USING oversized o
                WHERE t.order_id = o.order_id
                  AND t.product_id = o.product_id
                  AND t.id NOT IN (SELECT id FROM keep)
                """.formatted(OVERSIZED_LINES))) {
            delete.setLong(1, MAX_AMOUNT_PER_PRODUCT);
            delete.executeUpdate();
        }

        try (PreparedStatement orders = connection.prepareStatement("""
                UPDATE public.orders
                SET ticket_created = true, paid_at = coalesce(paid_at, created_at)
                WHERE id IN (SELECT order_id FROM (%s) oversized)
                  AND EXISTS (SELECT 1 FROM public.ticket t WHERE t.order_id = orders.id)
                """.formatted(OVERSIZED_LINES))) {
            orders.setLong(1, MAX_AMOUNT_PER_PRODUCT);
            orders.executeUpdate();
        }

        try (PreparedStatement lines = connection.prepareStatement(
                "UPDATE public.order_product SET amount = 1 WHERE amount > ?")) {
            lines.setLong(1, MAX_AMOUNT_PER_PRODUCT);
            lines.executeUpdate();
        }
    }

    private boolean tableExists(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT to_regclass(?)")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getString(1) != null;
            }
        }
    }
}
