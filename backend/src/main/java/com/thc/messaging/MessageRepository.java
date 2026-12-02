package com.thc.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConsultationIdOrderBySentAtAsc(Long consultationId);

    long countByConsultationIdAndReceiverIdAndReadFalse(Long consultationId, Long receiverId);

    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Message m
               SET m.read = true, m.readAt = :readAt
             WHERE m.consultation.id = :consultationId
               AND m.receiver.id = :receiverId
               AND m.read = false
            """)
    int markUnreadAsRead(
            @Param("consultationId") Long consultationId,
            @Param("receiverId") Long receiverId,
            @Param("readAt") Instant readAt
    );
}
