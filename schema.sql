
SET @MYSQLDUMP_TEMP_LOG_BIN = @@SESSION.SQL_LOG_BIN;
SET @@SESSION.SQL_LOG_BIN= 0;
SET @@GLOBAL.GTID_PURGED=/*!80000 '+'*/ '523e994d-7af4-11f1-b27a-02bd308fc8a1:1-308';
DROP TABLE IF EXISTS `analytics_dead_letter`;
CREATE TABLE `analytics_dead_letter` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_id` varchar(36) NOT NULL,
  `payload` text NOT NULL,
  `error_message` text,
  `retry_count` int NOT NULL,
  `failed_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_analytics_dead_letter_event_id` (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `analytics_events`;
CREATE TABLE `analytics_events` (
  `amount` decimal(15,2) DEFAULT NULL,
  `retry_count` int NOT NULL,
  `synced` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `resource_id` bigint DEFAULT NULL,
  `synced_at` datetime(6) DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `event_id` varchar(36) NOT NULL,
  `resource_type` varchar(50) DEFAULT NULL,
  `error_message` text,
  `metadata` text,
  `event_type` enum('BOOKING_CANCELLED','BOOKING_CREATED','BOOKING_EXPIRED','CHECK_IN','COUPON_USED','MEMBERSHIP_UPGRADED','PAYMENT_COMPLETED','PAYMENT_FAILED','REFUND_ISSUED','RIDE_USED','TICKET_PURCHASED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKencp1regkpp1iugfcdfb3wnin` (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `audit_logs`;
CREATE TABLE `audit_logs` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `record_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `action` varchar(20) NOT NULL,
  `ip_address` varchar(45) DEFAULT NULL,
  `target_table` varchar(100) NOT NULL,
  `new_values` text,
  `old_values` text,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `bookings`;
CREATE TABLE `bookings` (
  `discount_amount` decimal(15,2) DEFAULT NULL,
  `total_amount` decimal(15,2) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) DEFAULT NULL,
  `booking_code` varchar(50) NOT NULL,
  `coupon_code` varchar(50) DEFAULT NULL,
  `payment_status` enum('FAILED','PAID','PENDING','REFUNDED') NOT NULL,
  `status` enum('CANCELLED','CHECKED_IN','COMPLETED','EXPIRED','PAID','PENDING') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKq97166k18hklq6ls46osbrftx` (`booking_code`),
  KEY `FKbvfibgflhsb0g2hnjauiv5khs` (`customer_id`),
  CONSTRAINT `FKbvfibgflhsb0g2hnjauiv5khs` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `check_ins`;
CREATE TABLE `check_ins` (
  `check_time` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ticket_id` bigint NOT NULL,
  `zone_id` bigint DEFAULT NULL,
  `scanner_id` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKjtojxw2s9hpyc9c2wtg8vonoy` (`ticket_id`),
  KEY `FK5px2u1t7fhcow3bmt23tjwhqw` (`zone_id`),
  CONSTRAINT `FK5px2u1t7fhcow3bmt23tjwhqw` FOREIGN KEY (`zone_id`) REFERENCES `zones` (`id`),
  CONSTRAINT `FKjtojxw2s9hpyc9c2wtg8vonoy` FOREIGN KEY (`ticket_id`) REFERENCES `tickets` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `coupon_usages`;
CREATE TABLE `coupon_usages` (
  `booking_id` bigint DEFAULT NULL,
  `coupon_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `used_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3mvslb8gc0ac6501mfmvifgva` (`coupon_id`),
  KEY `FKd30ko7bjpbr9sg8lwwomu6w96` (`customer_id`),
  CONSTRAINT `FK3mvslb8gc0ac6501mfmvifgva` FOREIGN KEY (`coupon_id`) REFERENCES `coupons` (`id`),
  CONSTRAINT `FKd30ko7bjpbr9sg8lwwomu6w96` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `coupons`;
CREATE TABLE `coupons` (
  `current_uses` int NOT NULL,
  `discount_amount` decimal(15,2) NOT NULL,
  `max_uses` int NOT NULL,
  `min_order_value` decimal(15,2) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `promotion_id` bigint NOT NULL,
  `code` varchar(50) NOT NULL,
  `status` enum('ACTIVE','DISABLED','EXHAUSTED','EXPIRED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKeplt0kkm9yf2of2lnx6c1oy9b` (`code`),
  KEY `FKof48ev4n1l7iu0e61kehdhsic` (`promotion_id`),
  CONSTRAINT `FKof48ev4n1l7iu0e61kehdhsic` FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `customers`;
CREATE TABLE `customers` (
  `birth_date` date DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `full_name` varchar(100) DEFAULT NULL,
  `address` varchar(200) DEFAULT NULL,
  `gender` enum('FEMALE','MALE','OTHER') DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKm3iom37efaxd5eucmxjqqcbe9` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `departments`;
CREATE TABLE `departments` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `manager_id` bigint DEFAULT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKl7tivi5261wxdnvo6cct9gg6t` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `employee_departments`;
CREATE TABLE `employee_departments` (
  `end_date` date DEFAULT NULL,
  `start_date` date NOT NULL,
  `department_id` bigint NOT NULL,
  `employee_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id`),
  KEY `FKl6dflqopcc7p1o7aw803hsako` (`department_id`),
  KEY `FKsjac7c38kbqbr68p1w7m3h1qk` (`employee_id`),
  CONSTRAINT `FKl6dflqopcc7p1o7aw803hsako` FOREIGN KEY (`department_id`) REFERENCES `departments` (`id`),
  CONSTRAINT `FKsjac7c38kbqbr68p1w7m3h1qk` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `employees`;
CREATE TABLE `employees` (
  `hire_date` date DEFAULT NULL,
  `salary` decimal(15,2) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `full_name` varchar(100) NOT NULL,
  `status` enum('ACTIVE','INACTIVE','RESIGNED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKgnponadwwxr5nm2tqe5b905hs` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `feedbacks`;
CREATE TABLE `feedbacks` (
  `rating` int NOT NULL,
  `assigned_employee_id` bigint DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content` text NOT NULL,
  `category` enum('FACILITY','FOOD','OTHER','RIDE','SAFETY','STAFF') NOT NULL,
  `status` enum('CLOSED','IN_REVIEW','OPEN','RESOLVED') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKi9b9keigxngo4a35fgwt4h2v6` (`customer_id`),
  CONSTRAINT `FKi9b9keigxngo4a35fgwt4h2v6` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `flyway_schema_history`;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) DEFAULT NULL,
  `description` varchar(200) NOT NULL,
  `type` varchar(20) NOT NULL,
  `script` varchar(1000) NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `incidents`;
CREATE TABLE `incidents` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `reporter_id` bigint NOT NULL,
  `zone_id` bigint NOT NULL,
  `description` text NOT NULL,
  `resolution_details` text,
  `severity` enum('CRITICAL','HIGH','LOW','MEDIUM') NOT NULL,
  `status` enum('CLOSED','INVESTIGATING','OPEN','RESOLVED') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK5qjayn7apxok9522yiao3268t` (`zone_id`),
  CONSTRAINT `FK5qjayn7apxok9522yiao3268t` FOREIGN KEY (`zone_id`) REFERENCES `zones` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `membership_tiers`;
CREATE TABLE `membership_tiers` (
  `discount_percentage` decimal(5,2) DEFAULT NULL,
  `min_spend` decimal(15,2) DEFAULT NULL,
  `points_multiplier` decimal(5,2) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(20) NOT NULL,
  `name` varchar(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKcg8oc74khs2rp48v209p8aiij` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `memberships`;
CREATE TABLE `memberships` (
  `expiration_date` date DEFAULT NULL,
  `join_date` date NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `points` bigint NOT NULL,
  `tier_id` bigint NOT NULL,
  `membership_code` varchar(50) NOT NULL,
  `status` enum('ACTIVE','EXPIRED','SUSPENDED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKp4p5m6oq6wj0pv5wvr9os0lmp` (`membership_code`),
  KEY `FKka88q9s0erhb3aevxupqkwh5e` (`customer_id`),
  KEY `FKhg1ormdijj0lvfjshem61bao5` (`tier_id`),
  CONSTRAINT `FKhg1ormdijj0lvfjshem61bao5` FOREIGN KEY (`tier_id`) REFERENCES `membership_tiers` (`id`),
  CONSTRAINT `FKka88q9s0erhb3aevxupqkwh5e` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `notifications`;
CREATE TABLE `notifications` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `title` varchar(200) NOT NULL,
  `content` text NOT NULL,
  `status` enum('FAILED','PENDING','READ','SENT') NOT NULL,
  `type` enum('EMAIL','IN_APP','PUSH','SMS') NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `order_items`;
CREATE TABLE `order_items` (
  `quantity` int NOT NULL,
  `total_price` decimal(15,2) NOT NULL,
  `unit_price` decimal(15,2) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `reference_id` bigint DEFAULT NULL,
  `item_type` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKbioxgbv59vetrxe0ejfubep1w` (`order_id`),
  CONSTRAINT `FKbioxgbv59vetrxe0ejfubep1w` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `orders`;
CREATE TABLE `orders` (
  `discount_amount` decimal(15,2) DEFAULT NULL,
  `subtotal` decimal(15,2) DEFAULT NULL,
  `tax_amount` decimal(15,2) DEFAULT NULL,
  `total_amount` decimal(15,2) NOT NULL,
  `booking_id` bigint DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) DEFAULT NULL,
  `order_code` varchar(50) NOT NULL,
  `status` enum('CANCELLED','CONFIRMED','PAID','PENDING','REFUNDED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdhk2umg8ijjkg4njg6891trit` (`order_code`),
  KEY `FKpxtb8awmi0dk6smoh2vp1litg` (`customer_id`),
  CONSTRAINT `FKpxtb8awmi0dk6smoh2vp1litg` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `parks`;
CREATE TABLE `parks` (
  `close_time` time(6) DEFAULT NULL,
  `max_capacity` int DEFAULT NULL,
  `open_time` time(6) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) DEFAULT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(150) NOT NULL,
  `address` varchar(300) DEFAULT NULL,
  `description` text,
  `status` enum('ACTIVE','CLOSED','MAINTENANCE') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK2cabk1fcys8h1byaick9jphri` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `payment_methods`;
CREATE TABLE `payment_methods` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `provider` varchar(100) DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKm36ap4hf05m0uihe5ftw2omon` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `payments`;
CREATE TABLE `payments` (
  `amount` decimal(15,2) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `payment_method_id` bigint NOT NULL,
  `payment_time` datetime(6) DEFAULT NULL,
  `transaction_reference` varchar(100) DEFAULT NULL,
  `status` enum('CANCELLED','FAILED','PENDING','REFUNDED','SUCCESS') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK81gagumt0r8y3rmudcgpbk42l` (`order_id`),
  KEY `FKce1n8pa67lq4l57l9mhugdgab` (`payment_method_id`),
  CONSTRAINT `FK81gagumt0r8y3rmudcgpbk42l` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `FKce1n8pa67lq4l57l9mhugdgab` FOREIGN KEY (`payment_method_id`) REFERENCES `payment_methods` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `permissions`;
CREATE TABLE `permissions` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(100) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK7lcb6glmvwlro3p2w2cewxtvd` (`code`),
  UNIQUE KEY `UKpnvtwliis6p05pn6i3ndjrqt2` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `point_histories`;
CREATE TABLE `point_histories` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `membership_id` bigint NOT NULL,
  `order_id` bigint DEFAULT NULL,
  `points_earned` bigint NOT NULL,
  `points_redeemed` bigint NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKmqpqq6cky4qt67l8fc14xga99` (`membership_id`),
  CONSTRAINT `FKmqpqq6cky4qt67l8fc14xga99` FOREIGN KEY (`membership_id`) REFERENCES `memberships` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `promotions`;
CREATE TABLE `promotions` (
  `end_date` date NOT NULL,
  `start_date` date NOT NULL,
  `value` decimal(15,2) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(150) NOT NULL,
  `description` text,
  `discount_type` enum('FIXED_AMOUNT','PERCENTAGE') NOT NULL,
  `status` enum('ACTIVE','EXPIRED','INACTIVE') NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `refunds`;
CREATE TABLE `refunds` (
  `amount` decimal(15,2) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `payment_id` bigint NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `status` enum('APPROVED','COMPLETED','PENDING','REJECTED') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKpt9ic0j1y6xwlej99wnynvnpy` (`payment_id`),
  CONSTRAINT `FKpt9ic0j1y6xwlej99wnynvnpy` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `retail_items`;
CREATE TABLE `retail_items` (
  `price` decimal(15,2) NOT NULL,
  `stock_quantity` int NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `retail_shop_id` bigint NOT NULL,
  `sku` varchar(50) NOT NULL,
  `name` varchar(200) NOT NULL,
  `status` enum('ACTIVE','DISCONTINUED','OUT_OF_STOCK') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKgvo3luvp6772bxvou3sifj1ke` (`sku`),
  KEY `FKouo18ba719n7l8u6pivhvxdar` (`retail_shop_id`),
  CONSTRAINT `FKouo18ba719n7l8u6pivhvxdar` FOREIGN KEY (`retail_shop_id`) REFERENCES `retail_shops` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `retail_shops`;
CREATE TABLE `retail_shops` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `park_id` bigint NOT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(150) NOT NULL,
  `status` enum('ACTIVE','CLOSED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6lw5krnte0tgrgnhj4x0pl4q3` (`code`),
  KEY `FKla6igmr5e7t0x4k0igvt0soa3` (`park_id`),
  CONSTRAINT `FKla6igmr5e7t0x4k0igvt0soa3` FOREIGN KEY (`park_id`) REFERENCES `parks` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ride_capacities`;
CREATE TABLE `ride_capacities` (
  `booked_count` int NOT NULL,
  `current_waiting_count` int NOT NULL,
  `max_capacity` int NOT NULL,
  `time_slot` time(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ride_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcjf77hpn7p1skphdjnfgvwmjg` (`ride_id`),
  CONSTRAINT `FKcjf77hpn7p1skphdjnfgvwmjg` FOREIGN KEY (`ride_id`) REFERENCES `rides` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ride_categories`;
CREATE TABLE `ride_categories` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `description` text,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ride_inspections`;
CREATE TABLE `ride_inspections` (
  `inspection_date` date NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `inspector_id` bigint NOT NULL,
  `ride_id` bigint NOT NULL,
  `result_details` text,
  `status` enum('FAIL','PASS') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK92h1oyxs211w767rdusegcmji` (`ride_id`),
  CONSTRAINT `FK92h1oyxs211w767rdusegcmji` FOREIGN KEY (`ride_id`) REFERENCES `rides` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ride_maintenances`;
CREATE TABLE `ride_maintenances` (
  `completion_date` date DEFAULT NULL,
  `cost` decimal(15,2) DEFAULT NULL,
  `scheduled_date` date NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `end_time` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ride_id` bigint NOT NULL,
  `start_time` datetime(6) NOT NULL,
  `technician_id` bigint DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `description` text,
  `notes` text,
  `reason` varchar(255) DEFAULT NULL,
  `status` enum('AWAITING_REVIEW','CANCELLED','COMPLETED','IN_PROGRESS','SCHEDULED') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKdpbeb29uoeysb4i4e0pqqgr76` (`ride_id`),
  CONSTRAINT `FKdpbeb29uoeysb4i4e0pqqgr76` FOREIGN KEY (`ride_id`) REFERENCES `rides` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ride_schedules`;
CREATE TABLE `ride_schedules` (
  `end_time` time(6) NOT NULL,
  `shift_date` date NOT NULL,
  `start_time` time(6) NOT NULL,
  `employee_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ride_id` bigint NOT NULL,
  `status` enum('ACTIVE','CANCELLED','COMPLETED','SCHEDULED') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKbxccpbhm4koxh8ofc4rh3kgi5` (`ride_id`),
  CONSTRAINT `FKbxccpbhm4koxh8ofc4rh3kgi5` FOREIGN KEY (`ride_id`) REFERENCES `rides` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `rides`;
CREATE TABLE `rides` (
  `capacity` int NOT NULL,
  `duration_seconds` int DEFAULT NULL,
  `max_height` double DEFAULT NULL,
  `min_height` double DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ride_category_id` bigint DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `zone_id` bigint NOT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(150) NOT NULL,
  `description` text,
  `status` enum('ACTIVE','CLOSED','MAINTENANCE','TEMPORARY_STOP') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKrcmh0858jce0afm1e175ky7nn` (`code`),
  KEY `FKhwsppcy5227afkambcavqqk00` (`ride_category_id`),
  KEY `FKq4q679p8i0xi0j8fdstd7ppmi` (`zone_id`),
  CONSTRAINT `FKhwsppcy5227afkambcavqqk00` FOREIGN KEY (`ride_category_id`) REFERENCES `ride_categories` (`id`),
  CONSTRAINT `FKq4q679p8i0xi0j8fdstd7ppmi` FOREIGN KEY (`zone_id`) REFERENCES `zones` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `role_permissions`;
CREATE TABLE `role_permissions` (
  `permission_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`permission_id`,`role_id`),
  KEY `FKn5fotdgk8d1xvo8nav9uv3muc` (`role_id`),
  CONSTRAINT `FKegdk29eiy7mdtefy5c7eirr6e` FOREIGN KEY (`permission_id`) REFERENCES `permissions` (`id`),
  CONSTRAINT `FKn5fotdgk8d1xvo8nav9uv3muc` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `roles`;
CREATE TABLE `roles` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(50) NOT NULL,
  `name` varchar(50) NOT NULL,
  `description` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKch1113horj4qr56f91omojv8` (`code`),
  UNIQUE KEY `UKofx66keruapi6vyqpv6f2or37` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `security_audit_logs`;
CREATE TABLE `security_audit_logs` (
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `ip_address` varchar(50) DEFAULT NULL,
  `action` varchar(100) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ticket_pricings`;
CREATE TABLE `ticket_pricings` (
  `date` date NOT NULL,
  `dynamic_price` decimal(15,2) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `ticket_type_id` bigint NOT NULL,
  `override_reason` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK1jahmr8nqh57us7fl5hhg9ke` (`ticket_type_id`),
  CONSTRAINT `FK1jahmr8nqh57us7fl5hhg9ke` FOREIGN KEY (`ticket_type_id`) REFERENCES `ticket_types` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `ticket_types`;
CREATE TABLE `ticket_types` (
  `available_quantity` int NOT NULL,
  `max_price` decimal(15,2) DEFAULT NULL,
  `min_price` decimal(15,2) DEFAULT NULL,
  `standard_price` decimal(15,2) NOT NULL,
  `total_quantity` int NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `park_id` bigint NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` text,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `type` enum('ADULT','CHILD','DAILY','MONTHLY','VIP') NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKtjpstpubjndnl8pwqvxxo7t2q` (`park_id`),
  CONSTRAINT `FKtjpstpubjndnl8pwqvxxo7t2q` FOREIGN KEY (`park_id`) REFERENCES `parks` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `tickets`;
CREATE TABLE `tickets` (
  `valid_date` date NOT NULL,
  `booking_id` bigint DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `customer_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_item_id` bigint DEFAULT NULL,
  `ticket_type_id` bigint NOT NULL,
  `ticket_code` varchar(100) NOT NULL,
  `status` enum('AVAILABLE','CANCELLED','CHECKED_IN','EXPIRED','PAID','REFUNDED','RESERVED','USED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKcvl4jbu5fln08ltem9rrmtp8w` (`ticket_code`),
  KEY `FKefja4avuu7g29t78mxifrsynb` (`booking_id`),
  KEY `FKi81xre2n3j3as1sp24j440kq1` (`customer_id`),
  KEY `FKotik7mbbb14hu8n9og7o92k5h` (`ticket_type_id`),
  CONSTRAINT `FKefja4avuu7g29t78mxifrsynb` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`id`),
  CONSTRAINT `FKi81xre2n3j3as1sp24j440kq1` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`id`),
  CONSTRAINT `FKotik7mbbb14hu8n9og7o92k5h` FOREIGN KEY (`ticket_type_id`) REFERENCES `ticket_types` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `user_roles`;
CREATE TABLE `user_roles` (
  `role_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`role_id`,`user_id`),
  KEY `FKhfh9dx7w3ubf1co1vdev94g3f` (`user_id`),
  CONSTRAINT `FKh8ciramu9cc9q3qcqiv4ue8a6` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`),
  CONSTRAINT `FKhfh9dx7w3ubf1co1vdev94g3f` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `users`;
CREATE TABLE `users` (
  `failed_login_attempts` int DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `locked_until` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(100) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `status` enum('ACTIVE','DISABLED','LOCKED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  UNIQUE KEY `UKr43af9ap4edm43mmtq01oddj6` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
DROP TABLE IF EXISTS `zones`;
CREATE TABLE `zones` (
  `max_capacity` int DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `park_id` bigint NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` text,
  `status` enum('ACTIVE','CLOSED') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdouujesh3vpm986wt5emv0d2y` (`code`),
  KEY `FKfdqtsjwvy7e75mco9mt9vqi72` (`park_id`),
  CONSTRAINT `FKfdqtsjwvy7e75mco9mt9vqi72` FOREIGN KEY (`park_id`) REFERENCES `parks` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
SET @@SESSION.SQL_LOG_BIN = @MYSQLDUMP_TEMP_LOG_BIN;


