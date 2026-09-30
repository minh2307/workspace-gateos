-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- Keep Vietnamese literals as UTF-8 even when this entrypoint is invoked by a
-- mysql client whose platform default is latin1.
SET NAMES utf8mb4;

SOURCE database/dev-seed/01_validate_environment.sql;
SOURCE database/dev-seed/02_seed_reference_data_mysql.sql;
SOURCE database/dev-seed/03_seed_users_employees_mysql.sql;
SOURCE database/dev-seed/04_seed_catalog_mysql.sql;
SOURCE database/dev-seed/05_seed_operations_mysql.sql;
SOURCE database/dev-seed/06_seed_knowledge_mysql.sql;
SOURCE database/dev-seed/07_seed_orders_payments_tickets_mysql.sql;
SOURCE database/dev-seed/09_validate_mysql_seed.sql;
