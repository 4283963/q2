package com.aquarium.biz.service;

import com.aquarium.biz.entity.ControlLog;
import com.aquarium.biz.repository.ControlLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ControlService {

    public enum Action {
        DRAIN, FILL, STOP
    }

    private final ControlLogRepository controlLogRepository;

    public ControlLog execute(Action action, String operator) {
        ControlLog log = ControlLog.builder()
                .action(action.name())
                .operator(operator == null ? "anonymous" : operator)
                .status("SUCCESS")
                .remark("模拟执行: " + action.name())
                .build();
        ControlLog saved = controlLogRepository.save(log);
        log.info("远程控制指令已记录: {}", saved);
        return saved;
    }
}
