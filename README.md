# Nectar Sensor Alarm to Work Order Service (`nectar-alarm-service`)

Backend service built with **Java 25 (LTS)**, **Spring Boot 4.2.0**, **PostgreSQL 18**, and **Eclipse Mosquitto 2** that ingests heterogeneous building sensor telemetry for **Marina Tower**, normalises readings into UTC, evaluates data-driven alarm rules, and manages CMMS maintenance work orders.

---

## Quickstart (One Command with Docker Compose)

1. **Create your local `.env` file** (never commit `.env`):
   ```bash
   cp .env.example .env
   ```
   Edit `.env` to set `POSTGRES_PASSWORD` and `API_KEY` (or keep the local dev placeholders for testing).

2. **Start PostgreSQL 18, Mosquitto, and the Spring Boot service**:
   ```bash
   docker compose up --build -d
   ```

3. **Verify health**:
   ```bash
   curl -s http://localhost:8080/actuator/health
   ```

4. **Explore the UI & API Docs**:
   - **Operations & CMMS Dashboard**: [http://localhost:8080/dashboard/index.html](http://localhost:8080/dashboard/index.html) (redirects to `login.html` to authenticate with your `API_KEY`, then opens Facilities, Facility Operations, and the Telemetry Simulator at `/dashboard/simulator.html`)
   - **OpenAPI / Swagger UI**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) (click **Authorize** and supply `X-API-Key`)

---

## Running the Simulator & Tests

### Run Automated Tests
```bash
./mvnw test
```
Runs 37 unit and Spring Boot `MockMvc` integration tests covering all three vendor converters, invalid payload rejection, duration rules, out-of-order readings, alarm de-duplication, auto-clear, dynamic rules CRUD, facility/floor/room/asset hierarchy CRUD, MQTT publisher behavior, CMMS state enforcement, security (`401`), and preventive maintenance.

### Run the Device Simulator (HTTP Mode)
```bash
set -a && source .env && set +a
python3 simulator/simulate.py --api-key "$API_KEY"
```

### Run the Device Simulator (MQTT Mode via Mosquitto)
```bash
set -a && source .env && set +a
python3 simulator/simulate.py --mode mqtt --api-key "$API_KEY"
```
*(In MQTT mode, `--api-key` is only used at the end to print the HTTP summary; MQTT publishing itself uses Mosquitto on port `1883` and requires no external Python `pip` packages.)*

### Useful `curl` Examples
```bash
# List Marina Tower assets (protected by X-API-Key)
curl -H "X-API-Key: $API_KEY" http://localhost:8080/assets

# Ingest Temperature (Vendor A JSON)
curl -X POST -H "X-API-Key: $API_KEY" -H "Content-Type: application/json" \
  -d '{"devId":"TMP-101","ts":1765000000,"t":29.4,"bat":87}' \
  http://localhost:8080/ingest/temperature

# Ingest Water Leak (Vendor B pipe-separated)
curl -X POST -H "X-API-Key: $API_KEY" -H "Content-Type: text/plain" \
  -d 'LEAK-201|2026-12-08T10:15:00Z|1|3.6V' \
  http://localhost:8080/ingest/water-leak

# Ingest FCU Controller (Vendor C GST time + 3-byte hex)
curl -X POST -H "X-API-Key: $API_KEY" -H "Content-Type: application/json" \
  -d '{"serial":"FCU-301","time":"2026-12-08 10:15:00","data":"01051A"}' \
  http://localhost:8080/ingest/fcu
```

---

## Architecture Overview

```mermaid
flowchart LR
    HTTP["HTTP POST /ingest/{deviceType}"] --> Ingest["IngestionService"]
    MQTT["Mosquitto MQTT (nectar/ingest/{deviceType})"] --> Ingest
    Ingest --> Registry["ConverterRegistry (Strategy Pattern)"]
    Registry -->|"Vendor A / B / C"| Norm["Normalised UTC Readings"]
    Norm --> DB["PostgreSQL 18 (Flyway + JPA)"]
    DB --> Rules["RulesEngineService (Data-Driven Rules)"]
    Rules -->|"Raise / Auto-Clear"| Alarms["Alarms (Partial Unique Index)"]
    Alarms -->|"AlarmLifecycleListener"| CMMS["WorkOrderService (CMMS Lifecycle)"]
    PM["90-Day Preventive Scheduler (FCUs)"] -->|"linkedAlarm = null"| CMMS
    API["Secured REST API + Swagger UI + Dashboard"] --> CMMS
    API --> Alarms
    API --> DB
```

