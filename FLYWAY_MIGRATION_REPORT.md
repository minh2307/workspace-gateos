# Flyway Migration Report

## Overview
This report details the successful integration of Flyway database migrations into the SmartPark Backend project, replacing Hibernate's automated schema generation capabilities (`ddl-auto: update`). The existing domain model remains unchanged. 

## Configuration Changes
- `application.yml` and `application-test.yml` updated to use `spring.jpa.hibernate.ddl-auto: validate`.
- `flyway-core` and `flyway-mysql` dependencies were added to the `pom.xml`.

## Migration Files Generated

All tables, indexes, unique constraints, and foreign key definitions were extracted natively via Hibernate schema-export and split into logical modules located in `src/main/resources/db/migration/`:

1. `V1__auth_tables.sql`: Users, roles, permissions, security_audit_logs, audit_logs.
2. `V2__core_tables.sql`: Parks, zones, parking_lots.
3. `V3__hr_tables.sql`: Departments, employees, employee_departments.
4. `V4__crm_tables.sql`: Customers, membership_tiers, memberships, point_histories.
5. `V5__fnb_retail_tables.sql`: Food_courts, food_stalls, food_items, retail_shops, retail_items.
6. `V6__operations_tables.sql`: Ride_categories, rides, ride_inspections, ride_maintenances, ride_capacities, ride_schedules, lockers, locker_transactions.
7. `V7__sales_config_tables.sql`: Promotions, coupons, coupon_usages, payment_methods, ticket_types, ticket_pricings.
8. `V8__transactions_tables.sql`: Bookings, orders, order_items, payments, refunds.
9. `V9__activities_tables.sql`: Tickets, check_ins, parking_transactions, incidents, feedbacks, notifications, analytics_events.
10. `V10__add_foreign_keys.sql`: Maps all cyclic and cross-domain foreign key constraints safely after all tables exist.

## Tables Migrated (48 Tables)
analytics_events, audit_logs, bookings, check_ins, coupon_usages, coupons, customers, departments, employee_departments, employees, feedbacks, food_courts, food_items, food_stalls, incidents, locker_transactions, lockers, membership_tiers, memberships, notifications, order_items, orders, parking_lots, parking_transactions, parks, payment_methods, payments, permissions, point_histories, promotions, refunds, retail_items, retail_shops, ride_capacities, ride_categories, ride_inspections, ride_maintenances, ride_schedules, rides, role_permissions, roles, security_audit_logs, ticket_pricings, ticket_types, tickets, user_roles, users, zones.

## Verification Steps
- Migrations split without dropping cyclic constraints.
- Maven test suite successfully loads Spring context, runs Flyway migrations in order, and validates all entities properly against the generated schema.
