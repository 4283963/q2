package com.aquarium.biz.service;

import com.aquarium.biz.config.ThresholdConfig;
import com.aquarium.biz.entity.Alarm;
import com.aquarium.biz.repository.AlarmRepository;
import com.aquarium.common.dto.SensorData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {

    private final ThresholdConfig threshold;
    private final AlarmRepository alarmRepository;

    public Optional<Alarm> evaluate(SensorData data) {
        return switch (data.getSensorId()) {
            case SensorData.SENSOR_PH -> checkRange(data, threshold.getPhMin(), threshold.getPhMax(), "pH 值");
            case SensorData.SENSOR_NH3N -> checkUpper(data, threshold.getNh3nMax(), "氨氮");
            case SensorData.SENSOR_TEMP -> checkRange(data, threshold.getTempMin(), threshold.getTempMax(), "水温");
            default -> Optional.empty();
        };
    }

    private Optional<Alarm> checkUpper(SensorData data, double max, String label) {
        if (data.getValue() > max) {
            return save(data, "HIGH", label + " 超过上限 " + max);
        }
        return Optional.empty();
    }

    private Optional<Alarm> checkRange(SensorData data, double min, double max, String label) {
        if (data.getValue() < min) {
            return save(data, "LOW", label + " 低于下限 " + min);
        }
        if (data.getValue() > max) {
            return save(data, "HIGH", label + " 超过上限 " + max);
        }
        return Optional.empty();
    }

    private Optional<Alarm> save(SensorData data, String level, String message) {
        Alarm alarm = Alarm.builder()
                .sensorId(data.getSensorId())
                .sensorName(data.getSensorName())
                .metricValue(data.getValue())
                .thresholdDesc(message)
                .level(level)
                .message(String.format("[%s] %s=%.2f %s", level, data.getSensorName(), data.getValue(), data.getUnit()))
                .build();
        Alarm saved = alarmRepository.save(alarm);
        log.warn("生成报警: {}", saved.getMessage());
        return Optional.of(saved);
    }
}
