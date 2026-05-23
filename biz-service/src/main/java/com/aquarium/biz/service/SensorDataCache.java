package com.aquarium.biz.service;

import com.aquarium.common.dto.SensorData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Slf4j
@Service
public class SensorDataCache {

    private static final int MAX_POINTS = 60;

    private final Map<String, ConcurrentLinkedDeque<SensorData>> history = new ConcurrentHashMap<>();
    private final Map<String, SensorData> latest = new ConcurrentHashMap<>();

    public void push(SensorData data) {
        latest.put(data.getSensorId(), data);
        history.computeIfAbsent(data.getSensorId(), k -> new ConcurrentLinkedDeque<>())
                .addLast(data);
        ConcurrentLinkedDeque<SensorData> deque = history.get(data.getSensorId());
        while (deque.size() > MAX_POINTS) {
            deque.pollFirst();
        }
    }

    public Map<String, SensorData> getLatest() {
        return new HashMap<>(latest);
    }

    public Map<String, List<SensorData>> getHistory() {
        Map<String, List<SensorData>> result = new HashMap<>();
        history.forEach((k, v) -> result.put(k, new ArrayList<>(v)));
        return result;
    }
}
