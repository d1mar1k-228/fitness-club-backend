package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.model.user.UserCreateRequest;

import java.util.List;

public interface UserService {
    List<User> getAllUsers();
    User getUserByEmail(String email);
    User createUser(User user);
    User createUserFromRequest(UserCreateRequest request); 
    void deleteUser(Long id);
}