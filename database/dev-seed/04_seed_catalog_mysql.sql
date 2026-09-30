-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- Fixed reference values keep catalog fixtures repeatable across calendar days.
SET @seed_now := TIMESTAMP('2020-01-01', '00:00:00');
SET @seed_reference_date := DATE('2020-01-01');

INSERT INTO parks (code, name, address, description, status, open_time, close_time, max_capacity, image_url, image_alt, created_at, updated_at)
SELECT 'DEV-PARK-001', 'SmartPark Sài Gòn River', '2 Tôn Đức Thắng, Quận 1, TP. Hồ Chí Minh', 'Công viên chủ đề ven sông cho dữ liệu demo', 'ACTIVE', '08:00:00', '22:00:00', 12000, '/media/dev/parks/dev-park-001.jpg', 'SmartPark Sài Gòn River', @seed_now, @seed_now
WHERE NOT EXISTS (SELECT 1 FROM parks WHERE code = 'DEV-PARK-001');

INSERT INTO parks (code, name, address, description, status, open_time, close_time, max_capacity, image_url, image_alt, created_at, updated_at)
SELECT 'DEV-PARK-002', 'SmartPark Coastal Bay', '15 Võ Nguyên Giáp, Sơn Trà, Đà Nẵng', 'Công viên ven biển cho dữ liệu demo', 'ACTIVE', '08:30:00', '21:30:00', 9800, '/media/dev/parks/dev-park-002.jpg', 'SmartPark Coastal Bay', @seed_now, @seed_now
WHERE NOT EXISTS (SELECT 1 FROM parks WHERE code = 'DEV-PARK-002');

INSERT INTO parks (code, name, address, description, status, open_time, close_time, max_capacity, image_url, image_alt, created_at, updated_at)
SELECT 'DEV-PARK-003', 'SmartPark Highland Garden', '88 Trần Phú, Đà Lạt, Lâm Đồng', 'Công viên khí hậu cao nguyên cho dữ liệu demo', 'ACTIVE', '08:00:00', '20:30:00', 7600, '/media/dev/parks/dev-park-003.jpg', 'SmartPark Highland Garden', @seed_now, @seed_now
WHERE NOT EXISTS (SELECT 1 FROM parks WHERE code = 'DEV-PARK-003');

INSERT INTO zones (park_id, code, name, description, status, max_capacity, created_at, updated_at)
SELECT p.id, z.code, z.name, z.description, z.status, z.max_capacity, @seed_now, @seed_now
FROM parks p
JOIN (
  SELECT 'DEV-PARK-001' AS park_code, 'DEV-ZONE-001' AS code, 'Bến Cảng Ánh Sáng' AS name, 'Khu trò chơi gia đình ven sông' AS description, 'ACTIVE' AS status, 2400 AS max_capacity UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-ZONE-002', 'Thác Mây Nhiệt Đới', 'Khu trò chơi nước và giải nhiệt', 'ACTIVE', 2800 UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-ZONE-003', 'Quảng Trường Cảm Giác Mạnh', 'Khu tàu lượn và trò chơi tốc độ cao', 'ACTIVE', 3000 UNION ALL
  SELECT 'DEV-PARK-002', 'DEV-ZONE-004', 'Vịnh Gia Đình', 'Khu vui chơi gia đình và trẻ nhỏ', 'ACTIVE', 2200 UNION ALL
  SELECT 'DEV-PARK-002', 'DEV-ZONE-005', 'Cầu Gió Biển', 'Khu trải nghiệm ngoài trời', 'ACTIVE', 2500 UNION ALL
  SELECT 'DEV-PARK-002', 'DEV-ZONE-006', 'Hồ Bọt Mát', 'Khu công viên nước', 'ACTIVE', 2600 UNION ALL
  SELECT 'DEV-PARK-003', 'DEV-ZONE-007', 'Đồi Sương Sớm', 'Khu ngắm cảnh và trò chơi nhẹ', 'ACTIVE', 1800 UNION ALL
  SELECT 'DEV-PARK-003', 'DEV-ZONE-008', 'Thung Lũng Phiêu Lưu', 'Khu phiêu lưu ngoài trời', 'ACTIVE', 2100 UNION ALL
  SELECT 'DEV-PARK-003', 'DEV-ZONE-009', 'Ga Mây Đêm', 'Khu sự kiện và trò chơi tối', 'ACTIVE', 1900
) z ON z.park_code = p.code
WHERE NOT EXISTS (SELECT 1 FROM zones existing WHERE existing.code = z.code);

