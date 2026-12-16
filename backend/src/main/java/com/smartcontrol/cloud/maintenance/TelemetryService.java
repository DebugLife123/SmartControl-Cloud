package com.smartcontrol.cloud.maintenance;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelemetryService {
    public record Reading(UUID eventId, String deviceCode, long seq, Instant timestamp, BigDecimal temperature) {}
    private static final BigDecimal LIMIT = BigDecimal.valueOf(70);
    private final JdbcTemplate db;
    public TelemetryService(JdbcTemplate db) { this.db = db; }

    @Transactional
    public void accept(String topic, Reading r) {
        String[] path = topic.split("/", -1);
        if (r == null || path.length != 5 || !path[0].equals("factory") || !path[2].equals("devices") ||
                !path[4].equals("telemetry") || !path[3].equals(r.deviceCode()) || r.eventId() == null ||
                r.seq() <= 0 || r.timestamp() == null || r.temperature() == null)
            throw new IllegalArgumentException("Invalid topic or telemetry fields");
        var devices = db.queryForList("""
            SELECT d.id FROM device d JOIN workshop w ON w.id=d.workshop_id
            WHERE d.code=? AND cast(w.factory_id as char)=? FOR UPDATE
            """, Long.class, r.deviceCode(), path[1]);
        if (devices.isEmpty()) throw new IllegalArgumentException("Device outside topic factory");
        long device = devices.get(0);
        boolean late = db.queryForObject("SELECT EXISTS(SELECT 1 FROM telemetry_event WHERE device_id=? AND seq>=?)",
                Boolean.class, device, r.seq());
        Timestamp time = Timestamp.from(r.timestamp());
        int inserted = com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO telemetry_event VALUES (?,?,?,?,?,?)",
                device, r.eventId().toString(), r.seq(), time, r.temperature(), late);
        if (inserted == 0 || late) return;
        if (r.temperature().compareTo(LIMIT) <= 0) {
            db.update("UPDATE device_alarm SET recovered_at=?, recovery_value=? WHERE device_id=? AND recovered_at IS NULL",
                    time, r.temperature(), device);
            return;
        }
        int active = db.update("UPDATE device_alarm SET sample_count=sample_count+1 WHERE device_id=? AND recovered_at IS NULL", device);
        if (active > 0) return;
        long alarm = com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO device_alarm(device_id,opened_at,opening_value) VALUES (?,?,?)", device, time, r.temperature());
        db.update("INSERT INTO outbox_event(event_id,event_type,aggregate_id,payload) VALUES (?,'REPAIR_REQUEST',?,json_object('alarmId',?))",UUID.randomUUID().toString(),Long.toString(alarm),alarm);
    }
}