### Package Structure (`com.nectar.alarm`)
- **`ingestion/converter/`**: `DeviceMessageConverter` strategy interface, `ConverterRegistry`, `StandardReading`, `PayloadValidation`, and the three vendor converters (`TemperatureSensorConverter`, `WaterLeakSensorConverter`, `FcuControllerConverter`).
- **`ingestion/` & `ingestion/mqtt/`**: `IngestionService`, `IngestController`, `ReadingListener`, and `MqttIngestionSubscriber` (`nectar/ingest/+`).
- **`asset/`**: `Building → Floor → Room → Asset` entities, `Reading` storage, `AssetService`, and `AssetController`.
- **`rules/`**: Data-driven `AlarmRule` & `Alarm` entities, `RuleConditionEvaluator`, `RulesEngineService`, `AlarmQueryService`, and `AlarmController`.
- **`workorder/`**: `Technician`, `WorkOrder`, `WorkOrderHistory`, `WorkOrderService` (strict `OPEN → ASSIGNED → IN_PROGRESS → CLOSED`), `WorkOrderAlarmListener`, `PreventiveMaintenanceScheduler`, and `WorkOrderController`.
- **`security/` & `common/`**: `ApiKeyAuthenticationFilter` (`X-API-Key`), `RestAuthenticationEntryPoint` (`401`), `GlobalExceptionHandler` (`400/404/409`), and injectable UTC `Clock`.

---

## Assumptions & Design Decisions

1. **Device Type Slugs & Asset Verification**: `POST /ingest/{deviceType}` and MQTT topic `nectar/ingest/{deviceType}` accept `temperature`, `water-leak`, and `fcu`. Messages for unregistered `deviceId`s or mismatched `deviceType`s are rejected with `400 Bad Request` before persistence.
2. **All Timestamps in UTC**:
   - Vendor A Unix epoch seconds (`ts`) → `Instant.ofEpochSecond(ts)`.
   - Vendor B ISO-8601 (`2026-12-08T10:15:00Z`) → parsed via `OffsetDateTime.parse(...).toInstant()`.
   - Vendor C local time (`2026-12-08 10:15:00`) → interpreted in Gulf Standard Time (`UTC+4`) and converted to UTC (`2026-12-08T06:15:00Z`).
3. **Out-of-Order Readings Strategy**:
   - `readings` are indexed by `(asset_id, metric, reading_timestamp DESC)`.
   - `GET /assets/{id}/latest` resolves the maximum `reading_timestamp` per metric (never insertion order), so late historical packets never overwrite newer telemetry.
   - `RulesEngineService` evaluates rules against `reading_timestamp`-ordered history: instantaneous rules check the latest reading timestamp (so stale packets cannot falsely clear active alarms), and duration rules (`High temperature > 28°C for 5 minutes`) walk backward from the latest reading to the most recent non-breaching reading so an out-of-order normal reading inside the window breaks continuity accurately.
   - `alarms.triggered_reading_ts` stores the device's reading timestamp, while `raised_at` and `cleared_at` store the UTC service timestamp so `cleared_at >= raised_at` always holds even when replaying historical timestamps.
4. **Data-Driven Rules & Battery Thresholds**:
   - Rules live in PostgreSQL (`alarm_rules`) rather than `if` statements.
   - Both Vendor A (`bat` in `%`) and Vendor B (`V`) normalise to `metric = "battery"` with `unit = "%"` or `"V"`. An optional `asset_type` filter on `alarm_rules` evaluates `< 20%` for `TEMPERATURE_SENSOR` and `< 3.0V` for `WATER_LEAK_SENSOR`.
5. **No Duplicate Alarms & Work Orders**:
   - Enforced at both service level and DB level via PostgreSQL partial unique index `uq_active_alarm_per_asset_rule` (`WHERE status = 'ACTIVE'`) and `UNIQUE (alarm_id)` on `work_orders`.
6. **Security & Secrets**:
   - All API endpoints require `X-API-Key` (validated via constant-time `MessageDigest.isEqual`).
   - Static UI/docs routes (`/dashboard/**`, `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/health`) are served without a key while every backend API call they issue enforces `X-API-Key`.
   - Zero passwords or keys are committed; `.env` is gitignored and `docker-compose.yml` requires variables from `.env` or the shell environment.
