package com.mediscope.model;

import java.time.Instant;

public record VitalReading(
        Instant takenAt,
        double temperatureC,
        int heartRate,
        int systolic,
        int diastolic,
        int spo2,
        int respiratoryRate
) {}
