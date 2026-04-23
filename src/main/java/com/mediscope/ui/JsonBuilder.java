package com.mediscope.ui;

import com.mediscope.model.VitalReading;

import java.util.List;

/** Hand-rolled JSON serialiser for VitalReading lists — no external library needed. */
public final class JsonBuilder {
    private JsonBuilder() {}

    public static String toJson(List<VitalReading> readings) {
        StringBuilder sb = new StringBuilder("{\"readings\":[");
        for (int i = 0; i < readings.size(); i++) {
            if (i > 0) sb.append(',');
            VitalReading r = readings.get(i);
            sb.append('{')
              .append("\"t\":").append(r.takenAt().toEpochMilli()).append(',')
              .append("\"temp\":").append(String.format("%.2f", r.temperatureC())).append(',')
              .append("\"hr\":").append(r.heartRate()).append(',')
              .append("\"sbp\":").append(r.systolic()).append(',')
              .append("\"dbp\":").append(r.diastolic()).append(',')
              .append("\"spo2\":").append(r.spo2()).append(',')
              .append("\"rr\":").append(r.respiratoryRate())
              .append('}');
        }
        sb.append("]}");
        return sb.toString();
    }
}
