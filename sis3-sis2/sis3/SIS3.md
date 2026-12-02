# SIS 3: documented API and event-driven communication

Syllabus text (Week 11 deck, slide 30): "OpenAPI documentation of the whole API, a resilient outbound REST client, a logging
or auditing aspect with caching, and a Kafka producer and consumer for a domain event with a dead-letter topic."
Defended in the week 14 practice hour. This project builds on SIS 2 + Practice 5 + Practice 6.

## 1. Checklist -> where it is

| Slide-30 item | Where | Notes |
|---|---|---|
| OpenAPI docs for every endpoint, incl. errors | `@Tag`, `@Operation`, `@ApiResponse` (+ `ProblemDetail` schema) on all 4 controllers, `OpenApiConfig` | Swagger UI `http://localhost:8080/swagger-ui.html`, spec `/v3/api-docs` |
| Outbound client: timeouts, retry, breaker, fallback | `schedule/infra` (`ScheduleClientConfig`, `RestScheduleProvider`), `ScheduleService`, `resilience4j.*` in `application.yml` | timeouts 0.5 s / 1 s; 1 retry; breaker opens at 50 % failures after 5 calls, stays open 10 s; fallback `available=false` |
| Logging aspect + bounded cache | `shared/aop/ServiceLoggingAspect`, `CacheConfig` (Caffeine, max 500, 10 min) | from Practice 5; now also logs `NotificationService` and `ScheduleService` |
| Domain event produced, key = aggregate id | `StudentEnrolled`, `EnrollmentService.publishEnrolled`, transactional outbox (`OutboxRecorder`, `OutboxRelay`, table `outbox_event`, V4), `EnrollmentEventsProducer` | topic `enrollment.enrolled`, key = enrollment id; no event is lost when Kafka is down |
| Consumer in its own group, idempotent | `EnrollmentEventsListener` (group `enrollment-notification`), `NotificationService.handle`, table `processed_event` | duplicate event id -> ignored |
| Dead-letter topic + poison-message demo | `NotificationKafkaConfig` (`DefaultErrorHandler` + `DeadLetterPublishingRecoverer`), topic `enrollment.enrolled.DLT` | see the demo below |
| README: how to start Kafka locally | `README.md`, `compose.yaml` | |

## 2. The event flow

```
POST /api/v1/enrollments
  EnrollmentService.enroll  (@Transactional)
     takes a seat, saves the enrollment, publishes the Spring event StudentEnrolled   <- in-process, inside the transaction
     OutboxRecorder (@EventListener)  INSERT INTO outbox_event ...                    <- SAME transaction as the enrollment
  COMMIT                                                  (enrollment + outbox row: both saved or both rolled back)
  OutboxRelay  (@Scheduled every 1 s, own transaction)    reads unpublished rows oldest first (FOR UPDATE SKIP LOCKED)
     EnrollmentEventsProducer -> Kafka topic enrollment.enrolled, key = enrollmentId, value = JSON, waits for the ack
     UPDATE outbox_event SET published_at = now()          only after Kafka confirmed
  Kafka (3 partitions)
  EnrollmentEventsListener  (@KafkaListener, group enrollment-notification, 3 threads)
     NotificationService.handle  (@Transactional)
        INSERT INTO processed_event ... ON CONFLICT DO NOTHING   -> 0 rows = duplicate -> skip
        INSERT INTO notification ...                              (same transaction)
  GET /api/v1/students/{id}/notifications
```
Failures: listener throws -> record not committed -> retried twice, 1 s apart -> published to `enrollment.enrolled.DLT`.
Not retried at all (straight to the DLT): `InvalidEnrollmentEventException` and records that cannot be deserialized.

Design points (slides 9, 12, 19, 23, 26-29):
- Event = a fact in the past tense: `eventId`, `version`, `enrollmentId` (aggregate id = Kafka key), ids of student and course, `occurredAt`.
- Key = enrollment id: all events of one enrollment go to one partition, so they stay in order.
- `@TransactionalEventListener` (AFTER_COMMIT): a rolled-back enrollment sends nothing.
- At-least-once delivery + idempotent consumer: the processed-event id and the notification are written in ONE transaction.
- `ErrorHandlingDeserializer`: a bad record becomes an error, not an endless crash loop. `spring.json.use.type.headers: false` +
  a default type on the consumer + `add.type.headers: false` on the producer: no Java class names travel in the messages.
- The DLT has 3 partitions because the recoverer writes to the same partition number as the failed record.
- The DLT recoverer has two templates: JSON for normal records, raw bytes for records that could not be deserialized
  (otherwise a poison message would be re-serialized as base64).

