-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- Traffic dates roll with the calendar, while the textual business keys below
-- remain stable. Re-running the seed updates the same logical records.
SET @seed_anchor_date := CURRENT_DATE;

DROP TEMPORARY TABLE IF EXISTS dev_incident_plan;
CREATE TEMPORARY TABLE dev_incident_plan (
  incident_code VARCHAR(50) PRIMARY KEY,
  zone_code VARCHAR(20) NOT NULL,
  reporter_phone VARCHAR(20) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  severity ENUM('LOW', 'MEDIUM', 'HIGH', 'CRITICAL') NOT NULL,
  status ENUM('OPEN', 'INVESTIGATING', 'RESOLVED', 'CLOSED') NOT NULL,
  description_text TEXT NOT NULL,
  resolution_text TEXT NULL
);

INSERT INTO dev_incident_plan (
  incident_code, zone_code, reporter_phone, created_at,
  severity, status, description_text, resolution_text
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 36
)
SELECT
  CONCAT('DEV-INC-', LPAD(n, 3, '0')) AS incident_code,
  ELT(((n - 1) MOD 9) + 1,
      'DEV-ZONE-001','DEV-ZONE-002','DEV-ZONE-003','DEV-ZONE-004','DEV-ZONE-005',
      'DEV-ZONE-006','DEV-ZONE-007','DEV-ZONE-008','DEV-ZONE-009') AS zone_code,
  ELT(((n - 1) MOD 4) + 1,
      '+840900000101', '+840900000102', '+840900000103', '+840900000104') AS reporter_phone,
  DATE_SUB(TIMESTAMP(@seed_anchor_date, '08:20:00'), INTERVAL (((n * 17) MOD 90) + 1) DAY)
    + INTERVAL ((n MOD 8) * 83) MINUTE AS created_at,
  ELT(((n - 1) MOD 4) + 1, 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL') AS severity,
  ELT(((n - 1) MOD 4) + 1, 'RESOLVED', 'OPEN', 'INVESTIGATING', 'CLOSED') AS status,
  CONCAT('Sự cố demo số ', n, ' tại khu ', ELT(((n - 1) MOD 9) + 1, 'Ánh Sáng', 'Nhiệt Đới', 'Cảm Giác Mạnh', 'Gia Đình', 'Gió Biển', 'Hồ Bọt', 'Sương Sớm', 'Phiêu Lưu', 'Ga Mây')) AS description_text,
  CASE
    WHEN ((n - 1) MOD 4) IN (0, 3) THEN CONCAT('Đã xử lý và đóng sự cố demo số ', n)
    ELSE NULL
  END AS resolution_text
FROM seq;

-- Collapse rows produced by older rolling-timestamp seed versions. The stable
-- incident business key is the deterministic demo description.
DELETE duplicate_incident
FROM incidents duplicate_incident
JOIN incidents keeper
  ON keeper.description = duplicate_incident.description
 AND keeper.id < duplicate_incident.id
WHERE duplicate_incident.description LIKE 'Sự cố demo số %';

INSERT INTO incidents (created_at, reporter_id, zone_id, description, resolution_details, severity, status)
SELECT p.created_at, e.id, z.id, p.description_text, p.resolution_text, p.severity, p.status
FROM dev_incident_plan p
JOIN zones z ON z.code = p.zone_code
JOIN employees e ON e.phone = p.reporter_phone
WHERE NOT EXISTS (
  SELECT 1
  FROM incidents i
  WHERE i.description = p.description_text
);

UPDATE incidents i
JOIN dev_incident_plan p ON p.description_text = i.description
JOIN zones z ON z.code = p.zone_code
JOIN employees e ON e.phone = p.reporter_phone
SET
  i.created_at = p.created_at,
  i.reporter_id = e.id,
  i.zone_id = z.id,
  i.resolution_details = p.resolution_text,
  i.severity = p.severity,
  i.status = p.status;

DROP TEMPORARY TABLE IF EXISTS dev_maintenance_plan;
CREATE TEMPORARY TABLE dev_maintenance_plan (
  maintenance_code VARCHAR(50) PRIMARY KEY,
  ride_code VARCHAR(20) NOT NULL,
  tech_phone VARCHAR(20) NULL,
  scheduled_date DATE NULL,
  completion_date DATE NULL,
  start_time DATETIME(6) NOT NULL,
  end_time DATETIME(6) NOT NULL,
  status ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'AWAITING_REVIEW') NOT NULL,
  cost DECIMAL(15,2) NULL,
  reason_text VARCHAR(255) NULL,
  description_text TEXT NULL,
  notes_text TEXT NULL
);

