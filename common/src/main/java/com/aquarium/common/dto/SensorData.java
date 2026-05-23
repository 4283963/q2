package com.aquarium.common.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SensorData implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String SENSOR_PH = "ph";
    public static final String SENSOR_NH3N = "nh3n";
    public static final String SENSOR_TEMP = "temp";

    private String sensorId;
    private String sensorName;
    private String unit;
    private double value;
    private long timestamp;
}