INSERT INTO rides (zone_id, ride_category_id, code, name, description, status, capacity, duration_seconds, min_height, max_height, image_url, image_alt, created_at, updated_at)
SELECT z.id, rc.id, seed.code, seed.name, seed.description, seed.status, seed.capacity, seed.duration_seconds, seed.min_height, seed.max_height, seed.image_url, seed.image_alt, @seed_now, @seed_now
FROM zones z
JOIN (
  SELECT 'DEV-ZONE-001' AS zone_code, 'DEV-RIDE-001' AS code, 'Vòng Quay Sông Đêm' AS name, 'DEV-Gia đình' AS category_name, 'Vòng quay ngắm cảnh ven sông' AS description, 'ACTIVE' AS status, 40 AS capacity, 540 AS duration_seconds, 0.0 AS min_height, 2.2 AS max_height, '/media/dev/rides/dev-ride-001.jpg' AS image_url, 'Vòng Quay Sông Đêm' AS image_alt UNION ALL
  SELECT 'DEV-ZONE-001', 'DEV-RIDE-002', 'Thuyền Sao Băng', 'DEV-Gia đình', 'Du thuyền mini cho nhóm gia đình', 'ACTIVE', 24, 360, 0.9, 2.2, '/media/dev/rides/dev-ride-002.jpg', 'Thuyền Sao Băng' UNION ALL
  SELECT 'DEV-ZONE-001', 'DEV-RIDE-003', 'Nhà Bóng Cầu Vồng', 'DEV-Gia đình', 'Khu vận động cho trẻ nhỏ', 'ACTIVE', 60, 900, 0.0, 1.6, '/media/dev/rides/dev-ride-003.jpg', 'Nhà Bóng Cầu Vồng' UNION ALL
  SELECT 'DEV-ZONE-002', 'DEV-RIDE-004', 'Trượt Sóng Xanh', 'DEV-Nước và thư giãn', 'Máng trượt nước xoắn đôi', 'ACTIVE', 28, 240, 1.2, 2.2, '/media/dev/rides/dev-ride-004.jpg', 'Trượt Sóng Xanh' UNION ALL
  SELECT 'DEV-ZONE-002', 'DEV-RIDE-005', 'Sông Lười Nhiệt Đới', 'DEV-Nước và thư giãn', 'Dòng sông lười quanh khu nhiệt đới', 'ACTIVE', 120, 1200, 0.0, 2.2, '/media/dev/rides/dev-ride-005.jpg', 'Sông Lười Nhiệt Đới' UNION ALL
  SELECT 'DEV-ZONE-002', 'DEV-RIDE-006', 'Mưa Sao Mát Lạnh', 'DEV-Nước và thư giãn', 'Khu phun sương và nước tương tác', 'ACTIVE', 80, 600, 0.0, 2.2, '/media/dev/rides/dev-ride-006.jpg', 'Mưa Sao Mát Lạnh' UNION ALL
  SELECT 'DEV-ZONE-003', 'DEV-RIDE-007', 'Tàu Lượn Bão Đêm', 'DEV-Tàu lượn cảm giác mạnh', 'Tàu lượn thép hai vòng xoắn', 'ACTIVE', 20, 150, 1.4, 2.2, '/media/dev/rides/dev-ride-007.jpg', 'Tàu Lượn Bão Đêm' UNION ALL
  SELECT 'DEV-ZONE-003', 'DEV-RIDE-008', 'Tháp Rơi Sét Xanh', 'DEV-Tàu lượn cảm giác mạnh', 'Tháp rơi tự do cao tầng', 'MAINTENANCE', 16, 120, 1.35, 2.2, '/media/dev/rides/dev-ride-008.jpg', 'Tháp Rơi Sét Xanh' UNION ALL
  SELECT 'DEV-ZONE-003', 'DEV-RIDE-009', 'Xe Đụng Hỏa Tốc', 'DEV-Gia đình', 'Xe đụng tốc độ cao cho nhóm bạn', 'ACTIVE', 30, 420, 1.0, 2.2, '/media/dev/rides/dev-ride-009.jpg', 'Xe Đụng Hỏa Tốc' UNION ALL
  SELECT 'DEV-ZONE-004', 'DEV-RIDE-010', 'Đu Quay Vỏ Sò', 'DEV-Gia đình', 'Đu quay nhẹ theo chủ đề biển', 'ACTIVE', 32, 480, 0.0, 2.2, '/media/dev/rides/dev-ride-010.jpg', 'Đu Quay Vỏ Sò' UNION ALL
  SELECT 'DEV-ZONE-004', 'DEV-RIDE-011', 'Tàu Nhỏ San Hô', 'DEV-Gia đình', 'Tàu mini vòng quanh rạn san hô', 'ACTIVE', 22, 300, 0.8, 2.2, '/media/dev/rides/dev-ride-011.jpg', 'Tàu Nhỏ San Hô' UNION ALL
  SELECT 'DEV-ZONE-004', 'DEV-RIDE-012', 'Mê Cung Hải Âu', 'DEV-Gia đình', 'Mê cung tương tác cho cả nhà', 'ACTIVE', 50, 900, 0.0, 2.2, '/media/dev/rides/dev-ride-012.jpg', 'Mê Cung Hải Âu' UNION ALL
  SELECT 'DEV-ZONE-005', 'DEV-RIDE-013', 'Zipline Gió Biển', 'DEV-Tàu lượn cảm giác mạnh', 'Đường trượt dây ngắm biển', 'ACTIVE', 18, 210, 1.35, 2.2, '/media/dev/rides/dev-ride-013.jpg', 'Zipline Gió Biển' UNION ALL
  SELECT 'DEV-ZONE-005', 'DEV-RIDE-014', 'Xe Leo Dốc Đại Dương', 'DEV-Tàu lượn cảm giác mạnh', 'Xe vượt dốc và khúc cua nhanh', 'ACTIVE', 20, 180, 1.3, 2.2, '/media/dev/rides/dev-ride-014.jpg', 'Xe Leo Dốc Đại Dương' UNION ALL
  SELECT 'DEV-ZONE-005', 'DEV-RIDE-015', 'Sân Phun Cát', 'DEV-Gia đình', 'Khu vui chơi tương tác ngoài trời', 'ACTIVE', 70, 720, 0.0, 2.2, '/media/dev/rides/dev-ride-015.jpg', 'Sân Phun Cát' UNION ALL
  SELECT 'DEV-ZONE-006', 'DEV-RIDE-016', 'Ống Trượt Bọt Sóng', 'DEV-Nước và thư giãn', 'Ống trượt nước nhiều làn', 'ACTIVE', 36, 220, 1.1, 2.2, '/media/dev/rides/dev-ride-016.jpg', 'Ống Trượt Bọt Sóng' UNION ALL
  SELECT 'DEV-ZONE-006', 'DEV-RIDE-017', 'Bể Tạo Sóng Hoàng Hôn', 'DEV-Nước và thư giãn', 'Bể tạo sóng theo chu kỳ', 'ACTIVE', 140, 900, 0.0, 2.2, '/media/dev/rides/dev-ride-017.jpg', 'Bể Tạo Sóng Hoàng Hôn' UNION ALL
  SELECT 'DEV-ZONE-006', 'DEV-RIDE-018', 'Lâu Đài Nước Cầu Vồng', 'DEV-Nước và thư giãn', 'Khu nước liên hoàn cho trẻ em', 'ACTIVE', 90, 840, 0.0, 1.6, '/media/dev/rides/dev-ride-018.jpg', 'Lâu Đài Nước Cầu Vồng' UNION ALL
  SELECT 'DEV-ZONE-007', 'DEV-RIDE-019', 'Xe Lửa Mây Sớm', 'DEV-Gia đình', 'Xe lửa ngắm cảnh đồi sương', 'ACTIVE', 28, 600, 0.0, 2.2, '/media/dev/rides/dev-ride-019.jpg', 'Xe Lửa Mây Sớm' UNION ALL
  SELECT 'DEV-ZONE-007', 'DEV-RIDE-020', 'Vườn Đom Đóm', 'DEV-Gia đình', 'Khu trải nghiệm ánh sáng cho trẻ em', 'ACTIVE', 55, 900, 0.0, 2.2, '/media/dev/rides/dev-ride-020.jpg', 'Vườn Đom Đóm' UNION ALL
  SELECT 'DEV-ZONE-007', 'DEV-RIDE-021', 'Cầu Kính Sương Mù', 'DEV-Gia đình', 'Cầu kính ngắn với hiệu ứng sương', 'ACTIVE', 40, 300, 1.0, 2.2, '/media/dev/rides/dev-ride-021.jpg', 'Cầu Kính Sương Mù' UNION ALL
  SELECT 'DEV-ZONE-008', 'DEV-RIDE-022', 'Xe Trượt Thung Lũng', 'DEV-Tàu lượn cảm giác mạnh', 'Xe trượt địa hình ngoài trời', 'ACTIVE', 18, 190, 1.35, 2.2, '/media/dev/rides/dev-ride-022.jpg', 'Xe Trượt Thung Lũng' UNION ALL
  SELECT 'DEV-ZONE-008', 'DEV-RIDE-023', 'Leo Núi Mây Trắng', 'DEV-Gia đình', 'Tường leo núi nhiều độ khó', 'ACTIVE', 24, 480, 1.1, 2.2, '/media/dev/rides/dev-ride-023.jpg', 'Leo Núi Mây Trắng' UNION ALL
  SELECT 'DEV-ZONE-008', 'DEV-RIDE-024', 'Rừng Dây Phiêu Lưu', 'DEV-Gia đình', 'Đường dây thử thách nhiều chặng', 'TEMPORARY_STOP', 20, 900, 1.2, 2.2, '/media/dev/rides/dev-ride-024.jpg', 'Rừng Dây Phiêu Lưu' UNION ALL
  SELECT 'DEV-ZONE-009', 'DEV-RIDE-025', 'Carousel Sao Đêm', 'DEV-Gia đình', 'Carousel chủ đề thiên văn', 'ACTIVE', 34, 360, 0.0, 2.2, '/media/dev/rides/dev-ride-025.jpg', 'Carousel Sao Đêm' UNION ALL
  SELECT 'DEV-ZONE-009', 'DEV-RIDE-026', 'Tàu Tốc Hành Bắc Cực', 'DEV-Tàu lượn cảm giác mạnh', 'Tàu tốc hành ban đêm', 'ACTIVE', 20, 170, 1.35, 2.2, '/media/dev/rides/dev-ride-026.jpg', 'Tàu Tốc Hành Bắc Cực' UNION ALL
  SELECT 'DEV-ZONE-009', 'DEV-RIDE-027', 'Nhà Ma Sương Khuya', 'DEV-Gia đình', 'Nhà ma tương tác mức nhẹ', 'ACTIVE', 26, 480, 1.0, 2.2, '/media/dev/rides/dev-ride-027.jpg', 'Nhà Ma Sương Khuya'
) seed ON seed.zone_code = z.code
JOIN ride_categories rc ON rc.name = seed.category_name
WHERE NOT EXISTS (SELECT 1 FROM rides existing WHERE existing.code = seed.code);

