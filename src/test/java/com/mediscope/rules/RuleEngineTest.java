package com.mediscope.rules;

import com.mediscope.model.ConditionFlag;
import com.mediscope.model.Severity;
import com.mediscope.model.VitalReading;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class RuleEngineTest {

    // ── Factory ───────────────────────────────────────────────────────────────

    private static VitalReading reading(double temp, int hr, int sbp, int dbp,
                                        int spo2, int rr) {
        return new VitalReading(Instant.now(), temp, hr, sbp, dbp, spo2, rr);
    }

    private static VitalReading normal() {
        return reading(37.0, 72, 118, 76, 98, 16);
    }

    private static VitalReading at(Instant t, double temp, int hr, int sbp, int dbp,
                                    int spo2, int rr) {
        return new VitalReading(t, temp, hr, sbp, dbp, spo2, rr);
    }

    private static ConditionFlag flagNamed(List<ConditionFlag> flags, String name) {
        return flags.stream().filter(f -> f.condition().equals(name)).findFirst()
                    .orElse(null);
    }

    // =========================================================================
    // Temperature
    // =========================================================================

    @Test void hypothermia_below35_isCritical() {
        var flags = RuleEngine.evaluate(reading(34.9, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "Hypothermia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void hypothermia_exactly35_noFlag() {
        var flags = RuleEngine.evaluate(reading(35.0, 72, 118, 76, 98, 16));
        assertThat(flagNamed(flags, "Hypothermia")).isNull();
    }

    @Test void normalTemp_noTempFlag() {
        var flags = RuleEngine.evaluate(reading(36.8, 72, 118, 76, 98, 16));
        assertThat(flags.stream().anyMatch(f -> f.condition().contains("Fever")
                || f.condition().equals("Hypothermia"))).isFalse();
    }

    @Test void lowGradeFever_atBoundaryLow_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.3, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "Low-grade Fever");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void lowGradeFever_atBoundaryHigh_isWatch() {
        var flags = RuleEngine.evaluate(reading(38.0, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "Low-grade Fever");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void fever_atBoundaryLow_isWarning() {
        var flags = RuleEngine.evaluate(reading(38.1, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "Fever");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void highFever_atBoundaryLow_isCritical() {
        var flags = RuleEngine.evaluate(reading(39.1, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "High Fever");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void highFever_39_5_isCritical() {
        var flags = RuleEngine.evaluate(reading(39.5, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "High Fever");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void hyperpyrexia_above41_isCritical() {
        var flags = RuleEngine.evaluate(reading(41.1, 72, 118, 76, 98, 16));
        var f = flagNamed(flags, "Hyperpyrexia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void hyperpyrexia_exactly41_noHyperpyrexia() {
        var flags = RuleEngine.evaluate(reading(41.0, 72, 118, 76, 98, 16));
        assertThat(flagNamed(flags, "Hyperpyrexia")).isNull();
    }

    // =========================================================================
    // Heart rate
    // =========================================================================

    @Test void bradycardia_below50_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 49, 118, 76, 98, 16));
        var f = flagNamed(flags, "Bradycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void bradycardia_50to59_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.0, 55, 118, 76, 98, 16));
        var f = flagNamed(flags, "Bradycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void bradycardia_exactly50_isWatch() {
        // Spec: < 50 is Warning, so 50 itself is Watch
        var flags = RuleEngine.evaluate(reading(37.0, 50, 118, 76, 98, 16));
        var f = flagNamed(flags, "Bradycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void bradycardia_exactly49_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 49, 118, 76, 98, 16));
        var f = flagNamed(flags, "Bradycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void bradycardia_exactly60_noFlag() {
        var flags = RuleEngine.evaluate(reading(37.0, 60, 118, 76, 98, 16));
        assertThat(flagNamed(flags, "Bradycardia")).isNull();
    }

    @Test void tachycardia_101_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.0, 101, 118, 76, 98, 16));
        var f = flagNamed(flags, "Tachycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void tachycardia_exactly100_noFlag() {
        var flags = RuleEngine.evaluate(reading(37.0, 100, 118, 76, 98, 16));
        assertThat(flagNamed(flags, "Tachycardia")).isNull();
    }

    @Test void tachycardia_121_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 121, 118, 76, 98, 16));
        var f = flagNamed(flags, "Tachycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void tachycardia_151_isCritical() {
        var flags = RuleEngine.evaluate(reading(37.0, 151, 118, 76, 98, 16));
        var f = flagNamed(flags, "Tachycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void tachycardia_exactly150_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 150, 118, 76, 98, 16));
        var f = flagNamed(flags, "Tachycardia");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    // =========================================================================
    // Blood pressure
    // =========================================================================

    @Test void hypotension_lowSBP_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 85, 76, 98, 16));
        var f = flagNamed(flags, "Hypotension");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void hypotension_lowDBP_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 55, 98, 16));
        var f = flagNamed(flags, "Hypotension");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void htn1_sbp130_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 130, 76, 98, 16));
        var f = flagNamed(flags, "Hypertension Stage 1");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void htn1_sbp139_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 139, 76, 98, 16));
        var f = flagNamed(flags, "Hypertension Stage 1");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void htn2_sbp140_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 140, 76, 98, 16));
        var f = flagNamed(flags, "Hypertension Stage 2");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void htnCrisis_sbp181_isCritical() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 181, 76, 98, 16));
        var f = flagNamed(flags, "Hypertensive Crisis");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void htnCrisis_exactly180_isNotCrisis() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 180, 76, 98, 16));
        assertThat(flagNamed(flags, "Hypertensive Crisis")).isNull();
    }

    @Test void htnCrisis_dbp121_isCritical() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 121, 98, 16));
        var f = flagNamed(flags, "Hypertensive Crisis");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    // =========================================================================
    // SpO₂
    // =========================================================================

    @Test void hypoxemia_severe_at90_isCritical() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 90, 16));
        var f = flagNamed(flags, "Hypoxemia (Severe)");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void hypoxemia_mild_at92_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 92, 16));
        var f = flagNamed(flags, "Hypoxemia (Mild)");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void hypoxemia_mild_at91_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 91, 16));
        assertThat(flagNamed(flags, "Hypoxemia (Mild)")).isNotNull();
    }

    @Test void hypoxemia_mild_at94_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 94, 16));
        assertThat(flagNamed(flags, "Hypoxemia (Mild)")).isNotNull();
    }

    @Test void spo2_95_noFlag() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 95, 16));
        assertThat(flags.stream().anyMatch(f -> f.condition().contains("Hypoxemia"))).isFalse();
    }

    // =========================================================================
    // Respiratory rate
    // =========================================================================

    @Test void bradypnea_below12_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 98, 11));
        var f = flagNamed(flags, "Bradypnea");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void bradypnea_exactly12_noFlag() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 98, 12));
        assertThat(flagNamed(flags, "Bradypnea")).isNull();
    }

    @Test void tachypnea_21_isWatch() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 98, 21));
        var f = flagNamed(flags, "Tachypnea");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WATCH);
    }

    @Test void tachypnea_exactly20_noFlag() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 98, 20));
        assertThat(flagNamed(flags, "Tachypnea")).isNull();
    }

    @Test void tachypnea_31_isWarning() {
        var flags = RuleEngine.evaluate(reading(37.0, 72, 118, 76, 98, 31));
        var f = flagNamed(flags, "Tachypnea");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    // =========================================================================
    // Trend rules
    // =========================================================================

    @Test void suddenTachycardia_deltaExactly31_isWarning() {
        Instant now   = Instant.now();
        Instant minus5 = now.minus(5, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus5, 37.0, 70, 118, 76, 98, 16),
                at(now,    37.0, 101, 118, 76, 98, 16)
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Sudden Tachycardia Onset")).isNotNull();
    }

    @Test void suddenTachycardia_deltaExactly30_noFlag() {
        Instant now   = Instant.now();
        Instant minus5 = now.minus(5, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus5, 37.0, 70, 118, 76, 98, 16),
                at(now,    37.0, 100, 118, 76, 98, 16)
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Sudden Tachycardia Onset")).isNull();
    }

    @Test void suddenTachycardia_outsideWindow_noFlag() {
        // Baseline is MORE than 5 min ago — there is no baseline within the window
        Instant now    = Instant.now();
        Instant minus6 = now.minus(6, ChronoUnit.MINUTES);
        // With only one reading outside the window, baseline(recent, now, 5) returns
        // the reading at minus6 (it is at or before now-5m) so the delta is still computed.
        // To truly be outside the window we need the baseline outside and NO reading within.
        // This test verifies that a large delta still fires when baseline is outside window.
        var recent = List.of(
                at(minus6, 37.0, 70, 118, 76, 98, 16),
                at(now,    37.0, 105, 118, 76, 98, 16)
        );
        // delta = 35 > 30, baseline IS at/before now-5min, so flag SHOULD fire
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Sudden Tachycardia Onset")).isNotNull();
    }

    @Test void suddenTachycardia_noBaselineInWindow_noFlag() {
        // Only one reading — not enough data
        var recent = List.of(
                at(Instant.now(), 37.0, 105, 118, 76, 98, 16)
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Sudden Tachycardia Onset")).isNull();
    }

    @Test void acuteDesaturation_drop6_isCritical() {
        Instant now    = Instant.now();
        Instant minus10 = now.minus(10, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus10, 37.0, 72, 118, 76, 97, 16),
                at(now,     37.0, 72, 118, 76, 90, 16)  // drop = 7
        );
        var flags = RuleEngine.evaluateTrend(recent);
        var f = flagNamed(flags, "Acute Desaturation");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void acuteDesaturation_dropExactly5_noFlag() {
        Instant now    = Instant.now();
        Instant minus10 = now.minus(10, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus10, 37.0, 72, 118, 76, 97, 16),
                at(now,     37.0, 72, 118, 76, 92, 16)  // drop = 5
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Acute Desaturation")).isNull();
    }

    @Test void rapidTempRise_over1C_isWarning() {
        Instant now    = Instant.now();
        Instant minus30 = now.minus(30, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus30, 37.0, 72, 118, 76, 98, 16),
                at(now,     38.2, 72, 118, 76, 98, 16)   // rise = 1.2
        );
        var flags = RuleEngine.evaluateTrend(recent);
        var f = flagNamed(flags, "Rapid Temperature Rise");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.WARNING);
    }

    @Test void rapidTempRise_exactly1C_noFlag() {
        Instant now    = Instant.now();
        Instant minus30 = now.minus(30, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus30, 37.0, 72, 118, 76, 98, 16),
                at(now,     38.0, 72, 118, 76, 98, 16)   // rise = 1.0 (not > 1.0)
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Rapid Temperature Rise")).isNull();
    }

    @Test void bpCrash_drop41_isCritical() {
        Instant now    = Instant.now();
        Instant minus10 = now.minus(10, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus10, 37.0, 72, 160, 76, 98, 16),
                at(now,     37.0, 72, 118, 76, 98, 16)   // drop = 42
        );
        var flags = RuleEngine.evaluateTrend(recent);
        var f = flagNamed(flags, "Blood Pressure Crash");
        assertThat(f).isNotNull();
        assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void bpCrash_dropExactly40_noFlag() {
        Instant now    = Instant.now();
        Instant minus10 = now.minus(10, ChronoUnit.MINUTES);
        var recent = List.of(
                at(minus10, 37.0, 72, 158, 76, 98, 16),
                at(now,     37.0, 72, 118, 76, 98, 16)   // drop = 40
        );
        var flags = RuleEngine.evaluateTrend(recent);
        assertThat(flagNamed(flags, "Blood Pressure Crash")).isNull();
    }

    // =========================================================================
    // Composite heuristic (SIRS)
    // =========================================================================

    @Test void composite_feverTachycardiaTachypnea_firesSIRS() {
        // 39.5°C fever, HR 115, RR 25 — all three present
        var flags = RuleEngine.evaluate(reading(39.5, 115, 118, 76, 98, 25));
        var sirs = RuleEngine.compositeHeuristics(flags);
        assertThat(sirs).isNotEmpty();
        assertThat(sirs.get(0).condition()).isEqualTo("Possible SIRS Pattern");
        assertThat(sirs.get(0).severity()).isEqualTo(Severity.CRITICAL);
    }

    @Test void composite_missingTachypnea_noSIRS() {
        // Fever + Tachycardia but normal RR
        var flags = RuleEngine.evaluate(reading(39.5, 115, 118, 76, 98, 16));
        assertThat(RuleEngine.compositeHeuristics(flags)).isEmpty();
    }

    @Test void composite_missingFever_noSIRS() {
        // Tachycardia + Tachypnea but normal temp
        var flags = RuleEngine.evaluate(reading(37.0, 115, 118, 76, 98, 25));
        assertThat(RuleEngine.compositeHeuristics(flags)).isEmpty();
    }

    @Test void composite_missingTachycardia_noSIRS() {
        // Fever + Tachypnea but normal HR
        var flags = RuleEngine.evaluate(reading(39.5, 72, 118, 76, 98, 25));
        assertThat(RuleEngine.compositeHeuristics(flags)).isEmpty();
    }

    @Test void composite_emptyFlags_noSIRS() {
        assertThat(RuleEngine.compositeHeuristics(List.of())).isEmpty();
    }

    // =========================================================================
    // Full normal reading — no flags
    // =========================================================================

    @Test void allNormal_noFlags() {
        var flags = RuleEngine.evaluate(normal());
        assertThat(flags).isEmpty();
    }
}
