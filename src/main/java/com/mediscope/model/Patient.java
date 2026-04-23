package com.mediscope.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class Patient {
    private final long id;
    private final String firstName;
    private final String lastName;
    private final LocalDate dob;
    private final String sex;
    private final List<VitalReading> readings;

    public Patient(long id, String firstName, String lastName, LocalDate dob, String sex) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.dob = dob;
        this.sex = sex;
        this.readings = new ArrayList<>();
    }

    public long getId()            { return id; }
    public String getFirstName()   { return firstName; }
    public String getLastName()    { return lastName; }
    public LocalDate getDob()      { return dob; }
    public String getSex()         { return sex; }
    public List<VitalReading> getReadings() { return readings; }

    public void addReading(VitalReading r) { readings.add(r); }

    public String displayName() { return firstName + " " + lastName; }

    public List<VitalReading> readingsIn(int hours) {
        Instant cutoff = Instant.now().minus(hours, ChronoUnit.HOURS);
        return readings.stream()
                .filter(r -> r.takenAt().isAfter(cutoff))
                .toList();
    }

    public VitalReading latestReading() {
        if (readings.isEmpty()) return null;
        return readings.get(readings.size() - 1);
    }

    /** Last N minutes of readings (oldest first). */
    public List<VitalReading> recentReadings(int minutes) {
        Instant cutoff = Instant.now().minus(minutes, ChronoUnit.MINUTES);
        return readings.stream()
                .filter(r -> r.takenAt().isAfter(cutoff))
                .toList();
    }

    @Override
    public String toString() { return displayName(); }
}
