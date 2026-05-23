package com.aquarium.biz.controller;

import com.aquarium.biz.entity.Alarm;
import com.aquarium.biz.entity.ControlLog;
import com.aquarium.biz.repository.AlarmRepository;
import com.aquarium.biz.repository.ControlLogRepository;
import com.aquarium.biz.service.SensorDataCache;
import com.aquarium.common.dto.SensorData;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MonitorController {

    private final SensorDataCache cache;
    private final AlarmRepository alarmRepository;
    private final ControlLogRepository controlLogRepository;

    @GetMapping("/latest")
    public Map<String, SensorData> latest() {
        return cache.getLatest();
    }

    @GetMapping("/history")
    public Map<String, List<SensorData>> history() {
        return cache.getHistory();
    }

    @GetMapping("/alarms")
    public List<Alarm> alarms() {
        return alarmRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @GetMapping("/control-logs")
    public List<ControlLog> controlLogs() {
        return controlLogRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
