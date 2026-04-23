package com.mediscope.ui;

import com.mediscope.model.Patient;
import com.mediscope.model.VitalReading;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import java.time.Instant;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Drives Live Mode: generates a new VitalReading every 3 seconds using a
 * JavaFX Timeline (always on the FX thread — no extra threads needed).
 *
 * Occasionally injects scripted abnormal excursions to keep the demo interesting.
 */
public final class LiveSimulator {

    private static final double TICK_SECONDS = 3.0;

    private final Consumer<VitalReading> onTick;
    private final Random rng = new Random();
    private Timeline timeline;
    private Patient patient;

    // Excursion state
    private int spo2DropTicks = 0;    // how many more ticks to keep dropping SpO2
    private int hrSurgeTicks  = 0;    // how many more ticks to keep raising HR
    private int excursionCooldown = 0; // ticks before next excursion is allowed

    public LiveSimulator(Consumer<VitalReading> onTick) {
        this.onTick = onTick;
    }

    public void start(Patient patient) {
        stop();
        this.patient = patient;
        spo2DropTicks = 0;
        hrSurgeTicks  = 0;
        excursionCooldown = 20;
        timeline = new Timeline(new KeyFrame(Duration.seconds(TICK_SECONDS), e -> tick()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    public void stop() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
    }

    public boolean isRunning() {
        return timeline != null;
    }

    // -----------------------------------------------------------------

    private void tick() {
        if (patient == null) return;
        VitalReading prev = patient.latestReading();
        if (prev == null) return;

        excursionCooldown = Math.max(0, excursionCooldown - 1);

        // Randomly trigger an excursion event
        if (excursionCooldown == 0 && rng.nextDouble() < 0.04) {
            int choice = rng.nextInt(2);
            if (choice == 0) spo2DropTicks = 12;
            else             hrSurgeTicks  = 8;
            excursionCooldown = 60;
        }

        double tempC  = drift(prev.temperatureC(), 0.05, 35.0, 42.0);
        int    hr     = driftI(prev.heartRate(),    2,    30,  180);
        int    sbp    = driftI(prev.systolic(),     3,    70,  220);
        int    dbp    = driftI(prev.diastolic(),    2,    40,  130);
        int    spo2   = driftI(prev.spo2(),         1,    80,  100);
        int    rr     = driftI(prev.respiratoryRate(), 1, 8,    45);

        // Apply excursion modifiers
        if (spo2DropTicks > 0) {
            spo2   = Math.max(80, spo2 - 1);
            spo2DropTicks--;
        }
        if (hrSurgeTicks > 0) {
            hr     = Math.min(180, hr + 4);
            hrSurgeTicks--;
        }

        VitalReading next = new VitalReading(Instant.now(), tempC, hr, sbp, dbp, spo2, rr);
        patient.addReading(next);
        onTick.accept(next);
    }

    private double drift(double val, double sigma, double min, double max) {
        double next = val + rng.nextGaussian() * sigma;
        return Math.max(min, Math.min(max, next));
    }

    private int driftI(int val, int sigma, int min, int max) {
        int next = val + (int) Math.round(rng.nextGaussian() * sigma);
        return Math.max(min, Math.min(max, next));
    }
}
