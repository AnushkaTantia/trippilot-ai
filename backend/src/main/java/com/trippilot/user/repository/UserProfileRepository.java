package com.trippilot.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trippilot.user.entity.UserProfile;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

}
