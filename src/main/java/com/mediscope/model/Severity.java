package com.mediscope.model;

public enum Severity {
    NORMAL, WATCH, WARNING, CRITICAL;

    public String label() {
        return switch (this) {
            case NORMAL   -> "Normal";
            case WATCH    -> "Watch";
            case WARNING  -> "Warning";
            case CRITICAL -> "Critical";
        };
    }

    public String cssColor() {
        return switch (this) {
            case NORMAL   -> "#2ecc71";
            case WATCH    -> "#f1c40f";
            case WARNING  -> "#e67e22";
            case CRITICAL -> "#e74c3c";
        };
    }
}