7. **API Pagination & Dashboard Display Time**:
   - Collection endpoints (`GET /assets`, `GET /alarms`, `GET /work-orders`, `GET /floors`, `GET /rules`) return a uniform `PagedResponse<T>` envelope (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`) capped at `10` items per page alongside `GET /buildings` and `GET /technicians`.
   - `GET /work-orders` accepts an optional `sort` parameter: `createdAt` (default, newest first) or `priority` (critical → high → medium → low, then newest first), so the dashboard can surface urgent work orders ahead of older low-priority ones.
   - The facility dashboard derives asset health from active alarms plus the latest reading (`critical` = active critical/high alarm, `warning` = active medium/low alarm or abnormal reading, `healthy` = normal, `unknown` = no readings) and derives building health from active alarms and open work orders, without inventing SLA/due-date data.
   - All stored timestamps and REST JSON payloads remain strict UTC; the web dashboard formats displayed timestamps in UAE Time (`Asia/Dubai`, `UTC+4`) with raw UTC shown on hover.

---

## How to Add a Fourth Device Vendor

Adding a new vendor requires **one new `@Component` class** and zero edits to `IngestController`, `ConverterRegistry`, `IngestionService`, or `RulesEngineService`:

1. **Create a converter class** in `com.nectar.alarm.ingestion.converter` implementing `DeviceMessageConverter`:
   ```java
   @Component
   public class PowerMeterConverter implements DeviceMessageConverter {

       @Override
       public String supportedDeviceType() {
           return "power-meter"; // Accepts POST /ingest/power-meter and MQTT nectar/ingest/power-meter
       }

       @Override
       public List<StandardReading> convert(String rawPayload) {
           // Parse rawPayload, convert timestamp to UTC Instant, validate fields,
           // and return List<StandardReading> (throwing InvalidPayloadException on bad input).
       }
   }
   ```
2. **Register the new asset(s)** in the `assets` table (e.g., via a new Flyway migration `V3__add_power_meters.sql` with `device_type = 'power-meter'`), and optionally add data-driven rows in `alarm_rules` for its metrics.
3. Spring auto-discovers the new `@Component` into `ConverterRegistry` at startup.

---

## Bonus Track 5: Scaling This Design to 1,000 Buildings

Assuming ~1,000 buildings × ~500 devices/building = **500,000 devices** (~10k–50k readings/sec peak), the single-node monolith evolves cleanly as follows:

1. **Edge & Stateless Ingestion Tier**:
   - Replace single Mosquitto with a clustered MQTT broker (EMQX / HiveMQ / AWS IoT Core) behind an L4 load balancer, terminating mTLS/device credentials at the edge.
   - Scale stateless Spring Boot ingestion pods horizontally behind an API Gateway; offload converter normalisation into lightweight ingestion workers that publish normalised `StandardReading` Avro/Protobuf events to **Apache Kafka** (partitioned by `building_id` or `asset_id` so all readings for an asset land in order on the same partition).
2. **Time-Series Storage (`readings`)**:
   - Replace single-table PostgreSQL `readings` with **TimescaleDB** (hypertables chunked by time + `building_id` space partitioning, automated compression after 7 days, continuous aggregates for hourly rollups, and retention policies).
   - Keep `buildings`, `floors`, `rooms`, `assets`, `alarm_rules`, and CMMS `work_orders` in relational PostgreSQL with `building_id` / `tenant_id` columns, composite tenant indexes, and read replicas for dashboards.
3. **Stateful Stream Rules Engine**:
   - Move duration-window evaluation (`> 28°C for 5 minutes`) out of DB polling into **Kafka Streams or Apache Flink** keyed by `(asset_id, rule_id)`.
   - Use **event-time processing with bounded-out-of-order watermarks** (e.g., 2-minute grace window) and RocksDB state stores so sliding/contiguous breach checks run in memory at sub-millisecond latency without hitting PostgreSQL per reading.
   - Emit `AlarmRaised` / `AlarmCleared` events to a compacted Kafka topic consumed idempotently by the CMMS service.
4. **Multi-Tenancy, Caching & Observability**:
   - Cache asset metadata (`asset_id → building_id, room, enabled rules`) in **Redis** / Caffeine with CDC invalidation so ingestion workers never query PostgreSQL per message.
   - Scope API keys / OAuth2 JWTs with `tenant_id` / `building_id` claims and PostgreSQL Row-Level Security (RLS).
   - Export Prometheus metrics (ingestion lag, converter rejection rate, Kafka consumer lag, alarm rate) and OpenTelemetry traces across ingestion → stream engine → CMMS.

---

## What We Would Improve With More Time

- **Testcontainers PostgreSQL suite** alongside H2 tests so Flyway migrations (`V1`/`V2`), partial unique indexes, and PostgreSQL-specific queries execute in CI against real PostgreSQL 18.
- **Role-Based Access Control (RBAC) & Rule Audit Trail**: Replace the single shared `API_KEY` with per-user OAuth2/JWT roles (`ADMIN`, `OPERATOR`, `TECHNICIAN`), add an audit history log for `POST /rules` and `PATCH /rules/{id}`, and expose CRUD endpoints for onboarding buildings and technicians.
- **MQTT Security & Dead-Letter Queue (DLQ)**: TLS + username/password or client certs on Mosquitto and routing rejected payloads to a DLQ topic for inspection.
- **Rate Limiting & Idempotency Keys** on `/ingest/{deviceType}` to protect against noisy or retrying gateways.
