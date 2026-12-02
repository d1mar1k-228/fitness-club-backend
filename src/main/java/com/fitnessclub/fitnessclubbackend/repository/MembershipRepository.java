package com.fitnessclub.fitnessclubbackend.repository;

import com.fitnessclub.fitnessclubbackend.model.membership.Membership;
import com.fitnessclub.fitnessclubbackend.model.membership.MembershipAccess;
import com.fitnessclub.fitnessclubbackend.model.membership.MembershipDuration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MembershipRepository extends JpaRepository<Membership, Long> {

    /**
     * Найти все абонементы с остатком визитов меньше заданного значения
     */
    List<Membership> findByVisitsLeftLessThan(int threshold);

    /**
     * Найти все активные абонементы
     */
    List<Membership> findByIsActiveTrue();

    /**
     * Найти абонементы по длительности (MONTHLY / YEARLY)
     */
    List<Membership> findByDuration(MembershipDuration duration);

    /**
     * Найти абонементы по типу доступа (GYM_ONLY / GROUP_1 / GROUP_4 / ...)
     */
    List<Membership> findByAccess(MembershipAccess access);

    /**
     * Найти абонементы по комбинации длительности и доступа
     */
    List<Membership> findByDurationAndAccess(MembershipDuration duration, MembershipAccess access);

    /**
     * Найти все абонементы конкретного клиента
     */
    List<Membership> findByClientId(Long clientId);

    /**
     * Найти активные абонементы клиента с групповым доступом и остатком визитов
     * (пригодится для проверки при записи на занятие)
     */
    List<Membership> findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(Long clientId, int minVisits);
}