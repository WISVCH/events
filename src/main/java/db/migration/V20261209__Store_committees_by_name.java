package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Stores committees (LdapGroup) by name instead of by ordinal, in event.organized_by,
 * customer_ldap_groups.ldap_groups and webhook.ldap_group.
 *
 * <p>Each integer column is converted in place to varchar(255), so nullability and constraints stay as they were,
 * and every ordinal is then replaced by the committee name it stood for. The ordinal-to-name mapping is the order
 * of {@code LdapGroup.values()} when this migration was written, copied here as a literal list so later changes to
 * the enum cannot change what this migration does. The migration fails if a stored ordinal is outside that list.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261209__Store_committees_by_name extends BaseJavaMigration {

    /**
     * LdapGroup names in ordinal order, as of this migration. Do not change.
     */
    private static final List<String> NAMES_BY_ORDINAL = List.of(
            "AKCIE",          // 0
            "ANNUCIE",        // 1
            "BT",             // 2
            "BEHEER",         // 3
            "CHIPCIE",        // 4
            "CHOCO",          // 5
            "COMMA",          // 6
            "DIES",           // 7
            "DIENST2",        // 8
            "FACIE",          // 9
            "FILMCREW",       // 10
            "FLITCIE",        // 11
            "GALACIE",        // 12
            "ICOM",           // 13
            "LANCIE",         // 14
            "LUCIE",          // 15
            "MACHAZINE",      // 16
            "MAPHYA",         // 17
            "MATCH",          // 18
            "MEISCIE",        // 19
            "REISCOMMISSIE",  // 20
            "SJAARCIE",       // 21
            "SYMPOSIUM",      // 22
            "VERDIEPCIE",     // 23
            "W3CIE",          // 24
            "WHISCO",         // 25
            "WIFI",           // 26
            "BESTUUR",        // 27
            "VOORZITTER",     // 28
            "SECRETARIS",     // 29
            "PENNINGMEESTER", // 30
            "COW",            // 31
            "COI",            // 32
            "CPR",            // 33
            "CC",             // 34
            "HACKDELFT",      // 35
            "CHESSCO",        // 36
            "COH",            // 37
            "EIWEIW",         // 38
            "PUZZLEPIECIE"    // 39
    );

    /**
     * Columns to convert. Static identifiers only, never data.
     */
    private static final String[][] COLUMNS = {
            {"event", "organized_by"},
            {"customer_ldap_groups", "ldap_groups"},
            {"webhook", "ldap_group"},
    };

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        for (String[] column : COLUMNS) {
            convertColumn(connection, column[0], column[1]);
        }
    }

    /**
     * Returns the committee name that the given ordinal stood for when this migration was written.
     *
     * @param ordinal stored ordinal
     * @return LdapGroup name
     * @throws IllegalStateException if the ordinal is out of range
     */
    static String nameForOrdinal(int ordinal) {
        if (ordinal < 0 || ordinal >= NAMES_BY_ORDINAL.size()) {
            throw new IllegalStateException("Unknown LdapGroup ordinal " + ordinal);
        }
        return NAMES_BY_ORDINAL.get(ordinal);
    }

    private void convertColumn(Connection connection, String table, String column) throws SQLException {
        if (!"integer".equals(columnType(connection, table, column))) {
            // Table missing or already converted (e.g. created by Hibernate): nothing to do.
            return;
        }
        String qualified = "public." + table;

        // Validate every stored ordinal before changing anything, so an unknown value aborts the migration.
        List<Integer> ordinals = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT DISTINCT " + column + " FROM " + qualified + " WHERE " + column + " IS NOT NULL");
             ResultSet rows = select.executeQuery()) {
            while (rows.next()) {
                int ordinal = rows.getInt(1);
                nameForOrdinal(ordinal);
                ordinals.add(ordinal);
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + qualified + " ALTER COLUMN " + column
                    + " TYPE varchar(255) USING " + column + "::text");
        }

        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE " + qualified + " SET " + column + " = ? WHERE " + column + " = ?")) {
            for (int ordinal : ordinals) {
                update.setString(1, nameForOrdinal(ordinal));
                update.setString(2, Integer.toString(ordinal));
                update.addBatch();
            }
            update.executeBatch();
        }
    }

    private String columnType(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """)) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }
}
