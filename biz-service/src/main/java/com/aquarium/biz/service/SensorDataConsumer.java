package com.aquarium.biz.service;

import com.aquarium.biz.entity.Alarm;
import com.aquarium.common.constant.QueueConstants;
import com.aquarium.common.dto.SensorData;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SensorDataConsumer {

    private static final int MAX_BATCH_PER_POLL = 100;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final SensorDataCache cache;
    private final AlarmService alarmService;
    private final RealtimePushService pushService;

    @Value("${aquarium.queue-key:" + QueueConstants.SENSOR_QUEUE_KEY + "}")
    private String queueKey;

    @Scheduled(fixedDelayString = "${aquarium.polling-interval-ms}")
    public void consumeOnce() {
        List<String> batch = redisTemplate.opsForList()
                .leftPop(queueKey, MAX_BATCH_PER_POLL);
        if (batch == null || batch.isEmpty()) {
            return;
        }

        for (String json : batch) {
            try {
                SensorData data = objectMapper.readValue(json, SensorData.class);
                cache.push(data);
                Optional<Alarm> alarm = alarmService.evaluate(data);
                pushService.broadcast(data, alarm.orElse(null));
            } catch (JsonProcessingException e) {
                log.warn("解析传感器数据失败: {}", json, e);
            } catch (Exception e) {
                log.error("处理传感器数据异常", e);
            }
        }

        if (log.isDebugEnabled()) {
            log.debug("本轮消费 {} 条数据", batch.size());
        }
    }
}