-- Remove duplicate assignments created by the former timestamp-based predicate.
DELETE duplicate_assignment
FROM employee_park_assignments duplicate_assignment
JOIN employee_park_assignments keeper
  ON keeper.employee_id = duplicate_assignment.employee_id
 AND keeper.park_id = duplicate_assignment.park_id
 AND keeper.assignment_role = duplicate_assignment.assignment_role
 AND keeper.id < duplicate_assignment.id
JOIN employees e ON e.id = duplicate_assignment.employee_id
WHERE e.phone LIKE '+84090000010%';

INSERT INTO employee_park_assignments (employee_id, park_id, assignment_role, status, assigned_from, assigned_until, created_at, updated_at)
SELECT e.id, p.id, a.assignment_role, 'ACTIVE', DATE_SUB(@seed_reference_date, INTERVAL 120 DAY), NULL, @seed_now, @seed_now
FROM employees e
JOIN (
  SELECT '+840900000101' AS phone, 'DEV-PARK-001' AS park_code, 'OPERATIONS_SUPERVISOR' AS assignment_role UNION ALL
  SELECT '+840900000102', 'DEV-PARK-002', 'GUEST_SERVICES' UNION ALL
  SELECT '+840900000103', 'DEV-PARK-003', 'MAINTENANCE_TECH' UNION ALL
  SELECT '+840900000104', 'DEV-PARK-001', 'SAFETY_OFFICER'
) a ON a.phone = e.phone
JOIN parks p ON p.code = a.park_code
WHERE NOT EXISTS (
  SELECT 1
  FROM employee_park_assignments ep
  WHERE ep.employee_id = e.id
    AND ep.park_id = p.id
    AND ep.assignment_role = a.assignment_role
);

