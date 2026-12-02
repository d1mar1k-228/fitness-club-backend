package com.fitnessclub.fitnessclubbackend.model.membership;

public enum MembershipDuration {
    MONTHLY("Месячный"),
    YEARLY("Годовой");

    private final String displayName;

    MembershipDuration(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}