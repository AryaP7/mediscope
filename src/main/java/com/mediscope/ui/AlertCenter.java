package com.mediscope.ui;

import com.mediscope.model.ConditionFlag;
import com.mediscope.model.Severity;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

import javax.sound.sampled.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages the top-of-window alert strip and audio cue.
 *
 * Call update() after every flag re-evaluation. AlertCenter tracks the set of
 * active Critical flags; when a new Critical first appears it flashes the strip
 * and plays a synthesised beep once. The strip stays steady red while any
 * Critical remains; it clears when all Criticals resolve.
 */
public final class AlertCenter {

    private final HBox   strip;
    private final Label  label;
    private final Set<String> knownCriticals = new HashSet<>();
    private Timeline flashTimeline;
    private final AtomicBoolean audioPlaying = new AtomicBoolean(false);

    public AlertCenter(HBox strip, Label label) {
        this.strip = strip;
        this.label = label;
    }

    public void update(String patientName, List<ConditionFlag> flags) {
        Set<String> currentCriticals = new HashSet<>();
        for (ConditionFlag f : flags) {
            if (f.severity() == Severity.CRITICAL) {
                currentCriticals.add(f.condition());
            }
        }

        // Detect newly-appeared criticals
        Set<String> newOnes = new HashSet<>(currentCriticals);
        newOnes.removeAll(knownCriticals);
        knownCriticals.clear();
        knownCriticals.addAll(currentCriticals);

        if (currentCriticals.isEmpty()) {
            hideStrip();
        } else {
            String names = String.join(", ", currentCriticals);
            label.setText("CRITICAL — " + patientName + ": " + names);
            showStrip();
            if (!newOnes.isEmpty()) {
                flash();
                playAlert();
            }
        }
    }

    public void clear() {
        knownCriticals.clear();
        hideStrip();
    }

    // -------------------------------------------------------------------------

    private void showStrip() {
        strip.setVisible(true);
        strip.setManaged(true);
        strip.setStyle("-fx-background-color: #c0392b;");
    }

    private void hideStrip() {
        if (flashTimeline != null) flashTimeline.stop();
        strip.setVisible(false);
        strip.setManaged(false);
    }

    private void flash() {
        if (flashTimeline != null) flashTimeline.stop();
        final boolean[] bright = {true};
        flashTimeline = new Timeline(new KeyFrame(Duration.millis(250), e -> {
            strip.setStyle(bright[0]
                    ? "-fx-background-color: #e74c3c;"
                    : "-fx-background-color: #7b241c;");
            bright[0] = !bright[0];
        }));
        flashTimeline.setCycleCount(10);
        flashTimeline.setOnFinished(e -> strip.setStyle("-fx-background-color: #c0392b;"));
        flashTimeline.play();
    }

    private void playAlert() {
        if (audioPlaying.getAndSet(true)) return;
        Thread t = new Thread(() -> {
            try {
                byte[] buf = synthesiseBeep(880, 0.25f, 44100);
                AudioFormat fmt = new AudioFormat(44100, 16, 1, true, false);
                DataLine.Info info = new DataLine.Info(Clip.class, fmt);
                if (AudioSystem.isLineSupported(info)) {
                    Clip clip = (Clip) AudioSystem.getLine(info);
                    clip.open(fmt, buf, 0, buf.length);
                    clip.start();
                    // wait for playback then release
                    clip.drain();
                    clip.close();
                }
            } catch (Exception ignored) {
                // Audio unavailable — silent fallback
            } finally {
                audioPlaying.set(false);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** Generate a sine-wave beep at the given frequency and duration. */
    private static byte[] synthesiseBeep(double freqHz, float durationSec, int sampleRate) {
        int frames = (int) (sampleRate * durationSec);
        byte[] buf = new byte[frames * 2];
        for (int i = 0; i < frames; i++) {
            double env = (i < frames / 10) ? i / (frames / 10.0)
                       : (i > frames * 9 / 10) ? (frames - i) / (frames / 10.0)
                       : 1.0;
            double sample = Math.sin(2 * Math.PI * freqHz * i / sampleRate) * env * 0.6;
            short s = (short) (sample * Short.MAX_VALUE);
            buf[i * 2]     = (byte) (s & 0xFF);
            buf[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
        }
        return buf;
    }
}
