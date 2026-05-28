package com.hartip.monitoring_app.hartip.controller;

import com.hartip.monitoring_app.hartip.service.HartIpService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.ModelAndView;
import java.util.HashMap;
import java.util.Map;

@RestController
public class SensorController {

    private final HartIpService hartIpService;

    public SensorController(HartIpService hartIpService) {
        this.hartIpService = hartIpService;
    }

    @GetMapping("/")
    public ModelAndView index() {
        return new ModelAndView("index");
    }

    // ⬅️ 수정된 부분: 단일 값이 아니라 JSON(Map) 형태로 3가지 데이터를 모두 반환
    @GetMapping("/api/data")
    public Map<String, Object> getSensorData() {
        Map<String, Object> data = new HashMap<>();
        data.put("value", hartIpService.getLatestSensorValue());
        data.put("battery", hartIpService.getBatteryLevel());
        data.put("status", hartIpService.getDeviceStatus());
        return data;
    }
}