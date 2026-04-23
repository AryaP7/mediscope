package com.mediscope.model;

import java.time.Instant;

public record ConditionFlag(
        String condition,
        Severity severity,
        double triggeringValue,
        String thresholdDescription,
        String explanation,
        Instant timestamp
) {}
