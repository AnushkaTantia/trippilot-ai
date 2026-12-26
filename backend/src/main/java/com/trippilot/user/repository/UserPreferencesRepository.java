package com.trippilot.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trippilot.user.entity.UserPreferences;

public interface UserPreferencesRepository extends JpaRepository<UserPreferences, Long> {
}
