package com.smartcontrol.cloud.insights;

import io.micrometer.core.instrument.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Durable DB gauges allow reconciliation after an application restart. No user or device tags. */
@Component
class OperationsMetrics {
    OperationsMetrics(JdbcTemplate db,MeterRegistry registry){
        gauge(db,registry,"scc_mqtt_events","SELECT count(*) FROM telemetry_event");
        gauge(db,registry,"scc_alarms","SELECT count(*) FROM device_alarm");
        gauge(db,registry,"scc_dispatch_done","SELECT count(*) FROM outbox_event WHERE status='DONE'");
        gauge(db,registry,"scc_dispatch_dead","SELECT count(*) FROM outbox_event WHERE status='DEAD'");
        gauge(db,registry,"scc_dispatch_backlog","SELECT count(*) FROM outbox_event WHERE status IN ('PENDING','PUBLISHED')");
        gauge(db,registry,"scc_dispatch_delay_seconds","SELECT coalesce(avg(timestampdiff(microsecond,created_at,processed_at)/1000000.0),0) FROM outbox_event WHERE processed_at IS NOT NULL");
    }
    private void gauge(JdbcTemplate db,MeterRegistry registry,String name,String query){Gauge.builder(name,db,d->d.queryForObject(query,Double.class)).register(registry);}
}
