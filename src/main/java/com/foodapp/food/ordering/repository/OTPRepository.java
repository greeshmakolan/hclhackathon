package com.foodapp.food.ordering.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.foodapp.food.ordering.entity.OTPVerification;

public interface OTPRepository extends JpaRepository<OTPVerification, Long> {
    Optional<OTPVerification> findByEmailAndOtpCode(String email, String otpCode);
}