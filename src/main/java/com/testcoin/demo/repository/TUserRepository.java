package com.testcoin.demo.repository;

import com.testcoin.demo.model.TUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TUserRepository extends JpaRepository<TUser, Integer> {
    Optional<TUser> findByEmail(String email);
}
