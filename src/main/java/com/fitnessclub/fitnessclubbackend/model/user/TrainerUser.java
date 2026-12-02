package com.fitnessclub.fitnessclubbackend.model.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@DiscriminatorValue("TRAINER")
@Getter
@Setter
@NoArgsConstructor
public class TrainerUser extends User {

    @Enumerated(EnumType.STRING)
    @Column(name = "specialization", nullable = false)
    private TrainerSpecialization specialization;

    public TrainerUser(Long id, String firstName, String lastName, String email, String password, TrainerSpecialization specialization) {
        super(id, firstName, lastName, email, password, UserRole.TRAINER);
        this.specialization = specialization;
    }

    @Override
    public String getAccessDescription() {
        return "Доступ к управлению расписанием своих групповых занятий и отметке посещаемости";
    }

    @Override
    public String toString() {
        return super.toString() + " - " + specialization.getDisplayName();
    }
}