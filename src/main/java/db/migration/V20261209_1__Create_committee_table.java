package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Moves the list of committees from code into the table public.committee, so admins can add committees without a
 * deploy.
 *
 * <p>Runs after V20261209, which stores committees by name. The committee name stays the value in
 * event.organized_by, webhook.ldap_group and customer_ldap_groups.ldap_groups, so no existing data changes. This
 * migration creates the table, inserts the committees that were in the code (plus any other name already stored, with
 * the name as display name, so nothing is lost), and adds foreign keys so no event or webhook can point to a committee
 * that does not exist.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261209_1__Create_committee_table extends BaseJavaMigration {

    /** The committees as they were in the LdapGroup enum: name and display name. Do not change. */
    private static final List<String[]> COMMITTEES = List.of(
            new String[] {"AKCIE", "AkCie"}, new String[] {"ANNUCIE", "AnnuCie"},
            new String[] {"BT", "Business Tour"}, new String[] {"BEHEER", "Beheer"},
            new String[] {"CHIPCIE", "CHipCie"}, new String[] {"CHOCO", "CHoCo"}, new String[] {"COMMA", "ComMA"},
            new String[] {"DIES", "Dies"}, new String[] {"DIENST2", "Dienst2"}, new String[] {"FACIE", "FaCie"},
            new String[] {"FILMCREW", "Filmcrew"}, new String[] {"FLITCIE", "FlitCie"},
            new String[] {"GALACIE", "GalaCie"}, new String[] {"ICOM", "iCom"}, new String[] {"LANCIE", "LANcie"},
            new String[] {"LUCIE", "LuCie"}, new String[] {"MACHAZINE", "MaCHazine"},
            new String[] {"MAPHYA", "MaPhyA"}, new String[] {"MATCH", "MatCH"}, new String[] {"MEISCIE", "MeisCie"},
            new String[] {"REISCOMMISSIE", "Reiscommissie"}, new String[] {"SJAARCIE", "SjaarCie"},
            new String[] {"SYMPOSIUM", "Symposiumcommissie"}, new String[] {"VERDIEPCIE", "VerdiepCie"},
            new String[] {"W3CIE", "W3Cie"}, new String[] {"WHISCO", "WhisCo"}, new String[] {"WIFI", "WiFi"},
            new String[] {"BESTUUR", "Bestuur"}, new String[] {"VOORZITTER", "Voorzitter"},
            new String[] {"SECRETARIS", "Secretaris"}, new String[] {"PENNINGMEESTER", "Penningmeester"},
            new String[] {"COW", "COW"}, new String[] {"COI", "COI"}, new String[] {"CPR", "CPR"},
            new String[] {"CC", "CC"}, new String[] {"HACKDELFT", "HackDelft"}, new String[] {"CHESSCO", "CHessCo"},
            new String[] {"COH", "CoH"}, new String[] {"EIWEIW", "EIWEIW"},
            new String[] {"PUZZLEPIECIE", "PuzzlePieCie"}
    );

    /** Columns that refer to a committee: table, column, foreign key name. Static identifiers only, never data. */
    private static final String[][] REFERENCES = {
            {"event", "organized_by", "fk_event_organized_by_committee"},
            {"webhook", "ldap_group", "fk_webhook_ldap_group_committee"},
            {"customer_ldap_groups", "ldap_groups", "fk_customer_ldap_groups_committee"},
    };

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();

        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS public.committee (
                        name varchar(255) PRIMARY KEY,
                        display_name varchar(255) NOT NULL,
                        active boolean NOT NULL DEFAULT TRUE
                    )
                    """);
        }

        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO public.committee (name, display_name) VALUES (?, ?) ON CONFLICT (name) DO NOTHING")) {
            for (String[] committee : COMMITTEES) {
                insert.setString(1, committee[0]);
                insert.setString(2, committee[1]);
                insert.addBatch();
            }
            insert.executeBatch();
        }

        for (String[] reference : REFERENCES) {
            if (!isText(connection, reference[0], reference[1])) {
                // Table missing, or still integer because V20261209 did not convert it: nothing to link.
                continue;
            }
            String table = "public." + reference[0];
            String column = reference[1];

            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO public.committee (name, display_name) "
                        + "SELECT DISTINCT " + column + ", " + column + " FROM " + table
                        + " WHERE " + column + " IS NOT NULL ON CONFLICT (name) DO NOTHING");
                if (!constraintExists(connection, reference[2])) {
                    statement.execute("ALTER TABLE " + table + " ADD CONSTRAINT " + reference[2]
                            + " FOREIGN KEY (" + column + ") REFERENCES public.committee (name)");
                }
            }
        }
    }

    private boolean isText(Connection connection, String table, String column) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """)) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && "character varying".equals(result.getString(1));
            }
        }
    }

    private boolean constraintExists(Connection connection, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM pg_constraint WHERE conname = ?")) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }
}
