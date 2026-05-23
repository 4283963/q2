package com.aquarium.biz.service;

import com.aquarium.biz.entity.Alarm;
import com.aquarium.common.dto.SensorData;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimePushService {

    private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ObjectMapper objectMapper;

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(t -> emitters.remove(emitter));
        emitters.add(emitter);
        log.info("新 SSE 订阅者加入, 当前订阅数: {}", emitters.size());
        return emitter;
    }

    public void broadcast(SensorData data, Alarm alarm) {
        if (emitters.isEmpty()) return;
        try {
            String eventJson = objectMapper.writeValueAsString(Map.of(
                    "type", "sensor",
                    "data", data,
                    "alarm", alarm
            ));
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().name("sensor").data(eventJson));
                } catch (IOException e) {
                    emitters.remove(emitter);
                }
            }
        } catch (JsonProcessingException e) {
            log.warn("序列化推送数据失败", e);
        }
    }

    public void broadcastControl(com.aquarium.biz.entity.ControlLog controlLog) {
        if (emitters.isEmpty()) return;
        try {
            String eventJson = objectMapper.writeValueAsString(Map.of(
                    "type", "control",
                    "data", controlLog
            ));
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().name("control").data(eventJson));
                } catch (IOException e) {
                    emitters.remove(emitter);
                }
            }
        } catch (JsonProcessingException e) {
            log.warn("序列化推送数据失败", e);
        }
    }
}
