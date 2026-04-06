package com.virtualpointtransfer.repository.user;

import org.springframework.data.jpa.repository.JpaRepository;

import com.virtualpointtransfer.domain.user.User;

public interface UserRepository extends JpaRepository<User, Long> {
}
