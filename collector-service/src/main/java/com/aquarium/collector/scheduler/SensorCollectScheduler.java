package com.aquarium.collector.scheduler;

import com.aquarium.common.constant.QueueConstants;
import com.aquarium.common.dto.SensorData;
import com.aquarium.collector.sensor.SensorSimulator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
public class SensorCollectScheduler {

    private final SensorSimulator simulator;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sensor-collector");
        t.setDaemon(true);
        return t;
    });

    private final AtomicReference<ScheduledFuture<?>> currentTask = new AtomicReference<>();
    private final ReentrantLock lock = new ReentrantLock();

    private volatile long intervalSeconds;

    @Value("${aquarium.collector.queue-key:" + QueueConstants.SENSOR_QUEUE_KEY + "}")
    private String queueKey;

    public SensorCollectScheduler(
            SensorSimulator simulator,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${aquarium.collector.interval-seconds:3}") long intervalSeconds) {
        this.simulator = simulator;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.intervalSeconds = intervalSeconds;
    }

    @PostConstruct
    public void start() {
        schedule(intervalSeconds);
    }

    @PreDestroy
    public void stop() {
        scheduler.shutdownNow();
    }

    private void schedule(long seconds) {
        lock.lock();
        try {
            ScheduledFuture<?> old = currentTask.getAndSet(null);
            if (old != null) {
                old.cancel(false);
            }
            ScheduledFuture<?> future = scheduler.scheduleWithFixedDelay(
                    this::collect, seconds, seconds, TimeUnit.SECONDS);
            currentTask.set(future);
            log.info("采集调度已(重)启动, 间隔 {} 秒", seconds);
        } finally {
            lock.unlock();
        }
    }

    public void setIntervalSeconds(long seconds) {
        if (seconds < 1) {
            throw new IllegalArgumentException("间隔不能小于 1 秒");
        }
        if (seconds > 3600) {
            throw new IllegalArgumentException("间隔不能大于 3600 秒");
        }
        this.intervalSeconds = seconds;
        schedule(seconds);
    }

    public long getIntervalSeconds() {
        return intervalSeconds;
    }

    public void collect() {
        List<SensorData> samples = simulator.sampleAll();
        for (SensorData sample : samples) {
            try {
                String json = objectMapper.writeValueAsString(sample);
                redisTemplate.opsForList().rightPush(queueKey, json);
            } catch (JsonProcessingException e) {
                log.error("序列化传感器数据失败: {}", sample, e);
            }
        }
        log.debug("已采集 {} 条传感器数据", samples.size());
    }
}
