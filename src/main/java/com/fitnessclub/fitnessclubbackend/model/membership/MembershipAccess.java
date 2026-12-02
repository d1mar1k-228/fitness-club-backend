package com.fitnessclub.fitnessclubbackend.model.membership;

public enum MembershipAccess {
    GYM_ONLY("Тренажёрный зал (безлимит)"),
    GROUP_1("1 групповое занятие"),
    GROUP_4("4 групповых занятия"),
    GROUP_8("8 групповых занятий"),
    GROUP_12("12 групповых занятий");

    private final String displayName;

    MembershipAccess(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Проверяет, является ли этот тип доступа групповым
     */
    public boolean isGroupAccess() {
        return this != GYM_ONLY;
    }

    /**
     * Возвращает количество посещений для группового абонемента,
     * или -1 для безлимитного GYM_ONLY
     */
    public int getVisitLimit() {
        return switch (this) {
            case GYM_ONLY -> -1;  // безлимит
            case GROUP_1 -> 1;
            case GROUP_4 -> 4;
            case GROUP_8 -> 8;
            case GROUP_12 -> 12;
        };
    }
}