-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION
-- Password hash below is a valid bcrypt sample hash commonly used in development.
-- Replace it with an application-generated bcrypt hash before using login flows.

-- Fixed reference values keep non-traffic fixture data byte-for-byte repeatable.
SET @seed_now := TIMESTAMP('2020-01-01', '00:00:00');
SET @seed_reference_date := DATE('2020-01-01');
SET @dev_bcrypt := '$2a$10$7EqJtq98hPqEX7fNZaFWoOHiW3VxZ3rroWAt4EvsC0Bpvy.buk..';

INSERT INTO users (email, username, password_hash, status, created_at, updated_at, failed_login_attempts, locked_until)
SELECT 'dev.admin@smartpark.local', 'dev.admin', @dev_bcrypt, 'ACTIVE', @seed_now, @seed_now, 0, NULL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'dev.admin@smartpark.local');

INSERT INTO users (email, username, password_hash, status, created_at, updated_at, failed_login_attempts, locked_until)
SELECT email_value, username_value, @dev_bcrypt, 'ACTIVE', @seed_now, @seed_now, 0, NULL
FROM (
  SELECT 'dev.staff01@smartpark.local' AS email_value, 'dev.staff01' AS username_value UNION ALL
  SELECT 'dev.staff02@smartpark.local', 'dev.staff02' UNION ALL
  SELECT 'dev.staff03@smartpark.local', 'dev.staff03' UNION ALL
  SELECT 'dev.staff04@smartpark.local', 'dev.staff04' UNION ALL
  SELECT 'dev.customer01@smartpark.local', 'dev.customer01' UNION ALL
  SELECT 'dev.customer02@smartpark.local', 'dev.customer02' UNION ALL
  SELECT 'dev.customer03@smartpark.local', 'dev.customer03' UNION ALL
  SELECT 'dev.customer04@smartpark.local', 'dev.customer04' UNION ALL
  SELECT 'dev.customer05@smartpark.local', 'dev.customer05' UNION ALL
  SELECT 'dev.customer06@smartpark.local', 'dev.customer06'
) seed
WHERE NOT EXISTS (
  SELECT 1 FROM users u WHERE u.email = seed.email_value
);

INSERT INTO user_roles (role_id, user_id)
SELECT r.id, u.id
FROM users u
JOIN roles r ON r.code = 'DEV_ADMIN'
WHERE u.email = 'dev.admin@smartpark.local'
  AND NOT EXISTS (
    SELECT 1 FROM user_roles ur WHERE ur.role_id = r.id AND ur.user_id = u.id
  );

INSERT INTO user_roles (role_id, user_id)
SELECT r.id, u.id
FROM users u
JOIN roles r ON r.code = 'DEV_EMPLOYEE'
WHERE u.email IN (
  'dev.staff01@smartpark.local',
  'dev.staff02@smartpark.local',
  'dev.staff03@smartpark.local',
  'dev.staff04@smartpark.local'
)
  AND NOT EXISTS (
    SELECT 1 FROM user_roles ur WHERE ur.role_id = r.id AND ur.user_id = u.id
  );

INSERT INTO user_roles (role_id, user_id)
SELECT r.id, u.id
FROM users u
JOIN roles r ON r.code = 'DEV_CUSTOMER'
WHERE u.email LIKE 'dev.customer%@smartpark.local'
  AND NOT EXISTS (
    SELECT 1 FROM user_roles ur WHERE ur.role_id = r.id AND ur.user_id = u.id
  );

INSERT INTO employees (user_id, phone, email, full_name, status, hire_date, salary, created_at, updated_at)
SELECT u.id, '+840900000101', 'dev.staff01@smartpark.local', 'Nguyen Minh Khoa', 'ACTIVE', DATE_SUB(@seed_reference_date, INTERVAL 420 DAY), 18000000, @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.staff01@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM employees WHERE phone = '+840900000101');