INSERT INTO dev_maintenance_plan (
  maintenance_code, ride_code, tech_phone, scheduled_date, completion_date,
  start_time, end_time, status, cost, reason_text, description_text, notes_text
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 24
)
SELECT
  CONCAT('DEV-MNT-', LPAD(n, 3, '0')) AS maintenance_code,
  ELT(((n - 1) MOD 12) + 1,
      'DEV-RIDE-004','DEV-RIDE-007','DEV-RIDE-008','DEV-RIDE-013','DEV-RIDE-016','DEV-RIDE-017',
      'DEV-RIDE-022','DEV-RIDE-024','DEV-RIDE-026','DEV-RIDE-005','DEV-RIDE-020','DEV-RIDE-027') AS ride_code,
  ELT(((n - 1) MOD 2) + 1, '+840900000103', '+840900000104') AS tech_phone,
  DATE_SUB(@seed_anchor_date, INTERVAL (((n * 29) MOD 90) + 1) DAY) AS scheduled_date,
  CASE
    WHEN (n MOD 4) IN (1, 2) THEN DATE_SUB(@seed_anchor_date, INTERVAL (((n * 29) MOD 90) + 1) DAY)
    ELSE NULL
  END AS completion_date,
  DATE_SUB(TIMESTAMP(@seed_anchor_date, '06:30:00'), INTERVAL (((n * 29) MOD 90) + 1) DAY)
    + INTERVAL ((n MOD 4) * 35) MINUTE AS start_time,
  DATE_SUB(TIMESTAMP(@seed_anchor_date, '10:45:00'), INTERVAL (((n * 29) MOD 90) + 1) DAY)
    + INTERVAL ((n MOD 3) * 40) MINUTE AS end_time,
  ELT(((n - 1) MOD 5) + 1, 'COMPLETED', 'SCHEDULED', 'IN_PROGRESS', 'AWAITING_REVIEW', 'COMPLETED') AS status,
  2500000 + (n * 175000) AS cost,
  CONCAT('Bảo dưỡng demo chu kỳ #', n) AS reason_text,
  CONCAT('Kiểm tra kỹ thuật định kỳ cho ride demo #', n) AS description_text,
  CONCAT('Ghi chú dev cho maintenance #', n) AS notes_text
FROM seq;

-- Collapse rows produced by older rolling-timestamp seed versions. The stable
-- maintenance business key is its deterministic cycle reason.
DELETE duplicate_maintenance
FROM ride_maintenances duplicate_maintenance
JOIN ride_maintenances keeper
  ON keeper.reason = duplicate_maintenance.reason
 AND keeper.id < duplicate_maintenance.id
WHERE duplicate_maintenance.reason LIKE 'Bảo dưỡng demo chu kỳ #%';

INSERT INTO ride_maintenances (
  completion_date, cost, scheduled_date, created_at, end_time, ride_id, start_time,
  technician_id, updated_at, description, notes, reason, status
)
SELECT
  p.completion_date, p.cost, p.scheduled_date, p.start_time, p.end_time, r.id, p.start_time,
  e.id, p.end_time, p.description_text, p.notes_text, p.reason_text, p.status
FROM dev_maintenance_plan p
JOIN rides r ON r.code = p.ride_code
LEFT JOIN employees e ON e.phone = p.tech_phone
WHERE NOT EXISTS (
  SELECT 1
  FROM ride_maintenances rm
  WHERE rm.reason = p.reason_text
);

UPDATE ride_maintenances rm
JOIN dev_maintenance_plan p ON p.reason_text = rm.reason
JOIN rides r ON r.code = p.ride_code
LEFT JOIN employees e ON e.phone = p.tech_phone
SET
  rm.completion_date = p.completion_date,
  rm.cost = p.cost,
  rm.scheduled_date = p.scheduled_date,
  rm.created_at = p.start_time,
  rm.end_time = p.end_time,
  rm.ride_id = r.id,
  rm.start_time = p.start_time,
  rm.technician_id = e.id,
  rm.updated_at = p.end_time,
  rm.description = p.description_text,
  rm.notes = p.notes_text,
  rm.status = p.status;

DROP TEMPORARY TABLE IF EXISTS dev_incident_plan;
DROP TEMPORARY TABLE IF EXISTS dev_maintenance_plan;
