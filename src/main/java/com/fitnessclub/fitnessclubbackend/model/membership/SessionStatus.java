package com.fitnessclub.fitnessclubbackend.model.membership;

public enum SessionStatus {
    SCHEDULED("Запланировано"),
    CANCELLED("Отменено"),
    COMPLETED("Завершено");

    private final String displayName;

    SessionStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}