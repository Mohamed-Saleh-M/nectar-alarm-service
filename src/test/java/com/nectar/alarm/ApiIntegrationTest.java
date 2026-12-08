package com.nectar.alarm;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.asset.Building;
import com.nectar.alarm.asset.Floor;
import com.nectar.alarm.asset.Room;
import com.nectar.alarm.rules.AlarmPriority;
import com.nectar.alarm.rules.AlarmRule;
import com.nectar.alarm.rules.RuleOperator;
import com.nectar.alarm.workorder.Technician;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final String API_KEY_HEADER = "X-API-Key";
    private static final String VALID_API_KEY = "test-api-key";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private Long ahmedId;

    @BeforeEach
    void resetAndSeedDatabase() {
        ahmedId = transactionTemplate.execute(status -> {
            entityManager.createQuery("DELETE FROM WorkOrderHistory").executeUpdate();
            entityManager.createQuery("DELETE FROM WorkOrder").executeUpdate();
            entityManager.createQuery("DELETE FROM Alarm").executeUpdate();
            entityManager.createQuery("DELETE FROM Reading").executeUpdate();
            entityManager.createQuery("DELETE FROM AlarmRule").executeUpdate();
            entityManager.createQuery("DELETE FROM Technician").executeUpdate();
            entityManager.createQuery("DELETE FROM Asset").executeUpdate();
            entityManager.createQuery("DELETE FROM Room").executeUpdate();
            entityManager.createQuery("DELETE FROM Floor").executeUpdate();
            entityManager.createQuery("DELETE FROM Building").executeUpdate();

            Building tower = new Building("Marina Tower");
            entityManager.persist(tower);

            Floor floor1 = new Floor(tower, "Floor 1", 1);
            Floor floor2 = new Floor(tower, "Floor 2", 2);
            entityManager.persist(floor1);
            entityManager.persist(floor2);

            Room meetingA = new Room(floor1, "Meeting Room A");
            Room pantry = new Room(floor1, "Pantry");
            Room office201 = new Room(floor2, "Office 201");
            Room serverRoom = new Room(floor2, "Server Room");
            List.of(meetingA, pantry, office201, serverRoom).forEach(entityManager::persist);

            Instant now = Instant.parse("2026-12-01T00:00:00Z");
            List.of(
                    new Asset("TMP-101", meetingA, AssetType.TEMPERATURE_SENSOR, "temperature", "Temp 101", now),
                    new Asset("TMP-102", office201, AssetType.TEMPERATURE_SENSOR, "temperature", "Temp 102", now),
                    new Asset("LEAK-201", pantry, AssetType.WATER_LEAK_SENSOR, "water-leak", "Leak 201", now),
                    new Asset("FCU-301", office201, AssetType.FCU_CONTROLLER, "fcu", "FCU 301", now),
                    new Asset("FCU-302", serverRoom, AssetType.FCU_CONTROLLER, "fcu", "FCU 302", now)
            ).forEach(entityManager::persist);

            Technician ahmed = new Technician("Ahmed (HVAC)", "HVAC");
            Technician ravi = new Technician("Ravi (Plumbing)", "Plumbing");
            entityManager.persist(ahmed);
            entityManager.persist(ravi);

            List.of(
                    new AlarmRule("High temperature", "Temp > 28C for 5m", "temperature", null,
                            RuleOperator.GT, 28.0, 300, AlarmPriority.MEDIUM, true),
                    new AlarmRule("Water leak", "Leak detected", "leak", null,
                            RuleOperator.EQ, 1.0, 0, AlarmPriority.CRITICAL, true),
                    new AlarmRule("FCU fault", "Fault code != 0", "fault_code", null,
                            RuleOperator.NEQ, 0.0, 0, AlarmPriority.HIGH, true),
                    new AlarmRule("Low battery", "Temp battery < 20%", "battery", AssetType.TEMPERATURE_SENSOR,
                            RuleOperator.LT, 20.0, 0, AlarmPriority.LOW, true),
                    new AlarmRule("Low battery", "Leak battery < 3.0V", "battery", AssetType.WATER_LEAK_SENSOR,
                            RuleOperator.LT, 3.0, 0, AlarmPriority.LOW, true)
            ).forEach(entityManager::persist);

            entityManager.flush();
            return ahmed.getId();
        });
    }

    @Test
    void enforcesApiKeyAuthenticationAndAllowsPublicDocsAndHealth() throws Exception {
        mockMvc.perform(get("/assets"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/assets").header(API_KEY_HEADER, "wrong-key"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/assets?size=50").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].location").value("Marina Tower / Floor 1 / Meeting Room A"));

        mockMvc.perform(get("/assets?page=0&size=2").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        mockMvc.perform(get("/assets?building=Marina Tower&floor=Floor 1").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/assets?building=Marina Tower").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));

        mockMvc.perform(get("/alarms").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/work-orders").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/floors?building=Marina Tower").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Floor 1"))
                .andExpect(jsonPath("$.content[0].assetCount").value(2))
                .andExpect(jsonPath("$.content[1].name").value("Floor 2"))
                .andExpect(jsonPath("$.content[1].assetCount").value(3));

        mockMvc.perform(get("/buildings"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/buildings").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Marina Tower"))
                .andExpect(jsonPath("$[0].floorCount").value(2))
                .andExpect(jsonPath("$[0].roomCount").value(4))
                .andExpect(jsonPath("$[0].assetCount").value(5));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/dashboard/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/dashboard/login.html")).andExpect(status().isOk());
        mockMvc.perform(get("/dashboard/facilities.html")).andExpect(status().isOk());
        mockMvc.perform(get("/dashboard/facility.html")).andExpect(status().isOk());
        mockMvc.perform(get("/dashboard/simulator.html")).andExpect(status().isOk());
    }

    @Test
    void rejectsBadPayloadsAndUnregisteredDevicesWith400() throws Exception {
        mockMvc.perform(post("/ingest/temperature")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/ingest/temperature")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"devId":"TMP-999","ts":1765000000,"t":25.0,"bat":90}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown or unregistered device: TMP-999"));

        mockMvc.perform(get("/assets/TMP-999/latest")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNotFound());
    }

    @Test
    void waterLeakTriggersAlarmAndWorkOrderThenAutoClearAddsOpenNote() throws Exception {
        mockMvc.perform(post("/ingest/water-leak")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("LEAK-201|2026-12-08T10:15:00Z|1|3.6V"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.readings", hasSize(2)));

        mockMvc.perform(get("/alarms?status=active")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].priority").value("CRITICAL"))
                .andExpect(jsonPath("$.content[0].assetId").value("LEAK-201"));

        String woListJson = mockMvc.perform(get("/work-orders?status=open&priority=critical")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long woId = objectMapper.readTree(woListJson).get("content").get(0).get("id").asLong();

        // Recovery clears the alarm and adds a note without closing the Open work order
        mockMvc.perform(post("/ingest/water-leak")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("LEAK-201|2026-12-08T10:16:00Z|0|3.6V"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/alarms?status=active").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/alarms?status=cleared").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/work-orders/" + woId).header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.history[*].eventType", hasItem("ALARM_CLEARED_NOTE")));
    }

    @Test
    void workOrderListSortsByPriorityThenCreatedAtAndRejectsInvalidSort() throws Exception {
        // Older CRITICAL water-leak work order
        mockMvc.perform(post("/ingest/water-leak")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("LEAK-201|2026-12-08T10:15:00Z|1|3.6V"))
                .andExpect(status().isCreated());

        // Newer MEDIUM high-temperature work order
        long t0 = 1765000000L;
        ingestTemp("TMP-101", t0, 29.0);
        ingestTemp("TMP-101", t0 + 180, 29.5);
        ingestTemp("TMP-101", t0 + 360, 30.2);
        ingestTemp("TMP-101", t0 + 420, 31.0);

        mockMvc.perform(get("/work-orders?sort=priority").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].priority").value("CRITICAL"))
                .andExpect(jsonPath("$.content[1].priority").value("MEDIUM"));

        // Default/newest-first ordering surfaces the later-created MEDIUM work order
        mockMvc.perform(get("/work-orders?sort=createdAt").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].priority").value("MEDIUM"));

        mockMvc.perform(get("/work-orders?sort=dueDate").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fcuFaultEnforcesCmmsLifecycleAndUtcConversion() throws Exception {
        mockMvc.perform(post("/ingest/fcu")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serial":"FCU-301","time":"2026-12-08 10:15:00","data":"01051A"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/assets/FCU-301/latest").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].timestamp").value("2026-12-08T06:15:00Z"))
                .andExpect(jsonPath("$[?(@.metric=='fault_code')].value", hasItem(5.0)))
                .andExpect(jsonPath("$[?(@.metric=='setpoint')].value", hasItem(26.0)));

        String woJson = mockMvc.perform(get("/work-orders?status=OPEN").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long woId = objectMapper.readTree(woJson).get("content").get(0).get("id").asLong();

        // Cannot jump directly from OPEN to CLOSED
        mockMvc.perform(post("/work-orders/" + woId + "/close")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"notes":"Skip"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/work-orders/" + woId + "/assign")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicianId\":" + ahmedId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        mockMvc.perform(post("/work-orders/" + woId + "/start")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Blank notes rejected with 400
        mockMvc.perform(post("/work-orders/" + woId + "/close")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"notes":"   "}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/work-orders/" + woId + "/close")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"notes":"Replaced FCU fuse"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closingNotes").value("Replaced FCU fuse"));

        // Overview excludes CLOSED work orders while unfiltered list keeps all
        mockMvc.perform(get("/work-orders?excludeClosed=true").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/work-orders").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // Closed work order cannot transition again
        mockMvc.perform(post("/work-orders/" + woId + "/start")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isConflict());
    }

    @Test
    void highTempFiveMinuteWindowDeduplicatesAlarmsAndHandlesOutOfOrderLatest() throws Exception {
        long t0 = 1765000000L;
        ingestTemp("TMP-101", t0, 29.0);
        ingestTemp("TMP-101", t0 + 180, 29.5);
        ingestTemp("TMP-101", t0 + 360, 30.2);
        ingestTemp("TMP-101", t0 + 420, 31.0);
        // Slightly out-of-order historical reading must not overwrite latest value (31.0)
        ingestTemp("TMP-101", t0 + 120, 28.4);

        mockMvc.perform(get("/alarms?status=ACTIVE").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].priority").value("MEDIUM"));

        mockMvc.perform(get("/assets/TMP-101/latest").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.metric=='temperature')].value", hasItem(31.0)));

        String fromIso = Instant.ofEpochSecond(t0).toString();
        String toIso = Instant.ofEpochSecond(t0 + 420).toString();
        mockMvc.perform(get("/assets/TMP-101/readings?from=" + fromIso + "&to=" + toIso)
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)));
    }

    @Test
    void preventiveMaintenanceGeneratesIdempotentFcuWorkOrders() throws Exception {
        mockMvc.perform(post("/work-orders/preventive-maintenance/run")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].workOrderType").value("PREVENTIVE"))
                .andExpect(jsonPath("$[0].linkedAlarmId", is(nullValue())));

        // Immediate re-run must not duplicate preventive work orders within 90 days
        mockMvc.perform(post("/work-orders/preventive-maintenance/run")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void createsAndUpdatesDynamicAlarmRuleViaApiAndEvaluatesImmediately() throws Exception {
        String createdJson = mockMvc.perform(post("/rules")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Low temperature",
                                  "description": "Room below 18 C",
                                  "metric": "temperature",
                                  "operator": "LT",
                                  "threshold": 18.0,
                                  "durationSeconds": 0,
                                  "priority": "LOW",
                                  "enabled": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Low temperature"))
                .andReturn().getResponse().getContentAsString();
        long ruleId = objectMapper.readTree(createdJson).get("id").asLong();

        // Newly created rule evaluates immediately without code or restart
        ingestTemp("TMP-102", 1765000000L, 16.5);

        mockMvc.perform(get("/alarms?status=ACTIVE").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].ruleName").value("Low temperature"));

        // Disable rule and verify threshold update works via PATCH
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/rules/" + ruleId)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"threshold": 15.0, "enabled": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.threshold").value(15.0))
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/rules?page=0&size=2").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void reportsMqttStatusAndRejectsPublishCleanlyWhenDisabled() throws Exception {
        mockMvc.perform(get("/ingest/mqtt/status"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/ingest/mqtt/status")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(post("/ingest/temperature/mqtt")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"devId\":\"TMP-101\",\"ts\":1765000000,\"t\":29.4,\"bat\":87}"))
                .andExpect(status().isConflict());
    }

    @Test
    void createsFloorWithRoomsAndAddsRoomValidatingSchemaConstraints() throws Exception {
        String createdFloorJson = mockMvc.perform(post("/floors")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "building": "Marina Tower",
                                  "name": "Floor 3",
                                  "rooms": ["Conference Room", "Lounge"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Floor 3"))
                .andExpect(jsonPath("$.floorNumber").value(3))
                .andExpect(jsonPath("$.roomCount").value(2))
                .andExpect(jsonPath("$.assetCount").value(0))
                .andReturn().getResponse().getContentAsString();
        long floorId = objectMapper.readTree(createdFloorJson).get("id").asLong();

        // Duplicate floor name or floor number in the same building returns 409 Conflict
        mockMvc.perform(post("/floors")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"building":"Marina Tower","name":"floor 3","floorNumber":4}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/floors")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"building":"Marina Tower","name":"Floor 4","floorNumber":3}
                                """))
                .andExpect(status().isConflict());

        // Add room directly inside the floor and reject duplicate room names
        mockMvc.perform(post("/floors/" + floorId + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Electrical Closet"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Electrical Closet"))
                .andExpect(jsonPath("$.assetCount").value(0));

        mockMvc.perform(post("/floors/" + floorId + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"electrical closet"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/floors/" + floorId + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Facility summary includes newly added empty floors and rooms
        mockMvc.perform(get("/buildings").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].floorCount").value(3))
                .andExpect(jsonPath("$[0].roomCount").value(7));
    }

    @Test
    void renamesFloorAndRoomAndEnforcesCascadeConfirmationOnDelete() throws Exception {
        // Trigger an alarm + work order on LEAK-201 (Floor 1 / Pantry) to verify FK cascade cleanup
        mockMvc.perform(post("/ingest/water-leak")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("LEAK-201|2026-12-08T10:15:00Z|1|3.6V"))
                .andExpect(status().isCreated());

        String floorsJson = mockMvc.perform(get("/floors?building=Marina Tower")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long floor1Id = objectMapper.readTree(floorsJson).get("content").get(0).get("id").asLong();
        long floor2Id = objectMapper.readTree(floorsJson).get("content").get(1).get("id").asLong();

        // Rename Floor 1 -> Level 1 (reject duplicate Floor 2 name -> 409)
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/floors/" + floor1Id)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Floor 2","floorNumber":1}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/floors/" + floor1Id)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Level 1","floorNumber":10}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Level 1"))
                .andExpect(jsonPath("$.floorNumber").value(10));

        // Rename Pantry -> Kitchenette on Floor 1
        String roomsJson = mockMvc.perform(get("/floors/" + floor1Id + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long pantryId = -1;
        for (var node : objectMapper.readTree(roomsJson)) {
            if ("Pantry".equals(node.get("name").asText())) {
                pantryId = node.get("id").asLong();
            }
        }
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/floors/" + floor1Id + "/rooms/" + pantryId)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Kitchenette"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Kitchenette"));

        // Deleting room or floor containing assets requires force=true (returns 409 otherwise)
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor1Id + "/rooms/" + pantryId)
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isConflict());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor1Id + "/rooms/" + pantryId + "?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor2Id)
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isConflict());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor2Id + "?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/buildings").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].floorCount").value(1))
                .andExpect(jsonPath("$[0].roomCount").value(1))
                .andExpect(jsonPath("$[0].assetCount").value(1));
    }

    @Test
    void createsRenamesRelocatesAndDeletesAssetEnforcingSchemaRules() throws Exception {
        String floorsJson = mockMvc.perform(get("/floors").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long floor1Id = ((Number) com.jayway.jsonpath.JsonPath.read(floorsJson, "$.content[0].id")).longValue();
        long floor2Id = ((Number) com.jayway.jsonpath.JsonPath.read(floorsJson, "$.content[1].id")).longValue();

        String floor1RoomsJson = mockMvc.perform(get("/floors/" + floor1Id + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long floor1RoomId = ((Number) com.jayway.jsonpath.JsonPath.read(floor1RoomsJson, "$[0].id")).longValue();

        String floor2RoomsJson = mockMvc.perform(get("/floors/" + floor2Id + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long floor2RoomId = ((Number) com.jayway.jsonpath.JsonPath.read(floor2RoomsJson, "$[0].id")).longValue();
        String floor2RoomName = com.jayway.jsonpath.JsonPath.read(floor2RoomsJson, "$[0].name");

        // Reject mismatched deviceType, invalid ID characters, and missing room hierarchy
        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "temp-new-01",
                                  "name": "Lobby Temp Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "deviceType": "water-leak",
                                  "roomId": %d
                                }
                                """.formatted(floor1RoomId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "bad id!",
                                  "name": "Lobby Temp Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": %d
                                }
                                """.formatted(floor1RoomId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "temp-orphan-01",
                                  "name": "Orphan Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": 999999
                                }
                                """))
                .andExpect(status().isNotFound());

        // Create valid asset on floor 1 room
        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "temp-custom-01",
                                  "name": "Lobby Temp Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": %d
                                }
                                """.formatted(floor1RoomId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("temp-custom-01"))
                .andExpect(jsonPath("$.deviceType").value("temperature"))
                .andExpect(jsonPath("$.floor").value("Floor 1"));

        // Reject case-insensitive duplicate asset ID
        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "TEMP-CUSTOM-01",
                                  "name": "Duplicate Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": %d
                                }
                                """.formatted(floor1RoomId)))
                .andExpect(status().isConflict());

        // Rename & relocate asset to floor 2 room
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/assets/temp-custom-01")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Annex Temp Sensor",
                                  "roomId": %d
                                }
                                """.formatted(floor2RoomId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Annex Temp Sensor"))
                .andExpect(jsonPath("$.floor").value("Floor 2"))
                .andExpect(jsonPath("$.room").value(floor2RoomName));

        // Ingest reading, then enforce cascade confirmation before delete
        ingestTemp("temp-custom-01", 1_765_000_000L, 22.5);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/assets/temp-custom-01")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isConflict());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/assets/temp-custom-01?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/assets/temp-custom-01/latest").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNotFound());

        // Remove all floors -> verify an asset cannot be created without at least one floor & room
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor1Id + "?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/floors/" + floor2Id + "?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "temp-no-floor",
                                  "name": "No Floor Asset",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": %d
                                }
                                """.formatted(floor1RoomId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createsRenamesAndDeletesFacilitiesEnforcingSchemaRules() throws Exception {
        // Reject blank facility name
        mockMvc.perform(post("/buildings")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   " }
                                """))
                .andExpect(status().isBadRequest());

        // Reject case-insensitive duplicate building name ("Marina Tower")
        mockMvc.perform(post("/buildings")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "marina tower" }
                                """))
                .andExpect(status().isConflict());

        // Create two facilities
        String creekJson = mockMvc.perform(post("/buildings")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Creekside Tower" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Creekside Tower"))
                .andExpect(jsonPath("$.floorCount").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long creekId = ((Number) com.jayway.jsonpath.JsonPath.read(creekJson, "$.id")).longValue();

        String emptySiteJson = mockMvc.perform(post("/buildings")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Bayfront Annex" }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long emptySiteId = ((Number) com.jayway.jsonpath.JsonPath.read(emptySiteJson, "$.id")).longValue();

        // Reject duplicate rename against existing facility
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/buildings/" + creekId)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "BAYFRONT ANNEX" }
                                """))
                .andExpect(status().isConflict());

        // Valid rename
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/buildings/" + creekId)
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Creekside North" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Creekside North"));

        // Add floor + room + asset + reading under renamed facility, then enforce cascade confirmation on delete
        String createdFloorJson = mockMvc.perform(post("/floors")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Podium",
                                  "building": "Creekside North",
                                  "rooms": ["Security Desk"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long podiumId = ((Number) com.jayway.jsonpath.JsonPath.read(createdFloorJson, "$.id")).longValue();

        String roomsJson = mockMvc.perform(get("/floors/" + podiumId + "/rooms")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long securityRoomId = ((Number) com.jayway.jsonpath.JsonPath.read(roomsJson, "$[0].id")).longValue();

        mockMvc.perform(post("/assets")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "temp-creek-01",
                                  "name": "Security Temp Sensor",
                                  "assetType": "TEMPERATURE_SENSOR",
                                  "roomId": %d
                                }
                                """.formatted(securityRoomId)))
                .andExpect(status().isCreated());
        ingestTemp("temp-creek-01", 1_765_000_000L, 23.0);

        mockMvc.perform(get("/buildings").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].healthyAssets").value(5))
                .andExpect(jsonPath("$[0].criticalAlarms").value(0))
                .andExpect(jsonPath("$[1].name").value("Creekside North"))
                .andExpect(jsonPath("$[1].healthyAssets").value(1));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/buildings/" + creekId)
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isConflict());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/buildings/" + creekId + "?force=true")
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        // Empty facility deletes directly without force=true
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/buildings/" + emptySiteId)
                        .header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/assets/temp-creek-01/latest").header(API_KEY_HEADER, VALID_API_KEY))
                .andExpect(status().isNotFound());
    }

    private void ingestTemp(String deviceId, long epochSeconds, double temp) throws Exception {
        String payload = String.format(
                "{\"devId\":\"%s\",\"ts\":%d,\"t\":%.1f,\"bat\":85}",
                deviceId, epochSeconds, temp);
        mockMvc.perform(post("/ingest/temperature")
                        .header(API_KEY_HEADER, VALID_API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());
    }
}
