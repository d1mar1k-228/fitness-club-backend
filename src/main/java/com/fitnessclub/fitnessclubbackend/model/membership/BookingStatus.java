package com.fitnessclub.fitnessclubbackend.model.membership;

public enum BookingStatus {
    BOOKED("Записан"),
    ATTENDED("Посетил"),
    CANCELLED("Отменил"),
    MISSED("Пропустил");

    private final String displayName;

    BookingStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}