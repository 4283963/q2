package com.aquarium.biz.config;

import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Slf4j
@Component
@RequiredArgsConstructor
public class PoolMonitor {

    private final DataSource dataSource;

    @Scheduled(fixedDelay = 30000)
    public void logPoolStats() {
        if (dataSource instanceof HikariDataSource hikari) {
            var pool = hikari.getHikariPoolMXBean();
            if (pool != null) {
                int active = pool.getActiveConnections();
                int idle = pool.getIdleConnections();
                int total = pool.getTotalConnections();
                int threads = pool.getThreadsAwaitingConnection();

                log.info("HikariPool stats - active:{}, idle:{}, total:{}, waiting:{}",
                        active, idle, total, threads);

                if (threads > 0) {
                    log.warn("连接池出现等待线程 {} 个，可能存在连接泄漏或瓶颈", threads);
                }
                if (active >= hikari.getMaximumPoolSize()) {
                    log.error("连接池已满！active={}/max={}，所有连接均被占用",
                            active, hikari.getMaximumPoolSize());
                }
            }
        }
    }
}
