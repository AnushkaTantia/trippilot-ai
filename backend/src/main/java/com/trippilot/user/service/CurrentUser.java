package com.trippilot.user.service;

import org.springframework.stereotype.Component;

import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;

@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User require(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
