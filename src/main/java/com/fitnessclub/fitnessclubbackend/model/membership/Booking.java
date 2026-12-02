package com.fitnessclub.fitnessclubbackend.model.membership;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "client_id", nullable = false)
    private CustomerUser client;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "session_id", nullable = false)
    private GroupSession session;

    // Абонемент, с которого списано посещение. Нужен, чтобы при отмене записи вернуть посещение туда же.
    // Не отдаём в JSON и не используем в equals/hashCode.
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "membership_id")
    private Membership membership;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private BookingStatus status = BookingStatus.BOOKED;

    @Column(name = "booked_at", nullable = false)
    private LocalDateTime bookedAt = LocalDateTime.now();

    @Override
    public String toString() {
        String clientName = (client != null)
                ? (client.getFirstName() + " " + client.getLastName())
                : "Неизвестный клиент";
        return "Booking{id=" + id +
                ", client='" + clientName + "'" +
                ", session=" + (session != null ? session.getId() : "null") +
                ", status=" + status +
                ", bookedAt=" + bookedAt + "}";
    }
}