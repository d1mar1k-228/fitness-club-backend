package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.model.user.*;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

        @Override
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с email '" + email + "' не найден"));
    }

    @Override
    public User createUser(User user) {
        boolean emailExists = userRepository.findByEmail(user.getEmail()).isPresent();
        if (emailExists) {
            throw new BadRequestException("Пользователь с email " + user.getEmail() + " уже существует");
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        User saved = userRepository.save(user);
        log.info("Создан пользователь {} с ролью {}", saved.getEmail(), saved.getRole());
        return saved;
    }

    @Override
    public User createUserFromRequest(UserCreateRequest request) {
        boolean emailExists = userRepository.findByEmail(request.getEmail()).isPresent();
        if (emailExists) {
            throw new BadRequestException("Пользователь с email " + request.getEmail() + " уже существует");
        }

        User user;

        switch (request.getRole()) {
            case ADMIN:
                user = new AdminUser(
                        null,
                        request.getFirstName(),
                        request.getLastName(),
                        request.getEmail(),
                        passwordEncoder.encode(request.getPassword())
                );
                break;

            case MANAGER:
                user = new ManagerUser(
                        null,
                        request.getFirstName(),
                        request.getLastName(),
                        request.getEmail(),
                        passwordEncoder.encode(request.getPassword())
                );
                break;

            case TRAINER:
                if (request.getSpecialization() == null) {
                    throw new BadRequestException("Для тренера необходимо указать специализацию");
                }
                user = new TrainerUser(
                        null,
                        request.getFirstName(),
                        request.getLastName(),
                        request.getEmail(),
                        passwordEncoder.encode(request.getPassword()),
                        request.getSpecialization()
                );
                break;

            case CUSTOMER:
                user = new CustomerUser(
                        null,
                        request.getFirstName(),
                        request.getLastName(),
                        request.getEmail(),
                        passwordEncoder.encode(request.getPassword())
                );
                break;

            default:
                throw new BadRequestException("Неизвестная роль: " + request.getRole());
        }

        User saved = userRepository.save(user);
        log.info("Создан пользователь {} с ролью {}", saved.getEmail(), saved.getRole());
        return saved;
    }

    @Override
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("Пользователь с ID " + id + " не найден для удаления");
        }
        userRepository.deleteById(id);
        userRepository.deleteById(id);
        log.info("Удалён пользователь с ID {}", id);
    }
}