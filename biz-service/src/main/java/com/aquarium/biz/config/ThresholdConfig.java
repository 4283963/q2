package com.aquarium.biz.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "aquarium.thresholds")
public class ThresholdConfig {
    private double phMin = 6.5;
    private double phMax = 8.5;
    private double nh3nMax = 0.5;
    private double tempMin = 22.0;
    private double tempMax = 30.0;
}
