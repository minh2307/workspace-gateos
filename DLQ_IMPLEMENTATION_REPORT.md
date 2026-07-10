# DLQ Implementation Report

## Architecture
The SmartPark Backend Business Intelligence module utilizes a Transactional Outbox pattern (`AnalyticsEvent`) to reliably flush operational data to Google BigQuery asynchronously. 
To prevent events from permanently failing or causing indefinite outbox blockage, we implemented a Dead Letter Queue (DLQ). 

- **Trigger**: When an `AnalyticsEvent` fails to insert into BigQuery after standard backoff retries (`retryCount >= 3`).
- **Processing**: The `EventFlushScheduler` routinely queries the Outbox for items exceeding this threshold.
- **Handling**: These events are intercepted by `DlqService`, which serializes the entire event structure into JSON and archives it into `AnalyticsDeadLetter` while cleanly deleting the original from the active Outbox in a single transaction.

## Flow
1. **Outbox Polling**: `EventFlushScheduler` scans `AnalyticsEvent`.
2. **Threshold Check**: If `retry_count >= 3`, the event is passed to `DlqService`.
3. **Serialization**: `DlqService` invokes Jackson `ObjectMapper` to convert the `AnalyticsEvent` into a raw JSON string.
4. **Transfer**: Saves into `AnalyticsDeadLetter` and deletes from `AnalyticsEvent`.
5. **Requeue**: The Admin API triggers a requeue. `DlqService` reads the JSON payload, deserializes it back into an `AnalyticsEvent`, strips the identity constraints, resets `retryCount` to 0, and restores it to the Outbox for another flush attempt, followed by removing the dead letter entry.

## Schema
**Table:** `analytics_dead_letter`
- `id`: BIGINT (Primary Key)
- `event_id`: BINARY(16) / UUID (Unique) - Preserves original traceability.
- `payload`: TEXT - Complete JSON serialized representation of the original event.
- `error_message`: TEXT - The last BigQuery error response.
- `retry_count`: INT - Should be >= 3.
- `failed_at`: DATETIME - Timestamp of DLQ creation.

*Note: Migrated via Flyway script `V11__create_analytics_dead_letter.sql`.*

## Changed Files
1. `src/main/resources/db/migration/V11__create_analytics_dead_letter.sql` (NEW)
2. `src/main/java/com/smartpark/domain/bi/entity/AnalyticsDeadLetter.java` (NEW)
3. `src/main/java/com/smartpark/domain/bi/repository/AnalyticsDeadLetterRepository.java` (NEW)
4. `src/main/java/com/smartpark/domain/bi/service/DlqService.java` (NEW)
5. `src/main/java/com/smartpark/domain/bi/controller/AdminDlqController.java` (NEW)
6. `src/main/java/com/smartpark/domain/bi/repository/AnalyticsEventRepository.java` (MODIFIED)
7. `src/main/java/com/smartpark/domain/bi/service/EventFlushScheduler.java` (MODIFIED)
