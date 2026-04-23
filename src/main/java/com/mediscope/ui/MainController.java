package com.mediscope.ui;

import com.mediscope.model.ConditionFlag;
import com.mediscope.model.Patient;
import com.mediscope.model.Severity;
import com.mediscope.model.VitalReading;
import com.mediscope.rules.RuleEngine;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.FontWeight;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.concurrent.Worker;
import javafx.scene.text.Font;
import netscape.javascript.JSObject;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MainController {

    // --- FXML bindings ---
    @FXML private ListView<Patient>         patientList;
    @FXML private WebView                   chartView;
    @FXML private TableView<ConditionFlag>  flagsTable;
    @FXML private HBox                      chipRow;
    @FXML private Label                     patientHeader;
    @FXML private ChoiceBox<String>         timeRangeBox;
    @FXML private ToggleButton              liveToggle;
    @FXML private HBox                      alertStrip;
    @FXML private Label                     alertLabel;
    @FXML private HBox                      sirsBanner;
    @FXML private Button                    simulateBtn;
    @FXML private TableColumn<ConditionFlag, String> colSeverity;
    @FXML private TableColumn<ConditionFlag, String> colCondition;
    @FXML private TableColumn<ConditionFlag, String> colValue;
    @FXML private TableColumn<ConditionFlag, String> colThreshold;
    @FXML private TableColumn<ConditionFlag, String> colExplanation;
    @FXML private TableColumn<ConditionFlag, String> colTime;

    // --- State ---
    private WebEngine       webEngine;
    private Patient         selectedPatient;
    private AlertCenter     alertCenter;
    private LiveSimulator   simulator;
    private boolean         webReady = false;
    private Runnable        pendingRender;
    private final ChartBridge bridge = new ChartBridge();

    private static final String[] TIME_LABELS  = {"6h", "24h", "72h"};
    private static final int[]    TIME_HOURS   = {6, 24, 72};

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.systemDefault());

    // -------------------------------------------------------------------------

    @FXML
    public void initialize() {
        List<Patient> patients = DummyData.generate();

        setupPatientList(patients);
        setupTimeRangeBox();
        setupFlagsTable();
        setupWebView();

        alertCenter = new AlertCenter(alertStrip, alertLabel);
        simulator   = new LiveSimulator(reading -> refreshAll());

        // Select first patient on startup
        if (!patients.isEmpty()) {
            patientList.getSelectionModel().select(0);
        }
    }

    // ---- Patient list -------------------------------------------------------

    private void setupPatientList(List<Patient> patients) {
        patientList.setItems(FXCollections.observableArrayList(patients));
        patientList.setCellFactory(lv -> new PatientCell());
        patientList.getSelectionModel().selectedItemProperty()
                .addListener(this::onPatientSelected);
    }

    private void onPatientSelected(ObservableValue<? extends Patient> obs,
                                   Patient old, Patient selected) {
        if (selected == null) return;

        if (simulator.isRunning()) {
            simulator.start(selected); // switch to new patient
        }
        if (old != null) alertCenter.clear();

        selectedPatient = selected;
        refreshAll();
    }

    // ---- Time range ---------------------------------------------------------

    private void setupTimeRangeBox() {
        timeRangeBox.setItems(FXCollections.observableArrayList(TIME_LABELS));
        timeRangeBox.getSelectionModel().select(1); // default 24h
        timeRangeBox.getSelectionModel().selectedIndexProperty()
                .addListener((obs, old, idx) -> renderCharts());
    }

    private int selectedHours() {
        int idx = timeRangeBox.getSelectionModel().getSelectedIndex();
        return (idx >= 0 && idx < TIME_HOURS.length) ? TIME_HOURS[idx] : 24;
    }

    // ---- Flags table --------------------------------------------------------

    private void setupFlagsTable() {
        colSeverity   .setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> cd.getValue().severity().label()));
        colCondition  .setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> cd.getValue().condition()));
        colValue      .setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> formatValue(cd.getValue())));
        colThreshold  .setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> cd.getValue().thresholdDescription()));
        colExplanation.setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> cd.getValue().explanation()));
        colTime       .setCellValueFactory(cd -> javafx.beans.binding.Bindings.createStringBinding(
                () -> TIME_FMT.format(cd.getValue().timestamp())));

        flagsTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(ConditionFlag flag, boolean empty) {
                super.updateItem(flag, empty);
                if (empty || flag == null) {
                    setStyle("");
                } else {
                    setStyle("-fx-background-color: " + severityRowColor(flag.severity()) + ";");
                }
            }
        });

        // Severity column coloured text
        colSeverity.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); return; }
                setText(item);
                ConditionFlag flag = getTableRow().getItem();
                if (flag != null) {
                    setStyle("-fx-text-fill: " + flag.severity().cssColor()
                            + "; -fx-font-weight: bold;");
                }
            }
        });
    }

    private String formatValue(ConditionFlag f) {
        double v = f.triggeringValue();
        String cond = f.condition();
        if (cond.contains("Temp") || cond.contains("Fever") || cond.contains("Hypo") && cond.contains("thermia")
                || cond.contains("Rapid Temp") || cond.equals("Hypothermia") || cond.equals("Hyperpyrexia")) {
            return String.format("%.1f", v);
        }
        return String.valueOf((int) v);
    }

    private String severityRowColor(Severity s) {
        return switch (s) {
            case CRITICAL -> "rgba(231,76,60,0.18)";
            case WARNING  -> "rgba(230,126,34,0.18)";
            case WATCH    -> "rgba(241,196,15,0.12)";
            case NORMAL   -> "transparent";
        };
    }

    // ---- WebView ------------------------------------------------------------

    private void setupWebView() {
        webEngine = chartView.getEngine();
        webEngine.setJavaScriptEnabled(true);
        webEngine.getLoadWorker().stateProperty().addListener((obs, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                // Expose the Java bridge object to JavaScript
                JSObject win = (JSObject) webEngine.executeScript("window");
                bridge.setWindow(win);
                webReady = true;
                if (pendingRender != null) {
                    pendingRender.run();
                    pendingRender = null;
                }
            }
        });
        String url = getClass().getResource("/web/dashboard.html").toExternalForm();
        webEngine.load(url);
    }

    private void renderCharts() {
        if (selectedPatient == null) return;
        if (!webReady) {
            pendingRender = this::renderCharts;
            return;
        }
        List<VitalReading> data = selectedPatient.readingsIn(selectedHours());
        String json = JsonBuilder.toJson(data);
        webEngine.executeScript("renderAll(" + json + ")");
    }

    // ---- Status chips -------------------------------------------------------

    private void updateChips(VitalReading latest, List<ConditionFlag> flags) {
        chipRow.getChildren().clear();
        if (latest == null) return;

        chipRow.getChildren().addAll(
            chip("Temp",  String.format("%.1f°C", latest.temperatureC()),
                    worstFor(flags, "temp")),
            chip("HR",    latest.heartRate() + " bpm",
                    worstFor(flags, "hr")),
            chip("BP",    latest.systolic() + "/" + latest.diastolic() + " mmHg",
                    worstFor(flags, "bp")),
            chip("SpO₂",  latest.spo2() + "%",
                    worstFor(flags, "spo2")),
            chip("RR",    latest.respiratoryRate() + "/min",
                    worstFor(flags, "rr"))
        );
    }

    private Label chip(String title, String value, Severity severity) {
        Label l = new Label(title + ": " + value);
        l.setPadding(new Insets(4, 10, 4, 10));
        l.setStyle("-fx-background-radius: 12; -fx-text-fill: #111;"
                + "-fx-background-color: " + severity.cssColor() + ";"
                + "-fx-font-weight: bold;");
        return l;
    }

    private Severity worstFor(List<ConditionFlag> flags, String vital) {
        return flags.stream()
                .filter(f -> matchesVital(f.condition(), vital))
                .map(ConditionFlag::severity)
                .max(Comparator.comparingInt(Severity::ordinal))
                .orElse(Severity.NORMAL);
    }

    private boolean matchesVital(String condition, String vital) {
        return switch (vital) {
            case "temp"  -> condition.contains("Fever") || condition.contains("Hypothermia")
                         || condition.contains("Hyperpyrexia") || condition.contains("Temperature");
            case "hr"    -> condition.contains("Bradycardia") || condition.contains("Tachycardia");
            case "bp"    -> condition.contains("Hypertension") || condition.contains("Hypotension")
                         || condition.contains("Pressure");
            case "spo2"  -> condition.contains("Hypoxemia") || condition.contains("Desaturation");
            case "rr"    -> condition.contains("Bradypnea") || condition.contains("Tachypnea");
            default      -> false;
        };
    }

    // ---- Full refresh -------------------------------------------------------

    private void refreshAll() {
        if (selectedPatient == null) return;

        VitalReading latest = selectedPatient.latestReading();
        if (latest == null) return;

        List<ConditionFlag> ptFlags = RuleEngine.evaluate(latest);
        List<ConditionFlag> trendFlags = RuleEngine.evaluateTrend(
                selectedPatient.recentReadings(35));
        List<ConditionFlag> all = new ArrayList<>(ptFlags);
        all.addAll(trendFlags);

        List<ConditionFlag> composite = RuleEngine.compositeHeuristics(all);
        all.addAll(composite);

        // Sort: Critical first, then by timestamp desc
        all.sort(Comparator
                .comparingInt((ConditionFlag f) -> f.severity().ordinal()).reversed()
                .thenComparing((a, b) -> b.timestamp().compareTo(a.timestamp())));

        flagsTable.setItems(FXCollections.observableArrayList(all));
        updateChips(latest, all);
        updateSirsBanner(!composite.isEmpty());
        alertCenter.update(selectedPatient.displayName(), all);
        patientList.refresh(); // repaint severity dots
        renderCharts();
    }

    private void updateSirsBanner(boolean visible) {
        sirsBanner.setVisible(visible);
        sirsBanner.setManaged(visible);
    }

    // ---- Actions ------------------------------------------------------------

    @FXML
    private void onSimulateReading() {
        if (selectedPatient == null) return;
        VitalReading ref = selectedPatient.latestReading();
        double initTemp = ref != null ? ref.temperatureC()    : 37.0;
        int    initHR   = ref != null ? ref.heartRate()       : 72;
        int    initSBP  = ref != null ? ref.systolic()        : 120;
        int    initDBP  = ref != null ? ref.diastolic()       : 80;
        int    initSpO2 = ref != null ? ref.spo2()            : 98;
        int    initRR   = ref != null ? ref.respiratoryRate() : 16;

        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Simulate Reading — " + selectedPatient.displayName());
        dlg.setHeaderText("Enter new vital values:");
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dlg.getDialogPane().getStylesheets().addAll(
                patientList.getScene().getStylesheets());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        Spinner<Double> spTemp = dblSpinner(34.0, 43.0, initTemp, 0.1);
        Spinner<Integer> spHR  = intSpinner(20, 220, initHR);
        Spinner<Integer> spSBP = intSpinner(50, 250, initSBP);
        Spinner<Integer> spDBP = intSpinner(30, 150, initDBP);
        Spinner<Integer> spSp  = intSpinner(70, 100, initSpO2);
        Spinner<Integer> spRR  = intSpinner(4, 60, initRR);

        grid.addRow(0, new Label("Temperature (°C):"),     spTemp);
        grid.addRow(1, new Label("Heart Rate (bpm):"),     spHR);
        grid.addRow(2, new Label("Systolic BP (mmHg):"),   spSBP);
        grid.addRow(3, new Label("Diastolic BP (mmHg):"),  spDBP);
        grid.addRow(4, new Label("SpO₂ (%):"),             spSp);
        grid.addRow(5, new Label("Resp. Rate (/min):"),    spRR);

        dlg.getDialogPane().setContent(grid);

        dlg.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                VitalReading r = new VitalReading(
                        Instant.now(),
                        spTemp.getValue(),
                        spHR.getValue(),
                        spSBP.getValue(),
                        spDBP.getValue(),
                        spSp.getValue(),
                        spRR.getValue());
                selectedPatient.addReading(r);
                refreshAll();
            }
        });
    }

    @FXML
    private void onLiveToggle() {
        if (liveToggle.isSelected()) {
            if (selectedPatient == null) {
                liveToggle.setSelected(false);
                return;
            }
            liveToggle.setText("Stop Live");
            simulator.start(selectedPatient);
        } else {
            liveToggle.setText("Live Mode");
            simulator.stop();
        }
    }

    // ---- Helpers ------------------------------------------------------------

    private Spinner<Double> dblSpinner(double min, double max, double init, double step) {
        Spinner<Double> s = new Spinner<>(min, max, init, step);
        s.setEditable(true);
        s.setPrefWidth(110);
        return s;
    }

    private Spinner<Integer> intSpinner(int min, int max, int init) {
        Spinner<Integer> s = new Spinner<>(min, max, init);
        s.setEditable(true);
        s.setPrefWidth(110);
        return s;
    }

    // ---- Inner cell ---------------------------------------------------------

    private class PatientCell extends ListCell<Patient> {
        @Override
        protected void updateItem(Patient patient, boolean empty) {
            super.updateItem(patient, empty);
            if (empty || patient == null) { setGraphic(null); setText(null); return; }

            // Compute worst severity from latest reading
            Severity worst = Severity.NORMAL;
            VitalReading latest = patient.latestReading();
            if (latest != null) {
                List<ConditionFlag> flags = RuleEngine.evaluate(latest);
                flags.addAll(RuleEngine.evaluateTrend(patient.recentReadings(35)));
                worst = flags.stream()
                        .map(ConditionFlag::severity)
                        .max(Comparator.comparingInt(Severity::ordinal))
                        .orElse(Severity.NORMAL);
            }

            Circle dot = new Circle(7);
            dot.setFill(Color.web(worst.cssColor()));
            dot.setStroke(Color.web("#555"));
            dot.setStrokeWidth(1);

            Label name = new Label(patient.displayName());
            name.setFont(Font.font("System", FontWeight.SEMI_BOLD, 13));
            name.setTextFill(Color.WHITE);

            HBox box = new HBox(10, dot, name);
            box.setAlignment(Pos.CENTER_LEFT);
            box.setPadding(new Insets(4, 6, 4, 6));

            setGraphic(box);
            setText(null);
        }
    }
}
