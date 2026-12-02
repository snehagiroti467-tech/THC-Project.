package com.thc.messaging;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface MessageRepository extends MongoRepository<Message, String> {
    List<Message> findByConsultationIdOrderBySentAtAsc(String consultationId);
    long countByConsultationIdAndReceiverUserIdAndReadFalse(String consultationId, String receiverUserId);
}
