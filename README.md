# MediScope — Medical Vitals Dashboard

A pure-desktop JavaFX 21 application that plots patient vital signs, flags abnormal readings with a rule-based engine, and drives a live ICU-monitor simulation — all without a database, web server, or internet connection at runtime.

---

## Quick Start

**Prerequisites:** JDK 21+, Maven 3.8+

```bash
mvn javafx:run
```

The window opens immediately with five synthetic patients, four Chart.js charts, and at least one active condition flag.

---

## Rule Table

### Point-in-time rules

| Condition | Trigger | Severity |
|---|---|---|
| Hypothermia | Temp < 35.0 °C | Critical |
| Low-grade Fever | Temp 37.3–38.0 °C | Watch |
| Fever | Temp 38.1–39.0 °C | Warning |
| High Fever | Temp 39.1–41.0 °C | Critical |
| Hyperpyrexia | Temp > 41.0 °C | Critical |
| Bradycardia | HR < 60 bpm | Watch |
| Bradycardia | HR < 50 bpm | Warning |
| Tachycardia | HR > 100 bpm | Watch |
| Tachycardia | HR > 120 bpm | Warning |
| Tachycardia | HR > 150 bpm | Critical |
| Hypotension | SBP < 90 or DBP < 60 mmHg | Warning |
| Hypertension Stage 1 | SBP 130–139 or DBP 80–89 mmHg | Watch |
| Hypertension Stage 2 | SBP ≥ 140 or DBP ≥ 90 mmHg | Warning |
| Hypertensive Crisis | SBP > 180 or DBP > 120 mmHg | Critical |
| Hypoxemia (Mild) | SpO₂ 91–94 % | Warning |
| Hypoxemia (Severe) | SpO₂ ≤ 90 % | Critical |
| Bradypnea | RR < 12 /min | Warning |
| Tachypnea | RR > 20 /min | Watch |
| Tachypnea | RR > 30 /min | Warning |

### Trend-based rules (last ~30 min of readings)

| Condition | Trigger | Severity |
|---|---|---|
| Sudden Tachycardia Onset | HR rise > 30 bpm within 5 min | Warning |
| Acute Desaturation | SpO₂ drop > 5 % within 10 min | Critical |
| Rapid Temperature Rise | Temp rise > 1.0 °C within 30 min | Warning |
| Blood Pressure Crash | SBP drop > 40 mmHg within 10 min | Critical |

### Composite heuristic

| Condition | Trigger | Severity |
|---|---|---|
| Possible SIRS Pattern | Fever **and** Tachycardia **and** Tachypnea all active | Critical |

All thresholds are in a single file: `src/main/java/com/mediscope/rules/Thresholds.java`.

---

## Running Tests

```bash
mvn test
```

JUnit 5 + AssertJ cover every threshold boundary on both sides, each severity tier, trend-window edges, and the composite heuristic.

---

## Project Structure

```
src/main/java/com/mediscope/
├── app/       MediScopeApp.java          (JavaFX Application entry point)
├── model/     Patient, VitalReading, Severity, ConditionFlag
├── rules/     Thresholds, RuleEngine
└── ui/        MainController, ChartBridge, LiveSimulator,
               AlertCenter, DummyData, JsonBuilder

src/main/resources/
├── fxml/      Main.fxml
├── css/       mediscope.css
└── web/       dashboard.html, chart.min.js, dashboard.js
```

---

## Synthetic Patient Profiles

| # | Name | Profile |
|---|---|---|
| 1 | Alex Chen | Healthy baseline |
| 2 | Maria Gomez | Febrile episode (temp peaks ~39.4 °C with tachycardia) |
| 3 | Sam Patel | Chronic hypertension with stress spikes |
| 4 | Jordan Kim | Post-op hypoxemia (SpO₂ 89–93 %, tachypnea) |
| 5 | Taylor Reid | Mixed/edge (brief hypothermia, then recovery) |

72 hours of readings at 15-minute intervals (288 readings/patient) with Gaussian noise and a circadian rhythm component.

---

## Screenshots

_(Add screenshots here after first run — `mvn javafx:run`)_

---

## Optional Native Installer (jpackage)

After `mvn package`, run:

```bash
jpackage \
  --input target \
  --name MediScope \
  --main-jar mediscope-1.0-SNAPSHOT.jar \
  --main-class com.mediscope.app.MediScopeApp \
  --type dmg          # or exe / deb / rpm
```

Requires JDK 17+ and platform packaging tools (WiX on Windows, Xcode CLI on macOS).

---

## Dependencies

| Artifact | Version | Use |
|---|---|---|
| javafx-controls, fxml, web, media | 21.0.2 | UI framework |
| junit-jupiter | 5.10.2 | Tests |
| assertj-core | 3.25.3 | Test assertions |
| chart.min.js | 4.4.3 | Bundled locally (no CDN) |

No Spring, no Hibernate, no JDBC, no database.

---

*See [CLINICAL_DISCLAIMER.md](CLINICAL_DISCLAIMER.md) for important usage notes.*
