package com.smartcontrol.cloud.maintenance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="smartcontrol.mqtt.enabled", havingValue="true")
class TelemetrySubscriber implements MqttCallback {
    private static final Logger log = LoggerFactory.getLogger(TelemetrySubscriber.class);
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final MqttClient client;
    private final TelemetryService service;
    private final ObjectMapper json;
    TelemetrySubscriber(@Value("${smartcontrol.mqtt.uri}") String uri, TelemetryService service, ObjectMapper json) throws MqttException {
        client = new MqttClient(uri, "smartcontrol-telemetry-v1", new MemoryPersistence());
        this.service = service;
        this.json = json;
    }
    @PostConstruct void start() {
        client.setCallback(this);
        worker.scheduleWithFixedDelay(this::connect, 0, 3, TimeUnit.SECONDS);
    }
    private void connect() {
        if (client.isConnected()) return;
        try {
            var options = new MqttConnectOptions();
            options.setCleanSession(false);
            options.setConnectionTimeout(3);
            client.connect(options);
            client.subscribe("factory/+/devices/+/telemetry", 1);
            log.info("Subscribed to device telemetry");
        } catch (MqttException ex) {
            log.warn("Telemetry connection failed: {}", ex.getMessage());
            try { if (client.isConnected()) client.disconnectForcibly(); } catch (MqttException ignored) { }
        }
    }
    @Override public void messageArrived(String topic, MqttMessage message) throws Exception {
        // QoS 1 is acknowledged after this callback returns and the database transaction has committed.
        try {
            var reading = json.readValue(new String(message.getPayload(), StandardCharsets.UTF_8), TelemetryService.Reading.class);
            service.accept(topic, reading);
        } catch (JsonProcessingException | IllegalArgumentException malformed) {
            log.warn("Discarded invalid device telemetry on {}", topic);
        }
    }
    @Override public void connectionLost(Throwable cause) { log.warn("Telemetry disconnected", cause); }
    @Override public void deliveryComplete(IMqttDeliveryToken token) { }
    @PreDestroy void stop() throws MqttException {
        worker.shutdownNow();
        if (client.isConnected()) client.disconnect();
        client.close();
    }
}
