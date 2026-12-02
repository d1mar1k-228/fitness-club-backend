package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.model.membership.Membership;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.repository.MembershipRepository;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

@Slf4j
@Service
public class MembershipServiceImpl implements MembershipService {

    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;

    @Autowired
    public MembershipServiceImpl(MembershipRepository membershipRepository, UserRepository userRepository) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
    }

    @Override
    public List<Membership> getAllMemberships() {
        return membershipRepository.findAll();
    }

    @Override
    public Optional<Membership> getMembershipById(Long id) {
        Optional<Membership> founded = membershipRepository.findById(id);

        if (founded.isEmpty()) {
            throw new ResourceNotFoundException("Абонемент с ID " + id + " не найден");
        }

        return founded;
    }

    @Override
    public Membership createMembership(Membership membership) {
        membership.setClient(findCustomer(membership.getClient()));
        Membership saved = membershipRepository.save(membership);
        log.info("Создан абонемент ID {}: {} / {}, посещений: {}", saved.getId(),
                saved.getDuration(), saved.getAccess(), saved.getVisitsLeft());
        return saved;
    }

    @Override
    public Membership updateMembership(Long id, Membership membership) {
        return membershipRepository.findById(id)
                .map(existing -> {
                    existing.setClient(findCustomer(membership.getClient()));
                    existing.setDuration(membership.getDuration());      
                    existing.setAccess(membership.getAccess());           
                    existing.setVisitsLeft(membership.getVisitsLeft());
                    existing.setStartDate(membership.getStartDate());
                    existing.setEndDate(membership.getEndDate());
                    existing.setActive(membership.isActive());
                    Membership saved = membershipRepository.save(existing);
                    log.info("Обновлён абонемент ID {}", saved.getId());
                    return saved;
                })
                .orElseThrow(() -> new ResourceNotFoundException("Абонемент с ID " + id + " не найден"));
    }

    @Override
    public void deleteMembership(Long id) {
        if (!membershipRepository.existsById(id)) {
            throw new ResourceNotFoundException("Абонемент с ID " + id + " не найден для удаления");
        }

        membershipRepository.deleteById(id);
        log.info("Удалён абонемент ID {}", id);
    }

    @Override
    public List<Membership> getMembershipsByVisitsLeftLessThan(int threshold) {
        return membershipRepository.findByVisitsLeftLessThan(threshold);
    }

    @Override
    public void processMembershipsMultithreaded(List<Membership> memberships) {
        ThreadFactory namedThreadFactory = r -> {
            Thread thread = new Thread(r);
            thread.setName("Fitness-Worker-" + thread.getId());
            return thread;
        };

        ExecutorService executor = Executors.newFixedThreadPool(3, namedThreadFactory);

        for (Membership membership : memberships) {
            executor.execute(() -> {
                String clientName = (membership.getClient() != null)
                        ? (membership.getClient().getFirstName() + " " + membership.getClient().getLastName())
                        : "Неизвестный клиент";

                // Имя потока (Fitness-Worker-N) попадает в строку лога автоматически
                log.info("Обработка абонемента ID: {} | Клиент: {}", membership.getId(), clientName);

                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        executor.shutdown();
    }

    @Override
    public void notifyExpiringMemberships(List<Membership> memberships) {
        for (Membership m : memberships) {
            if (m.getVisitsLeft() < 5 && m.isActive()) {
                String clientName = (m.getClient() != null)
                        ? (m.getClient().getFirstName() + " " + m.getClient().getLastName())
                        : "Неизвестный клиент";

                log.info("Уведомление: у клиента {} осталось {} посещений. Пора продлить!", clientName, m.getVisitsLeft());
            }
        }
    }

    // В запросе клиента достаточно указать по ID ({"id": 3}), поэтому здесь проверяем, что такой клиент есть
    // и что это именно клиент (иначе абонемент на тренера сломал бы чтение всего списка абонементов)
    private CustomerUser findCustomer(CustomerUser requested) {
        if (requested == null || requested.getId() == null) {
            throw new BadRequestException("Не указан ID клиента");
        }
        Long clientId = requested.getId();
        User user = userRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Клиент с ID " + clientId + " не найден"));
        if (user instanceof CustomerUser) {
            return (CustomerUser) user;
        }
        throw new BadRequestException("Пользователь с ID " + clientId
                + " не является клиентом. Укажите ID пользователя с ролью CUSTOMER");
    }
}