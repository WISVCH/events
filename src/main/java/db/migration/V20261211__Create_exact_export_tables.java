package db.migration;

import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Creates the tables of the Exact export: GL accounts per committee, Btw-codes and accounts per committee and product
 * title, membership types, and the settings row.
 *
 * <p>Only the structure is created here. The account numbers themselves are not in the repository; the treasurer
 * imports them in the admin panel.
 *
 * <p>Production runs Flyway with the history table in schema "event", while the application tables live in
 * schema "public", so all table references are schema-qualified.
 */
public class V20261211__Create_exact_export_tables extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS public.exact_committee_account (
                        committee varchar(255) PRIMARY KEY,
                        gl_account integer,
                        per_product boolean NOT NULL DEFAULT FALSE
                    )
                    """);
            statement.execute("CREATE SEQUENCE IF NOT EXISTS public.exact_product_mapping_seq INCREMENT BY 50");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS public.exact_product_mapping (
                        id integer PRIMARY KEY,
                        committee varchar(255) NOT NULL,
                        product_title varchar(255) NOT NULL,
                        gl_account integer,
                        vat_code varchar(255),
                        CONSTRAINT uk_exact_product_mapping UNIQUE (committee, product_title)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS public.exact_membership_type (
                        label varchar(255) PRIMARY KEY,
                        current_year_account integer,
                        reserve_account integer
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS public.exact_settings (
                        id integer PRIMARY KEY,
                        financial_year_start_month integer NOT NULL DEFAULT 8,
                        payment_condition_code varchar(255),
                        membership_current_year_fee double precision NOT NULL DEFAULT 5,
                        mollie_relation_code integer,
                        chpay_relation_code integer,
                        transaction_costs_account integer,
                        top_up_account integer
                    )
                    """);
        }
    }
}
