package com.aquarium.biz.controller;

import com.aquarium.biz.entity.ControlLog;
import com.aquarium.biz.service.ControlService;
import com.aquarium.biz.service.RealtimePushService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/control")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ControlController {

    private final ControlService controlService;
    private final RealtimePushService pushService;

    @PostMapping("/drain")
    public Map<String, Object> drain(@RequestParam(required = false) String operator) {
        ControlLog log = controlService.execute(ControlService.Action.DRAIN, operator);
        pushService.broadcastControl(log);
        return Map.of("status", "ok", "action", "DRAIN", "log", log);
    }

    @PostMapping("/fill")
    public Map<String, Object> fill(@RequestParam(required = false) String operator) {
        ControlLog log = controlService.execute(ControlService.Action.FILL, operator);
        pushService.broadcastControl(log);
        return Map.of("status", "ok", "action", "FILL", "log", log);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop(@RequestParam(required = false) String operator) {
        ControlLog log = controlService.execute(ControlService.Action.STOP, operator);
        pushService.broadcastControl(log);
        return Map.of("status", "ok", "action", "STOP", "log", log);
    }
}
