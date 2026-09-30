-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

DELETE FROM check_ins
WHERE scanner_id LIKE 'DEV-SCANNER-%';

DELETE FROM tickets
WHERE ticket_code LIKE 'DEV-ORDER-%';

DELETE FROM ticket_inventory_reservations
WHERE reservation_code LIKE 'DEV-INV-%';

DELETE FROM payments
WHERE payment_code LIKE 'DEV-PAY-%';

DELETE FROM order_items
WHERE order_id IN (SELECT id FROM orders WHERE order_code LIKE 'DEV-ORDER-%');

DELETE FROM orders
WHERE order_code LIKE 'DEV-ORDER-%';

DELETE FROM bookings
WHERE booking_code LIKE 'DEV-BOOK-%';

DELETE FROM cart_items
WHERE cart_id IN (
  SELECT c.id
  FROM carts c
  JOIN users u ON u.id = c.user_id
  WHERE u.email LIKE 'dev.customer%@smartpark.local'
);

DELETE FROM carts
WHERE user_id IN (
  SELECT id FROM users WHERE email LIKE 'dev.customer%@smartpark.local'
);

DELETE FROM ride_maintenances
WHERE reason LIKE 'Bảo dưỡng demo chu kỳ #%';

DELETE FROM incidents
WHERE description LIKE 'Sự cố demo số %';

DELETE FROM faq
WHERE question IN (
  'Công viên mở cửa lúc mấy giờ?',
  'Vé cuối tuần có khác vé ngày thường không?',
  'Vé VIP có quyền lợi gì?',
  'Thanh toán PayOS pending có nhận được vé không?',
  'Thanh toán thất bại có bị trừ tiền không?',
  'Có thể hoàn tiền sau khi check-in không?',
  'Trẻ em đi tàu lượn cần điều kiện gì?',
  'Có được mang đồ ăn lên ride không?',
  'Mất email vé phải làm sao?',
  'Check-in giờ cao điểm là khi nào?',
  'Có khu gửi đồ không?',
  'Nhóm gia đình nên mua loại vé nào?',
  'Có khu nào phù hợp trẻ nhỏ?',
  'Có thể đổi ngày sử dụng vé không?',
  'Vé theo park dùng ở park khác được không?'
);

DELETE FROM knowledge_articles
WHERE slug LIKE 'dev-%';

DELETE FROM knowledge_categories
WHERE code LIKE 'DEV-KCAT-%';

DELETE FROM coupons
WHERE code LIKE 'DEV-%';

DELETE FROM promotions
WHERE name LIKE 'DEV-%';

DELETE FROM ticket_pricings
WHERE override_reason = 'Weekend uplift for dev demo';

DELETE FROM employee_park_assignments
WHERE employee_id IN (SELECT id FROM employees WHERE phone LIKE '+84090000010%');

DELETE FROM employee_departments
WHERE employee_id IN (SELECT id FROM employees WHERE phone LIKE '+84090000010%');

DELETE FROM employees
WHERE phone LIKE '+84090000010%';

DELETE FROM customers
WHERE phone LIKE '+8409110002%';

DELETE FROM user_roles
WHERE user_id IN (SELECT id FROM users WHERE email LIKE 'dev.%@smartpark.local');

DELETE FROM users
WHERE email LIKE 'dev.%@smartpark.local';

DELETE FROM ticket_types
WHERE name LIKE 'DEV-TICKET-%';

DELETE FROM rides
WHERE code LIKE 'DEV-RIDE-%';

DELETE FROM zones
WHERE code LIKE 'DEV-ZONE-%';

DELETE FROM parks
WHERE code LIKE 'DEV-PARK-%';

DELETE FROM ride_categories
WHERE name IN ('DEV-Tàu lượn cảm giác mạnh', 'DEV-Gia đình', 'DEV-Nước và thư giãn')
  AND NOT EXISTS (SELECT 1 FROM rides r WHERE r.ride_category_id = ride_categories.id);

DELETE FROM departments
WHERE code LIKE 'DEV-%';

DELETE FROM roles
WHERE code LIKE 'DEV_%';

DELETE FROM transaction_outbox
WHERE aggregate_id LIKE 'DEV-%' OR event_id LIKE 'DEV-%';
