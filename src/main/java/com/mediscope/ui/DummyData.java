package com.mediscope.ui;

import com.mediscope.model.Patient;
import com.mediscope.model.VitalReading;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class DummyData {
    private DummyData() {}

    private static final int READINGS_PER_HOUR = 4;       // every 15 min
    private static final int HOURS = 72;
    private static final int TOTAL = HOURS * READINGS_PER_HOUR; // 288

    public static List<Patient> generate() {
        List<Patient> patients = new ArrayList<>();
        patients.add(healthyBaseline());
        patients.add(febrileEpisode());
        patients.add(hypertensive());
        patients.add(hypoxemic());
        patients.add(mixedEdge());
        return patients;
    }

    // P1 – Alex Chen: healthy baseline
    private static Patient healthyBaseline() {
        Patient p = new Patient(1, "Alex", "Chen", LocalDate.of(1985, 3, 14), "M");
        Random rng = new Random(1);
        Instant start = startTime();
        for (int i = 0; i < TOTAL; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            double circ = circadian(t);
            p.addReading(new VitalReading(t,
                    clamp(36.8 + circ * 0.2 + gauss(rng, 0.2), 35.5, 38.0),
                    clampI((int)(70 + circ * 3 + gauss(rng, 3)), 50, 100),
                    clampI((int)(118 + gauss(rng, 4)), 100, 135),
                    clampI((int)(76 + gauss(rng, 3)), 60, 88),
                    clampI((int)(98 + gauss(rng, 1)), 95, 100),
                    clampI((int)(15 + gauss(rng, 1)), 12, 20)));
        }
        return p;
    }

    // P2 – Maria Gomez: febrile episode peaking around hour 24–48
    private static Patient febrileEpisode() {
        Patient p = new Patient(2, "Maria", "Gomez", LocalDate.of(1972, 9, 22), "F");
        Random rng = new Random(2);
        Instant start = startTime();
        for (int i = 0; i < TOTAL; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            double hourF = i / (double) READINGS_PER_HOUR;
            double fever = feverProfile(hourF);
            p.addReading(new VitalReading(t,
                    clamp(37.0 + fever + gauss(rng, 0.15), 36.0, 40.5),
                    clampI((int)(72 + fever * 10 + gauss(rng, 4)), 55, 135),
                    clampI((int)(122 + fever * 6 + gauss(rng, 4)), 105, 148),
                    clampI((int)(78 + gauss(rng, 3)), 65, 92),
                    clampI((int)(97 - fever * 1.5 + gauss(rng, 1)), 91, 99),
                    clampI((int)(16 + fever * 4 + gauss(rng, 1)), 13, 30)));
        }
        return p;
    }

    // P3 – Sam Patel: chronic hypertension with occasional spikes
    private static Patient hypertensive() {
        Patient p = new Patient(3, "Sam", "Patel", LocalDate.of(1961, 6, 5), "M");
        Random rng = new Random(3);
        Instant start = startTime();
        for (int i = 0; i < TOTAL; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            double spike = (i > 160 && i < 190) ? 30 : 0; // stress spike ~hour 40–47
            p.addReading(new VitalReading(t,
                    clamp(36.9 + gauss(rng, 0.2), 36.0, 37.6),
                    clampI((int)(78 + gauss(rng, 4)), 60, 100),
                    clampI((int)(145 + spike + gauss(rng, 6)), 120, 195),
                    clampI((int)(92 + spike * 0.4 + gauss(rng, 4)), 70, 125),
                    clampI((int)(97 + gauss(rng, 1)), 94, 99),
                    clampI((int)(16 + gauss(rng, 1)), 12, 22)));
        }
        return p;
    }

    // P4 – Jordan Kim: post-op hypoxemic with tachypnea
    private static Patient hypoxemic() {
        Patient p = new Patient(4, "Jordan", "Kim", LocalDate.of(1990, 11, 30), "F");
        Random rng = new Random(4);
        Instant start = startTime();
        for (int i = 0; i < TOTAL; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            // gradually improving from bad to borderline
            double recovery = Math.min(i / (double) TOTAL, 1.0);
            p.addReading(new VitalReading(t,
                    clamp(37.3 + gauss(rng, 0.2), 36.8, 38.2),
                    clampI((int)(102 - recovery * 15 + gauss(rng, 4)), 75, 125),
                    clampI((int)(108 + gauss(rng, 5)), 88, 128),
                    clampI((int)(68 + gauss(rng, 3)), 55, 82),
                    clampI((int)(88 + recovery * 8 + gauss(rng, 1)), 85, 98),
                    clampI((int)(26 - recovery * 6 + gauss(rng, 1)), 16, 34)));
        }
        return p;
    }

    // P5 – Taylor Reid: brief hypothermia then recovery → mixed edge cases
    private static Patient mixedEdge() {
        Patient p = new Patient(5, "Taylor", "Reid", LocalDate.of(2000, 1, 17), "F");
        Random rng = new Random(5);
        Instant start = startTime();
        for (int i = 0; i < TOTAL; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            double hourF = i / (double) READINGS_PER_HOUR;
            double tempBase;
            if (hourF < 6) {
                // hypothermic phase
                tempBase = 34.2 + hourF * 0.2;
            } else if (hourF < 20) {
                // rewarming
                tempBase = 35.4 + (hourF - 6) * 0.12;
            } else {
                tempBase = 37.0 + gauss(rng, 0.1);
            }
            int spo2Base = (hourF > 30 && hourF < 50) ? 89 : 96;
            p.addReading(new VitalReading(t,
                    clamp(tempBase + gauss(rng, 0.2), 33.5, 39.0),
                    clampI((int)(55 + Math.min(hourF * 1.5, 30) + gauss(rng, 3)), 40, 105),
                    clampI((int)(105 + gauss(rng, 6)), 82, 130),
                    clampI((int)(68 + gauss(rng, 3)), 55, 85),
                    clampI((int)(spo2Base + gauss(rng, 1)), 84, 100),
                    clampI((int)(18 + gauss(rng, 2)), 10, 32)));
        }
        return p;
    }

    // ---- helpers ----

    private static Instant startTime() {
        return Instant.now().minus(HOURS, ChronoUnit.HOURS);
    }

    /** Circadian factor: -1 at 04:00, +1 at 16:00 */
    private static double circadian(Instant t) {
        ZonedDateTime zdt = t.atZone(ZoneId.systemDefault());
        double h = zdt.getHour() + zdt.getMinute() / 60.0;
        return -Math.cos(2 * Math.PI * (h - 4.0) / 24.0);
    }

    /** Fever profile: 0 at start, peaks at ~2.4 around hour 36, then resolves. */
    private static double feverProfile(double hour) {
        if (hour < 12) return 0;
        if (hour < 36) return Math.min((hour - 12) / 10.0, 2.4);
        if (hour < 60) return Math.max(2.4 - (hour - 36) / 10.0, 0);
        return 0;
    }

    private static double gauss(Random rng, double sigma) {
        return rng.nextGaussian() * sigma;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int clampI(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
