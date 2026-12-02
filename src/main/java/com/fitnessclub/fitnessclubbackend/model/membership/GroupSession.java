package com.fitnessclub.fitnessclubbackend.model.membership;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "group_sessions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "trainer_id", nullable = false)
    private TrainerUser trainer;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false)
    private TrainerSpecialization sessionType;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(name = "max_participants", nullable = false)
    private int maxParticipants;

    @Column(name = "current_participants", nullable = false)
    private int currentParticipants = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @JsonIgnore
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Booking> bookings = new ArrayList<>();

    /**
     * Проверяет, есть ли свободные места
     */
    public boolean hasAvailableSpots() {
        return currentParticipants < maxParticipants;
    }

    /**
     * Увеличивает количество участников
     */
    public void incrementParticipants() {
        this.currentParticipants++;
    }

    /**
     * Уменьшает количество участников
     */
    public void decrementParticipants() {
        if (this.currentParticipants > 0) {
            this.currentParticipants--;
        }
    }

    @Override
    public String toString() {
        String trainerName = (trainer != null)
                ? (trainer.getFirstName() + " " + trainer.getLastName())
                : "Неизвестный тренер";
        return "GroupSession{id=" + id +
                ", trainer='" + trainerName + "'" +
                ", type=" + sessionType +
                ", start=" + startTime +
                ", end=" + endTime +
                ", participants=" + currentParticipants + "/" + maxParticipants +
                ", status=" + status + "}";
    }
}