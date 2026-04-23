package com.mediscope.rules;

import com.mediscope.model.ConditionFlag;
import com.mediscope.model.Severity;
import com.mediscope.model.VitalReading;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class RuleEngine {
    private RuleEngine() {}

    /** Point-in-time rules against a single reading. Returns all active flags. */
    public static List<ConditionFlag> evaluate(VitalReading r) {
        List<ConditionFlag> flags = new ArrayList<>();
        Instant ts = r.takenAt();

        evaluateTemperature(r.temperatureC(), ts, flags);
        evaluateHeartRate(r.heartRate(), ts, flags);
        evaluateBloodPressure(r.systolic(), r.diastolic(), ts, flags);
        evaluateSpO2(r.spo2(), ts, flags);
        evaluateRespiratoryRate(r.respiratoryRate(), ts, flags);

        return flags;
    }

    /** Trend / sudden-change rules over the last ~30 min of readings (oldest first). */
    public static List<ConditionFlag> evaluateTrend(List<VitalReading> recent) {
        List<ConditionFlag> flags = new ArrayList<>();
        if (recent == null || recent.size() < 2) return flags;

        VitalReading latest = recent.get(recent.size() - 1);
        Instant now = latest.takenAt();

        // Sudden tachycardia: HR rise > 30 bpm within 5 min
        baseline(recent, now, Thresholds.TREND_HR_WINDOW_MIN).ifPresent(b -> {
            int delta = latest.heartRate() - b.heartRate();
            if (delta > Thresholds.TREND_HR_DELTA) {
                flags.add(new ConditionFlag(
                        "Sudden Tachycardia Onset", Severity.WARNING, delta,
                        "HR rise > " + Thresholds.TREND_HR_DELTA + " bpm in "
                                + Thresholds.TREND_HR_WINDOW_MIN + " min",
                        "Heart rate rose by " + delta + " bpm in ≤"
                                + Thresholds.TREND_HR_WINDOW_MIN + " min",
                        now));
            }
        });

        // Acute desaturation: SpO₂ drop > 5% within 10 min
        baseline(recent, now, Thresholds.TREND_SPO2_WINDOW_MIN).ifPresent(b -> {
            int delta = b.spo2() - latest.spo2();
            if (delta > Thresholds.TREND_SPO2_DELTA) {
                flags.add(new ConditionFlag(
                        "Acute Desaturation", Severity.CRITICAL, delta,
                        "SpO₂ drop > " + Thresholds.TREND_SPO2_DELTA + "% in "
                                + Thresholds.TREND_SPO2_WINDOW_MIN + " min",
                        "SpO₂ fell by " + delta + "% in ≤"
                                + Thresholds.TREND_SPO2_WINDOW_MIN + " min",
                        now));
            }
        });

        // Rapid temperature rise: > 1.0°C within 30 min
        baseline(recent, now, Thresholds.TREND_TEMP_WINDOW_MIN).ifPresent(b -> {
            double delta = latest.temperatureC() - b.temperatureC();
            if (delta > Thresholds.TREND_TEMP_DELTA) {
                flags.add(new ConditionFlag(
                        "Rapid Temperature Rise", Severity.WARNING,
                        Math.round(delta * 10.0) / 10.0,
                        "Temp rise > " + Thresholds.TREND_TEMP_DELTA + "°C in "
                                + Thresholds.TREND_TEMP_WINDOW_MIN + " min",
                        String.format("Temperature rose by %.1f°C in ≤%d min",
                                delta, Thresholds.TREND_TEMP_WINDOW_MIN),
                        now));
            }
        });

        // Blood pressure crash: SBP drop > 40 mmHg within 10 min
        baseline(recent, now, Thresholds.TREND_SBP_WINDOW_MIN).ifPresent(b -> {
            int delta = b.systolic() - latest.systolic();
            if (delta > Thresholds.TREND_SBP_DELTA) {
                flags.add(new ConditionFlag(
                        "Blood Pressure Crash", Severity.CRITICAL, delta,
                        "SBP drop > " + Thresholds.TREND_SBP_DELTA + " mmHg in "
                                + Thresholds.TREND_SBP_WINDOW_MIN + " min",
                        "Systolic BP fell by " + delta + " mmHg in ≤"
                                + Thresholds.TREND_SBP_WINDOW_MIN + " min",
                        now));
            }
        });

        return flags;
    }

    /** SIRS-like composite: fires only when Fever + Tachycardia + Tachypnea all active. */
    public static List<ConditionFlag> compositeHeuristics(List<ConditionFlag> active) {
        boolean fever      = active.stream().anyMatch(f -> isFeverFlag(f.condition()));
        boolean tachy      = active.stream().anyMatch(f -> f.condition().equals("Tachycardia"));
        boolean tachypnea  = active.stream().anyMatch(f -> f.condition().equals("Tachypnea"));

        if (fever && tachy && tachypnea) {
            return List.of(new ConditionFlag(
                    "Possible SIRS Pattern", Severity.CRITICAL, 0,
                    "Fever + Tachycardia + Tachypnea",
                    "Systemic Inflammatory Response Syndrome pattern — clinical review recommended",
                    Instant.now()));
        }
        return List.of();
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private static void evaluateTemperature(double temp, Instant ts, List<ConditionFlag> out) {
        if (temp < Thresholds.TEMP_HYPOTHERMIA) {
            out.add(flag("Hypothermia", Severity.CRITICAL, temp,
                    "Temp < " + Thresholds.TEMP_HYPOTHERMIA + "°C",
                    "Critically low temperature (" + f1(temp) + "°C)", ts));
        } else if (temp > Thresholds.TEMP_HYPERPYREXIA) {
            out.add(flag("Hyperpyrexia", Severity.CRITICAL, temp,
                    "Temp > " + Thresholds.TEMP_HYPERPYREXIA + "°C",
                    "Extreme fever (" + f1(temp) + "°C) — organ damage risk", ts));
        } else if (temp >= Thresholds.TEMP_HIGH_FEVER_LOW) {
            out.add(flag("High Fever", Severity.CRITICAL, temp,
                    "Temp " + Thresholds.TEMP_HIGH_FEVER_LOW + "–" + Thresholds.TEMP_HIGH_FEVER_HIGH + "°C",
                    "High fever (" + f1(temp) + "°C)", ts));
        } else if (temp >= Thresholds.TEMP_FEVER_LOW) {
            out.add(flag("Fever", Severity.WARNING, temp,
                    "Temp " + Thresholds.TEMP_FEVER_LOW + "–" + Thresholds.TEMP_FEVER_HIGH + "°C",
                    "Fever (" + f1(temp) + "°C)", ts));
        } else if (temp >= Thresholds.TEMP_LOW_GRADE_LOW) {
            out.add(flag("Low-grade Fever", Severity.WATCH, temp,
                    "Temp " + Thresholds.TEMP_LOW_GRADE_LOW + "–" + Thresholds.TEMP_LOW_GRADE_HIGH + "°C",
                    "Low-grade fever (" + f1(temp) + "°C)", ts));
        }
    }

    private static void evaluateHeartRate(int hr, Instant ts, List<ConditionFlag> out) {
        if (hr < Thresholds.HR_BRADYCARDIA_WARNING) {
            out.add(flag("Bradycardia", Severity.WARNING, hr,
                    "HR < " + Thresholds.HR_BRADYCARDIA_WARNING + " bpm",
                    "Severe bradycardia (" + hr + " bpm)", ts));
        } else if (hr < Thresholds.HR_BRADYCARDIA) {
            out.add(flag("Bradycardia", Severity.WATCH, hr,
                    "HR < " + Thresholds.HR_BRADYCARDIA + " bpm",
                    "Bradycardia (" + hr + " bpm)", ts));
        } else if (hr > Thresholds.HR_TACHYCARDIA_CRITICAL) {
            out.add(flag("Tachycardia", Severity.CRITICAL, hr,
                    "HR > " + Thresholds.HR_TACHYCARDIA_CRITICAL + " bpm",
                    "Critical tachycardia (" + hr + " bpm)", ts));
        } else if (hr > Thresholds.HR_TACHYCARDIA_WARNING) {
            out.add(flag("Tachycardia", Severity.WARNING, hr,
                    "HR > " + Thresholds.HR_TACHYCARDIA_WARNING + " bpm",
                    "Tachycardia (" + hr + " bpm)", ts));
        } else if (hr > Thresholds.HR_TACHYCARDIA) {
            out.add(flag("Tachycardia", Severity.WATCH, hr,
                    "HR > " + Thresholds.HR_TACHYCARDIA + " bpm",
                    "Tachycardia (" + hr + " bpm)", ts));
        }
    }

    private static void evaluateBloodPressure(int sbp, int dbp, Instant ts, List<ConditionFlag> out) {
        if (sbp > Thresholds.SBP_HTN_CRISIS || dbp > Thresholds.DBP_HTN_CRISIS) {
            out.add(flag("Hypertensive Crisis", Severity.CRITICAL, sbp,
                    "SBP > " + Thresholds.SBP_HTN_CRISIS + " or DBP > " + Thresholds.DBP_HTN_CRISIS + " mmHg",
                    "Hypertensive crisis (" + sbp + "/" + dbp + " mmHg)", ts));
        } else if (sbp >= Thresholds.SBP_HTN2 || dbp >= Thresholds.DBP_HTN2) {
            out.add(flag("Hypertension Stage 2", Severity.WARNING, sbp,
                    "SBP ≥ " + Thresholds.SBP_HTN2 + " or DBP ≥ " + Thresholds.DBP_HTN2 + " mmHg",
                    "Stage 2 hypertension (" + sbp + "/" + dbp + " mmHg)", ts));
        } else if ((sbp >= Thresholds.SBP_HTN1_LOW && sbp <= Thresholds.SBP_HTN1_HIGH)
                || (dbp >= Thresholds.DBP_HTN1_LOW && dbp <= Thresholds.DBP_HTN1_HIGH)) {
            out.add(flag("Hypertension Stage 1", Severity.WATCH, sbp,
                    "SBP 130–139 or DBP 80–89 mmHg",
                    "Stage 1 hypertension (" + sbp + "/" + dbp + " mmHg)", ts));
        } else if (sbp < Thresholds.SBP_HYPOTENSION || dbp < Thresholds.DBP_HYPOTENSION) {
            out.add(flag("Hypotension", Severity.WARNING, sbp,
                    "SBP < " + Thresholds.SBP_HYPOTENSION + " or DBP < " + Thresholds.DBP_HYPOTENSION + " mmHg",
                    "Low blood pressure (" + sbp + "/" + dbp + " mmHg)", ts));
        }
    }

    private static void evaluateSpO2(int spo2, Instant ts, List<ConditionFlag> out) {
        if (spo2 <= Thresholds.SPO2_SEVERE) {
            out.add(flag("Hypoxemia (Severe)", Severity.CRITICAL, spo2,
                    "SpO₂ ≤ " + Thresholds.SPO2_SEVERE + "%",
                    "Severe hypoxemia (SpO₂ " + spo2 + "%)", ts));
        } else if (spo2 <= Thresholds.SPO2_MILD_HIGH) {
            out.add(flag("Hypoxemia (Mild)", Severity.WARNING, spo2,
                    "SpO₂ " + Thresholds.SPO2_MILD_LOW + "–" + Thresholds.SPO2_MILD_HIGH + "%",
                    "Mild hypoxemia (SpO₂ " + spo2 + "%)", ts));
        }
    }

    private static void evaluateRespiratoryRate(int rr, Instant ts, List<ConditionFlag> out) {
        if (rr < Thresholds.RR_BRADYPNEA) {
            out.add(flag("Bradypnea", Severity.WARNING, rr,
                    "RR < " + Thresholds.RR_BRADYPNEA + "/min",
                    "Slow respiratory rate (" + rr + "/min)", ts));
        } else if (rr > Thresholds.RR_TACHYPNEA_WARNING) {
            out.add(flag("Tachypnea", Severity.WARNING, rr,
                    "RR > " + Thresholds.RR_TACHYPNEA_WARNING + "/min",
                    "Rapid breathing (" + rr + "/min)", ts));
        } else if (rr > Thresholds.RR_TACHYPNEA) {
            out.add(flag("Tachypnea", Severity.WATCH, rr,
                    "RR > " + Thresholds.RR_TACHYPNEA + "/min",
                    "Elevated respiratory rate (" + rr + "/min)", ts));
        }
    }

    /**
     * Returns the last reading whose timestamp is at or before (now - windowMinutes).
     * This is the baseline against which we measure the trend.
     */
    private static Optional<VitalReading> baseline(List<VitalReading> readings,
                                                    Instant now, long windowMinutes) {
        Instant windowStart = now.minus(windowMinutes, ChronoUnit.MINUTES);
        VitalReading found = null;
        for (VitalReading r : readings) {
            if (!r.takenAt().isAfter(windowStart)) {
                found = r;
            } else {
                break; // readings are sorted oldest-first
            }
        }
        return Optional.ofNullable(found);
    }

    private static boolean isFeverFlag(String condition) {
        return condition.contains("Fever") || condition.equals("Hyperpyrexia");
    }

    private static ConditionFlag flag(String condition, Severity severity, double value,
                                      String threshold, String explanation, Instant ts) {
        return new ConditionFlag(condition, severity, value, threshold, explanation, ts);
    }

    private static String f1(double v) {
        return String.format("%.1f", v);
    }
}
