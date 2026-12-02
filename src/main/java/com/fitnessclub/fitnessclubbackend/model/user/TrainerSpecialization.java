package com.fitnessclub.fitnessclubbackend.model.user;

public enum TrainerSpecialization {
    STRENGTH("Силовые тренировки"),
    CARDIO("Кардио"),
    YOGA("Йога"),
    CROSSFIT("Кроссфит"),
    BOXING("Бокс");

    private final String displayName;

    TrainerSpecialization(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}