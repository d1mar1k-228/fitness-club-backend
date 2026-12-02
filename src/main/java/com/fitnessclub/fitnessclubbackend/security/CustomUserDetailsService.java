package com.fitnessclub.fitnessclubbackend.security;

import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Autowired
    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Мы берем email, ищем юзера в БД и превращаем его в формат, понятный Spring Security.
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // Ищем пользователя по email (мы используем email как логин)
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Пользователь с email '" + email + "' не найден в базе данных"
                ));

        // Превращаем нашего User в UserDetails для Spring Security
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())       // Логин
                .password(user.getPassword())    // Пароль (уже захешированный, если мы его так сохраним)
                .roles(user.getRole().name())    // Роль (Spring сам добавит префикс ROLE_)
                .build();
    }
}