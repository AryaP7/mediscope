package com.mediscope.ui;

import javafx.application.Platform;
import netscape.javascript.JSObject;

/**
 * Java object exposed to the WebView's JavaScript context.
 * JS can call bridge.log(msg) for diagnostics.
 */
public class ChartBridge {
    private JSObject window;

    public void setWindow(JSObject window) {
        this.window = window;
        window.setMember("bridge", this);
    }

    /** Called from JavaScript: bridge.log("message") */
    public void log(String message) {
        System.out.println("[JS] " + message);
    }

    /** Called from JavaScript to notify Java that charts are ready. */
    public void onReady() {
        Platform.runLater(() -> System.out.println("[JS] Dashboard ready"));
    }
}
