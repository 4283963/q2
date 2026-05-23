package com.aquarium.collector.controller;

import com.aquarium.common.dto.SensorData;
import com.aquarium.collector.scheduler.SensorCollectScheduler;
import com.aquarium.collector.sensor.SensorSimulator;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sensors")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class SensorController {

    private final SensorSimulator simulator;
    private final SensorCollectScheduler scheduler;

    @GetMapping("/sample")
    public List<SensorData> sampleOnce() {
        return simulator.sampleAll();
    }

    @GetMapping("/interval")
    public Map<String, Object> getInterval() {
        return Map.of("intervalSeconds", scheduler.getIntervalSeconds());
    }

    @PutMapping("/interval")
    public Map<String, Object> setInterval(@RequestParam long seconds) {
        scheduler.setIntervalSeconds(seconds);
        return Map.of("intervalSeconds", scheduler.getIntervalSeconds(), "action", "interval-updated");
    }

    @PostMapping("/{sensorId}/anomaly")
    public Map<String, Object> setAnomaly(@PathVariable String sensorId,
                                          @RequestParam double value) {
        simulator.injectAnomaly(sensorId, value);
        return Map.of("sensorId", sensorId, "value", value, "action", "anomaly-injected");
    }

    @DeleteMapping("/{sensorId}/anomaly")
    public Map<String, Object> clearAnomaly(@PathVariable String sensorId) {
        simulator.clearAnomaly(sensorId);
        return Map.of("sensorId", sensorId, "action", "anomaly-cleared");
    }
}
