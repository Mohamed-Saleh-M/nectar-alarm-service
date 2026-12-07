-- Seed Marina Tower building hierarchy, assets, technicians, and data-driven alarm rules

INSERT INTO buildings (name) VALUES ('Marina Tower');

INSERT INTO floors (building_id, name, floor_number)
SELECT b.id, v.name, v.floor_number
FROM buildings b
JOIN (VALUES
    ('Floor 1', 1),
    ('Floor 2', 2)
) AS v(name, floor_number) ON TRUE
WHERE b.name = 'Marina Tower';

INSERT INTO rooms (floor_id, name)
SELECT f.id, v.room_name
FROM floors f
JOIN buildings b ON f.building_id = b.id
JOIN (VALUES
    ('Floor 1', 'Meeting Room A'),
    ('Floor 1', 'Pantry'),
    ('Floor 2', 'Office 201'),
    ('Floor 2', 'Server Room')
) AS v(floor_name, room_name) ON f.name = v.floor_name
WHERE b.name = 'Marina Tower';

INSERT INTO assets (id, room_id, asset_type, device_type, name)
SELECT v.asset_id, r.id, v.asset_type, v.device_type, v.asset_name
FROM rooms r
JOIN floors f ON r.floor_id = f.id
JOIN buildings b ON f.building_id = b.id
JOIN (VALUES
    ('TMP-101', 'Floor 1', 'Meeting Room A', 'TEMPERATURE_SENSOR', 'temperature', 'Meeting Room A Temperature Sensor'),
    ('TMP-102', 'Floor 2', 'Office 201',     'TEMPERATURE_SENSOR', 'temperature', 'Office 201 Temperature Sensor'),
    ('LEAK-201', 'Floor 1', 'Pantry',        'WATER_LEAK_SENSOR',  'water-leak',  'Pantry Water Leak Sensor'),
    ('FCU-301', 'Floor 2', 'Office 201',     'FCU_CONTROLLER',     'fcu',         'Office 201 FCU Controller'),
    ('FCU-302', 'Floor 2', 'Server Room',    'FCU_CONTROLLER',     'fcu',         'Server Room FCU Controller')
) AS v(asset_id, floor_name, room_name, asset_type, device_type, asset_name)
    ON f.name = v.floor_name AND r.name = v.room_name
WHERE b.name = 'Marina Tower';

INSERT INTO technicians (name, specialty) VALUES
    ('Ahmed (HVAC)', 'HVAC'),
    ('Ravi (Plumbing)', 'Plumbing');

INSERT INTO alarm_rules (name, description, metric, asset_type, operator, threshold, duration_seconds, priority, enabled) VALUES
    ('High temperature', 'Room temperature above 28 C for 5 minutes or more', 'temperature', NULL, 'GT', 28.0, 300, 'MEDIUM', TRUE),
    ('Water leak', 'Water leak detected (leak = 1)', 'leak', NULL, 'EQ', 1.0, 0, 'CRITICAL', TRUE),
    ('FCU fault', 'FCU controller fault code is non-zero', 'fault_code', NULL, 'NEQ', 0.0, 0, 'HIGH', TRUE),
    ('Low battery', 'Temperature sensor battery below 20%', 'battery', 'TEMPERATURE_SENSOR', 'LT', 20.0, 0, 'LOW', TRUE),
    ('Low battery', 'Water leak sensor battery below 3.0 V', 'battery', 'WATER_LEAK_SENSOR', 'LT', 3.0, 0, 'LOW', TRUE);
