-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

DELIMITER //

DROP PROCEDURE IF EXISTS validate_dev_environment//

CREATE PROCEDURE validate_dev_environment()
BEGIN
    DECLARE active_schema VARCHAR(255);
    DECLARE client_charset VARCHAR(64);
    DECLARE connection_charset VARCHAR(64);

    SET active_schema = DATABASE();
    SET client_charset = @@character_set_client;
    SET connection_charset = @@character_set_connection;

    IF active_schema IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'ABORT: no schema selected';
    END IF;

    IF LOWER(active_schema) <> 'smartpark_db' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'ABORT: unexpected database schema';
    END IF;

    IF LOWER(active_schema) REGEXP 'prod|production|live' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'ABORT: production-like schema detected';
    END IF;

    IF LOWER(client_charset) <> 'utf8mb4' OR LOWER(connection_charset) <> 'utf8mb4' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'ABORT: mysql client and connection must use utf8mb4';
    END IF;
END//

CALL validate_dev_environment()//

DROP PROCEDURE validate_dev_environment//

DELIMITER ;

SELECT CONCAT('OK: validated schema ', DATABASE()) AS environment_check;
SELECT @@character_set_client AS client_charset,
       @@character_set_connection AS connection_charset,
       @@character_set_results AS result_charset;

SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'smartpark_db'
  AND table_name IN (
    'roles',
    'user_roles',
    'users',
    'customers',
    'employees',
    'departments',
    'employee_departments',
    'employee_park_assignments',
    'parks',
    'zones',
    'ride_categories',
    'rides',
    'ticket_types',
    'ticket_pricings',
    'promotions',
    'coupons',
    'carts',
    'cart_items',
    'bookings',
    'orders',
    'order_items',
    'payment_methods',
    'payments',
    'ticket_inventory_reservations',
    'tickets',
    'check_ins',
    'incidents',
    'ride_maintenances',
    'knowledge_categories',
    'knowledge_articles',
    'faq',
    'transaction_outbox',
    'analytics_events',
    'processed_event',
    'audit_logs'
  )
ORDER BY table_name;

SELECT
    table_name,
    table_rows
FROM information_schema.tables
WHERE table_schema = 'smartpark_db'
  AND table_name IN (
    'users',
    'customers',
    'employees',
    'parks',
    'zones',
    'rides',
    'ticket_types',
    'orders',
    'payments',
    'tickets',
    'check_ins',
    'incidents',
    'ride_maintenances',
    'knowledge_categories',
    'knowledge_articles',
    'faq',
    'transaction_outbox'
  )
ORDER BY table_name;