## 3. Demo for the defence (Windows PowerShell; app, PostgreSQL and Kafka running)

1. **Swagger UI**: open `http://localhost:8080/swagger-ui.html`. Every endpoint is listed with its error responses. Try `GET /api/v1/courses/1`.
2. **Event produced and consumed**: `POST /api/v1/enrollments` `{"studentId": 77, "courseId": 1}`. In the log:
   `Published StudentEnrolled ... key=<id> -> partition p`, then `Received StudentEnrolled ... from partition p`.
   `GET /api/v1/students/77/notifications` shows the notification.
3. **Idempotency (duplicate)**: send the same JSON twice with the console producer:
   ```
   docker exec -it kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic enrollment.enrolled
   {"eventId":"11111111-1111-1111-1111-111111111111","version":1,"enrollmentId":900,"studentId":88,"courseId":1,"occurredAt":"2026-11-17T10:00:00Z"}
   {"eventId":"11111111-1111-1111-1111-111111111111","version":1,"enrollmentId":900,"studentId":88,"courseId":1,"occurredAt":"2026-11-17T10:00:00Z"}
   ```
   (Ctrl+C to leave.) `GET /api/v1/students/88/notifications` shows ONE notification; the log says `Duplicate event 1111... ignored`.
4. **Poison message 1 (not JSON)**: in the same console producer type `this is not json`, then Ctrl+C.
5. **Poison message 2 (valid JSON, impossible content)**: send the JSON from step 3 with `"studentId":0` and another `eventId`.
6. **Find them in the DLT**:
   ```
   docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic enrollment.enrolled.DLT --from-beginning --timeout-ms 5000 --property print.headers=true
   ```
   Both records are there with `kafka_dlt-exception-*` headers. The listener thread kept working: do step 2 again, it still works.
7. **Outbox (Kafka down)**: `docker compose stop kafka`, then `POST /api/v1/enrollments` for a new student: it answers 201 at once.
   `SELECT id, published_at FROM outbox_event ORDER BY id DESC;` shows the row with `published_at` NULL; the log warns every second.
   `docker compose start kafka`: within seconds `published_at` is filled, the log shows `Published ...`, and the notification appears.
8. **Stopped external service**: do not start `tools/ScheduleStub.java` (or Ctrl+C it). `GET /api/v1/courses/1/schedule` -> 200 `available:false`.
   Call it 3-4 times: after the 5th failed attempt the circuit breaker is OPEN, answers become immediate (no waiting), and the log
   shows no new connection attempts for 10 s. Start the stub: after 10 s the breaker lets 3 trial calls through and closes again.

## 4. Why the consumer is idempotent (the question you will be asked)
Kafka guarantees at-least-once: a crash after processing but before the offset commit, a rebalance or a retry delivers the same
record again. Exactly-once stops at Kafka's edge (a database write is outside it). So the consumer stores the `eventId` in
`processed_event` (primary key) in the same transaction as its own work. `INSERT ... ON CONFLICT DO NOTHING` returns 0 rows for a
known id and the handler returns without doing anything. If the work fails, the id insert rolls back too, so a retry or a later
replay from the DLT can succeed.

## 5. Limits (say them before you are asked)
- **Outbox, at least once**: the event is saved with the enrollment, so a crash or a dead broker cannot lose it; the relay sends it when
  Kafka is back. If the app dies after Kafka accepted a message but before the row is marked, the event is sent twice: the idempotent
  consumer (`processed_event`) absorbs that.
- With Kafka down an enrollment is NOT delayed at all (the HTTP request never talks to Kafka). Each relay run waits at most
  `max.block.ms` = 2 s and the rows stay in `outbox_event`; the delay of the notification is the outage itself.
- Run ONE instance of the app: the relay keeps the order of events, several relays could not (SKIP LOCKED only stops them from taking the same row).
- Published rows are never deleted (a cleanup job would be the next step). A row that can never be deserialized would block the relay;
  it cannot happen here because the app wrote the JSON itself.
- Only `StudentEnrolled` is published; cancelling an enrollment does not publish an event.
- The consumer lives in the same application as the producer. It is a separate feature with its own group and tables, so it could
  be moved to another service, but this project is one deployable.
- The DLT is not monitored or replayed automatically; in production you would alert when it is non-empty.
- The Spring/Kafka parts were not compiled or run where this was written (Maven Central unreachable there). `KafkaFlowIntegrationTest`
  and `ResilientScheduleProviderTest` are the most likely to need a small fix on the first run; run `mvn clean verify` on JDK 21.
