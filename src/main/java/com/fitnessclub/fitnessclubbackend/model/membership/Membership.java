package com.fitnessclub.fitnessclubbackend.model.membership;

import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "memberships")
@Schema(description = "Абонемент клиента")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Membership {

    @Schema(description = "ID абонемента (назначается сервером, при создании не указывается)",
            accessMode = Schema.AccessMode.READ_ONLY)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull(message = "не указан клиент")
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "client_id", nullable = false)
    private CustomerUser client;

    @NotNull(message = "не указана длительность")
    @Schema(description = "Длительность: MONTHLY (месяц) или YEARLY (год)", example = "MONTHLY")
    @Enumerated(EnumType.STRING)
    @Column(name = "duration", nullable = false)
    private MembershipDuration duration;

    @NotNull(message = "не указан тип доступа")
    @Schema(description = "Тип доступа: GYM_ONLY (зал без ограничений) или GROUP_1, GROUP_4, GROUP_8, GROUP_12 (групповые занятия)", example = "GROUP_8")
    @Enumerated(EnumType.STRING)
    @Column(name = "access", nullable = false)
    private MembershipAccess access;

    @Schema(description = "Сколько посещений осталось. Для GYM_ONLY всегда -1 (безлимит)", example = "8")
    @Column(name = "visits_left", nullable = false)
    private int visitsLeft;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @NotNull(message = "не указана дата начала")
    @Schema(description = "Дата начала действия", example = "2026-12-01")
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @NotNull(message = "не указана дата окончания")
    @Schema(description = "Дата окончания действия", example = "2027-01-01")
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /**
     * Проверяет, является ли абонемент безлимитным
     */
    public boolean isUnlimited() {
        return access == MembershipAccess.GYM_ONLY;
    }

    /**
     * Проверяет, есть ли остаток посещений
     */
    public boolean hasVisitsLeft() {
        if (isUnlimited()) {
            return true;
        }
        return visitsLeft > 0;
    }

    @Override
    public String toString() {
        String clientName = (client != null) 
            ? (client.getFirstName() + " " + client.getLastName()) 
            : "Неизвестный клиент";
        String durationName = (duration != null) ? duration.getDisplayName() : "Неизвестно";
        String accessName = (access != null) ? access.getDisplayName() : "Неизвестно";

        return "Membership{id=" + id + ", client='" + clientName + 
               "', duration='" + durationName + 
               "', access='" + accessName + 
               "', visitsLeft=" + visitsLeft + 
               ", active=" + isActive + "}";
    }
}