INSERT INTO employees (user_id, phone, email, full_name, status, hire_date, salary, created_at, updated_at)
SELECT u.id, '+840900000102', 'dev.staff02@smartpark.local', 'Tran Bao Anh', 'ACTIVE', DATE_SUB(@seed_reference_date, INTERVAL 360 DAY), 16500000, @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.staff02@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM employees WHERE phone = '+840900000102');

INSERT INTO employees (user_id, phone, email, full_name, status, hire_date, salary, created_at, updated_at)
SELECT u.id, '+840900000103', 'dev.staff03@smartpark.local', 'Le Quoc Dat', 'ACTIVE', DATE_SUB(@seed_reference_date, INTERVAL 280 DAY), 17200000, @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.staff03@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM employees WHERE phone = '+840900000103');

INSERT INTO employees (user_id, phone, email, full_name, status, hire_date, salary, created_at, updated_at)
SELECT u.id, '+840900000104', 'dev.staff04@smartpark.local', 'Pham Thu Ha', 'ACTIVE', DATE_SUB(@seed_reference_date, INTERVAL 240 DAY), 16000000, @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.staff04@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM employees WHERE phone = '+840900000104');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000201', 'Vu Gia Han', 'Quận 1, TP. Hồ Chí Minh', 'FEMALE', 'ACTIVE', '1996-04-18', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer01@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000201');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000202', 'Nguyen Duc Nam', 'Quận 7, TP. Hồ Chí Minh', 'MALE', 'ACTIVE', '1991-09-11', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer02@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000202');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000203', 'Tran My Linh', 'Biên Hòa, Đồng Nai', 'FEMALE', 'ACTIVE', '1998-01-03', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer03@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000203');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000204', 'Le Hoang Phuc', 'Thủ Đức, TP. Hồ Chí Minh', 'MALE', 'ACTIVE', '1988-06-26', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer04@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000204');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000205', 'Pham Quynh Trang', 'Dĩ An, Bình Dương', 'FEMALE', 'ACTIVE', '1994-12-07', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer05@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000205');

INSERT INTO customers (user_id, phone, full_name, address, gender, status, birth_date, created_at, updated_at)
SELECT u.id, '+840911000206', 'Do Thanh Son', 'Vũng Tàu, Bà Rịa - Vũng Tàu', 'MALE', 'ACTIVE', '1985-03-22', @seed_now, @seed_now
FROM users u
WHERE u.email = 'dev.customer06@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM customers WHERE phone = '+840911000206');

INSERT INTO employee_departments (department_id, employee_id, start_date, end_date)
SELECT d.id, e.id, DATE_SUB(@seed_reference_date, INTERVAL 180 DAY), NULL
FROM departments d
JOIN employees e ON e.phone = '+840900000101'
WHERE d.code = 'DEV-OPS'
  AND NOT EXISTS (
    SELECT 1 FROM employee_departments ed WHERE ed.department_id = d.id AND ed.employee_id = e.id
  );

INSERT INTO employee_departments (department_id, employee_id, start_date, end_date)
SELECT d.id, e.id, DATE_SUB(@seed_reference_date, INTERVAL 180 DAY), NULL
FROM departments d
JOIN employees e ON e.phone = '+840900000102'
WHERE d.code = 'DEV-OPS'
  AND NOT EXISTS (
    SELECT 1 FROM employee_departments ed WHERE ed.department_id = d.id AND ed.employee_id = e.id
  );

INSERT INTO employee_departments (department_id, employee_id, start_date, end_date)
SELECT d.id, e.id, DATE_SUB(@seed_reference_date, INTERVAL 180 DAY), NULL
FROM departments d
JOIN employees e ON e.phone IN ('+840900000103', '+840900000104')
WHERE d.code = 'DEV-SAFE'
  AND NOT EXISTS (
    SELECT 1 FROM employee_departments ed WHERE ed.department_id = d.id AND ed.employee_id = e.id
  );
