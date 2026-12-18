# Oracle database setup

The backend expects Oracle Database 19c or newer (or a compatible Oracle Free container) and a database service such as `FREEPDB1`.

1. Create a schema/user and grant it permission to connect and create tables, indexes, and sequences/identity columns.
2. Connect as that schema and execute, in order:
   - `DATABASE/01_create_tables.sql`
   - `DATABASE/02_constraints_indexes.sql`
   - `DATABASE/03_seed_menu_data.sql`
   - `DATABASE/05_sample_inventory.sql`
3. Register a customer using the application, edit the email in `DATABASE/04_admin_user.sql` to match, then run that script to grant the account admin access.
4. Configure `ORACLE_JDBC_URL`, `ORACLE_DB_USERNAME`, and `ORACLE_DB_PASSWORD`.

The schema uses identity columns and requires Oracle 12c or newer. DDL is intentionally managed by the scripts; JPA is set to `ddl-auto=validate` and will fail startup if the schema does not match.

`06_analytics_queries.sql` contains optional read-only examples and does not need to be run as setup.

