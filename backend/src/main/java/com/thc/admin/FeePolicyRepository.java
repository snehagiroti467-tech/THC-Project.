package com.thc.admin;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FeePolicyRepository extends JpaRepository<FeePolicy, Long> {
    Optional<FeePolicy> findFirstByActiveTrueOrderByIdDesc();
}
