-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- Fixed audit timestamp: seed metadata must not drift between executions.
SET @seed_now := TIMESTAMP('2020-01-01', '00:00:00');

INSERT INTO roles (code, name, description, created_at)
SELECT 'DEV_ADMIN', 'DEV_ADMIN', 'Development-only admin role', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'DEV_ADMIN');

INSERT INTO roles (code, name, description, created_at)
SELECT 'DEV_EMPLOYEE', 'DEV_EMPLOYEE', 'Development-only employee role', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'DEV_EMPLOYEE');

INSERT INTO roles (code, name, description, created_at)
SELECT 'DEV_CUSTOMER', 'DEV_CUSTOMER', 'Development-only customer role', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE code = 'DEV_CUSTOMER');

INSERT INTO departments (code, name, description, created_at)
SELECT 'DEV-OPS', 'Vận hành công viên', 'Bộ phận vận hành cho dữ liệu demo', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE code = 'DEV-OPS');

INSERT INTO departments (code, name, description, created_at)
SELECT 'DEV-SAFE', 'An toàn và kỹ thuật', 'Bộ phận an toàn và bảo trì cho dữ liệu demo', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE code = 'DEV-SAFE');

INSERT INTO ride_categories (name, description, created_at)
SELECT 'DEV-Tàu lượn cảm giác mạnh', 'Nhóm trò chơi cảm giác mạnh cho dữ liệu demo', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM ride_categories WHERE name = 'DEV-Tàu lượn cảm giác mạnh');

INSERT INTO ride_categories (name, description, created_at)
SELECT 'DEV-Gia đình', 'Nhóm trò chơi gia đình cho dữ liệu demo', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM ride_categories WHERE name = 'DEV-Gia đình');

INSERT INTO ride_categories (name, description, created_at)
SELECT 'DEV-Nước và thư giãn', 'Nhóm trò chơi nước và thư giãn cho dữ liệu demo', @seed_now
WHERE NOT EXISTS (SELECT 1 FROM ride_categories WHERE name = 'DEV-Nước và thư giãn');

INSERT INTO payment_methods (code, name, provider, status)
SELECT 'PAYOS', 'PayOS', 'PAYOS', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM payment_methods WHERE code = 'PAYOS');

INSERT INTO payment_methods (code, name, provider, status)
SELECT 'PAYOS_QR', 'PayOS QR', 'PAYOS', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM payment_methods WHERE code = 'PAYOS_QR');
