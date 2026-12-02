package com.thc.billing;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends MongoRepository<Payment, String> {
    Optional<Payment> findByAppointmentId(String appointmentId);
    Optional<Payment> findByInvoiceNumber(String invoiceNumber);
    List<Payment> findByPatientUserIdOrderByCreatedAtDesc(String userId);
    List<Payment> findByStatus(PaymentStatus status);
    List<Payment> findAllByOrderByCreatedAtDesc();
}
