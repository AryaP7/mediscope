package com.mediscope.rules;

/** Every tunable threshold in one place. Edit here to change rule behaviour. */
public final class Thresholds {
    private Thresholds() {}

    // --- Temperature (°C) ---
    public static final double TEMP_HYPOTHERMIA        = 35.0;
    public static final double TEMP_NORMAL_LOW         = 36.1;
    public static final double TEMP_NORMAL_HIGH        = 37.2;
    public static final double TEMP_LOW_GRADE_LOW      = 37.3;
    public static final double TEMP_LOW_GRADE_HIGH     = 38.0;
    public static final double TEMP_FEVER_LOW          = 38.1;
    public static final double TEMP_FEVER_HIGH         = 39.0;
    public static final double TEMP_HIGH_FEVER_LOW     = 39.1;
    public static final double TEMP_HIGH_FEVER_HIGH    = 41.0;
    public static final double TEMP_HYPERPYREXIA       = 41.0;

    // --- Heart Rate (bpm) ---
    public static final int HR_BRADYCARDIA_WARNING     = 50;
    public static final int HR_BRADYCARDIA             = 60;
    public static final int HR_TACHYCARDIA             = 100;
    public static final int HR_TACHYCARDIA_WARNING     = 120;
    public static final int HR_TACHYCARDIA_CRITICAL    = 150;

    // --- Blood Pressure (mmHg) ---
    public static final int SBP_HYPOTENSION            = 90;
    public static final int DBP_HYPOTENSION            = 60;
    public static final int SBP_HTN1_LOW               = 130;
    public static final int SBP_HTN1_HIGH              = 139;
    public static final int DBP_HTN1_LOW               = 80;
    public static final int DBP_HTN1_HIGH              = 89;
    public static final int SBP_HTN2                   = 140;
    public static final int DBP_HTN2                   = 90;
    public static final int SBP_HTN_CRISIS             = 180;
    public static final int DBP_HTN_CRISIS             = 120;

    // --- SpO₂ (%) ---
    public static final int SPO2_SEVERE                = 90;
    public static final int SPO2_MILD_LOW              = 91;
    public static final int SPO2_MILD_HIGH             = 94;

    // --- Respiratory Rate (breaths/min) ---
    public static final int RR_BRADYPNEA               = 12;
    public static final int RR_TACHYPNEA               = 20;
    public static final int RR_TACHYPNEA_WARNING       = 30;

    // --- Trend windows (minutes) and deltas ---
    public static final long TREND_HR_WINDOW_MIN       = 5;
    public static final int  TREND_HR_DELTA            = 30;   // bpm

    public static final long TREND_SPO2_WINDOW_MIN     = 10;
    public static final int  TREND_SPO2_DELTA          = 5;    // %

    public static final long TREND_TEMP_WINDOW_MIN     = 30;
    public static final double TREND_TEMP_DELTA        = 1.0;  // °C

    public static final long TREND_SBP_WINDOW_MIN      = 10;
    public static final int  TREND_SBP_DELTA           = 40;   // mmHg
}
