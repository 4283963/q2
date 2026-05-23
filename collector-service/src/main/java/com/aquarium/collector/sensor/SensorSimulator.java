package com.aquarium.collector.sensor;

import com.aquarium.common.dto.SensorData;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class SensorSimulator {

    private static final List<SensorProfile> PROFILES = List.of(
            new SensorProfile("ph", "pH 值", "", 6.5, 8.5),
            new SensorProfile("nh3n", "氨氮", "mg/L", 0.0, 1.5),
            new SensorProfile("temp", "水温", "°C", 22.0, 32.0)
    );

    private final CopyOnWriteArrayList<SensorProfile> runtimeProfiles = new CopyOnWriteArrayList<>(PROFILES);

    public List<SensorData> sampleAll() {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        long now = System.currentTimeMillis();
        return runtimeProfiles.stream().map(p -> {
            double v;
            if (p.override != null) {
                v = p.override;
            } else {
                double range = p.max - p.min;
                v = p.min + rnd.nextDouble() * range;
            }
            return SensorData.builder()
                    .sensorId(p.id)
                    .sensorName(p.name)
                    .unit(p.unit)
                    .value(Math.round(v * 100.0) / 100.0)
                    .timestamp(now)
                    .build();
        }).toList();
    }

    public void injectAnomaly(String sensorId, double value) {
        runtimeProfiles.stream()
                .filter(p -> p.id.equals(sensorId))
                .findFirst()
                .ifPresent(p -> p.override = value);
    }

    public void clearAnomaly(String sensorId) {
        runtimeProfiles.stream()
                .filter(p -> p.id.equals(sensorId))
                .findFirst()
                .ifPresent(p -> p.override = null);
    }

    private static class SensorProfile {
        final String id;
        final String name;
        final String unit;
        final double min;
        final double max;
        volatile Double override;

        SensorProfile(String id, String name, String unit, double min, double max) {
            this.id = id;
            this.name = name;
            this.unit = unit;
            this.min = min;
            this.max = max;
        }
    }
}