INSERT INTO ticket_types (
  park_id, name, description, status, type, standard_price, min_price, max_price,
  total_quantity, available_quantity, reserved_quantity, sold_quantity, version, created_at
)
SELECT p.id, seed.name, seed.description, 'ACTIVE', seed.ticket_type, seed.standard_price, seed.min_price, seed.max_price,
       seed.total_quantity, seed.available_quantity, 0, 0, 0, @seed_now
FROM parks p
JOIN (
  SELECT 'DEV-PARK-001' AS park_code, 'DEV-TICKET-DAY' AS name, 'Vé ngày tiêu chuẩn ngày thường' AS description, 'DAILY' AS ticket_type, 650000 AS standard_price, 550000 AS min_price, 720000 AS max_price, 25000 AS total_quantity, 25000 AS available_quantity UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-TICKET-WEEKEND', 'Vé ngày cuối tuần', 'DAILY', 780000, 680000, 860000, 18000, 18000 UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-TICKET-CHILD', 'Vé trẻ em theo chiều cao', 'CHILD', 390000, 320000, 450000, 12000, 12000 UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-TICKET-FAMILY', 'Gói vé gia đình 4 người', 'DAILY', 2100000, 1900000, 2350000, 8000, 8000 UNION ALL
  SELECT 'DEV-PARK-001', 'DEV-TICKET-VIP', 'Vé ưu tiên lối nhanh', 'VIP', 1350000, 1200000, 1500000, 6000, 6000 UNION ALL
  SELECT 'DEV-PARK-002', 'DEV-TICKET-DAY-BAY', 'Vé ngày công viên biển', 'DAILY', 620000, 540000, 710000, 20000, 20000 UNION ALL
  SELECT 'DEV-PARK-003', 'DEV-TICKET-DAY-HILL', 'Vé ngày công viên cao nguyên', 'DAILY', 580000, 500000, 660000, 16000, 16000
) seed ON seed.park_code = p.code
WHERE NOT EXISTS (
  SELECT 1 FROM ticket_types tt WHERE tt.park_id = p.id AND tt.name = seed.name
);

