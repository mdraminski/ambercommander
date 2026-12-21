package com.mucommander.conf;

public enum StatusBarClockMode {
    OFF("off"),
    TIME("time"),
    DATE_AND_TIME("date_and_time");

    private final String key;

    StatusBarClockMode(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public static StatusBarClockMode getConfiguredMode() {
        String key = MuConfigurations.getPreferences().getVariable(MuPreference.STATUS_BAR_CLOCK);
        for (StatusBarClockMode mode : values()) {
            if (mode.key.equals(key))
                return mode;
        }
        return TIME;
    }
}
