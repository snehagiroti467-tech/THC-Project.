package com.thc.admin;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface FeePolicyRepository extends MongoRepository<FeePolicy, String> {
    Optional<FeePolicy> findFirstByActiveTrueOrderByIdDesc();
}