INSERT INTO promotions (end_date, start_date, value, created_at, name, description, discount_type, status)
SELECT DATE_ADD(@seed_reference_date, INTERVAL 60 DAY), DATE_SUB(@seed_reference_date, INTERVAL 15 DAY), 10.00, @seed_now, 'DEV-SUMMER-10', 'Giảm 10 phần trăm cho dữ liệu demo mùa hè', 'PERCENTAGE', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM promotions WHERE name = 'DEV-SUMMER-10');

INSERT INTO promotions (end_date, start_date, value, created_at, name, description, discount_type, status)
SELECT DATE_ADD(@seed_reference_date, INTERVAL 30 DAY), @seed_reference_date, 120000.00, @seed_now, 'DEV-FAMILY-120K', 'Giảm trực tiếp cho gói gia đình', 'FIXED_AMOUNT', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM promotions WHERE name = 'DEV-FAMILY-120K');

INSERT INTO coupons (current_uses, discount_amount, max_uses, min_order_value, promotion_id, code, status)
SELECT 0, 100000.00, 300, 1000000.00, p.id, 'DEV-COUPON-100K', 'ACTIVE'
FROM promotions p
WHERE p.name = 'DEV-FAMILY-120K'
  AND NOT EXISTS (SELECT 1 FROM coupons WHERE code = 'DEV-COUPON-100K');

INSERT INTO ticket_pricings (date, dynamic_price, created_at, ticket_type_id, override_reason)
SELECT @seed_reference_date, ROUND(tt.standard_price * 1.08, 2), @seed_now, tt.id, 'Weekend uplift for dev demo'
FROM ticket_types tt
WHERE tt.name IN ('DEV-TICKET-WEEKEND', 'DEV-TICKET-VIP')
  AND NOT EXISTS (
    SELECT 1 FROM ticket_pricings tp WHERE tp.ticket_type_id = tt.id AND tp.date = @seed_reference_date
  );

-- The old rolling-date seed left one pricing row per execution day. Keep the
-- single deterministic pricing date owned by this DEV fixture.
DELETE FROM ticket_pricings
WHERE override_reason = 'Weekend uplift for dev demo'
  AND date <> @seed_reference_date;
