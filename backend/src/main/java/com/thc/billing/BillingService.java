package com.thc.billing;

import com.thc.admin.FeePolicy;
import com.thc.admin.FeePolicyRepository;
import com.thc.appointment.Appointment;
import com.thc.appointment.AppointmentRepository;
import com.thc.appointment.AppointmentStatus;
import com.thc.audit.AuditService;
import com.thc.billing.dto.CheckoutRequest;
import com.thc.billing.dto.FeePolicyDto;
import com.thc.billing.dto.PaymentDto;
import com.thc.common.PdfExportService;
import com.thc.consultation.ConsultationService;
import com.thc.exception.BadRequestException;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class BillingService {

    private static final Pattern UPI_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9]{2,}$");
    private static final Pattern EXPIRY_PATTERN = Pattern.compile("^(0[1-9]|1[0-2])/\\d{2}$");

    private final PaymentRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final ConsultationService consultationService;
    private final PdfExportService pdfExportService;
    private final AuditService auditService;

    public BillingService(
            PaymentRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            FeePolicyRepository feePolicyRepository,
            ConsultationService consultationService,
            PdfExportService pdfExportService,
            AuditService auditService) {
        this.paymentRepository = paymentRepository;
        this.appointmentRepository = appointmentRepository;
        this.feePolicyRepository = feePolicyRepository;
        this.consultationService = consultationService;
        this.pdfExportService = pdfExportService;
        this.auditService = auditService;
    }

    public Payment createInvoiceForAppointment(Appointment appointment) {
        return paymentRepository.findByAppointmentId(appointment.getId())
                .orElseGet(() -> {
                    FeePolicy policy = getOrCreateDefaultPolicy();
                    BigDecimal baseFee = appointment.getConsultationFee().setScale(2, RoundingMode.HALF_UP);
                    BigDecimal taxAmount = baseFee
                            .multiply(policy.getTaxRatePercent())
                            .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                    BigDecimal serviceCharge = policy.getServiceChargeFlat().setScale(2, RoundingMode.HALF_UP);
                    BigDecimal totalAmount = baseFee.add(taxAmount).add(serviceCharge).setScale(2, RoundingMode.HALF_UP);

                    Payment payment = new Payment();
                    payment.setAppointmentId(appointment.getId());
                    payment.setAppointmentCode(appointment.getAppointmentCode());
                    payment.setPatientId(appointment.getPatientId());
                    payment.setPatientUserId(appointment.getPatientUserId());
                    payment.setPatientName(appointment.getPatientName());
                    payment.setDoctorUserId(appointment.getDoctorUserId());
                    payment.setDoctorName(appointment.getDoctorName());
                    payment.setDoctorSpecialization(appointment.getDoctorSpecialization());
                    payment.setScheduledStart(appointment.getScheduledStart());
                    payment.setInvoiceNumber(generateInvoiceNumber());
                    payment.setBaseFee(baseFee);
                    payment.setTaxAmount(taxAmount);
                    payment.setServiceCharge(serviceCharge);
                    payment.setTotalAmount(totalAmount);
                    payment.setCurrency("INR");
                    payment.setStatus(PaymentStatus.PENDING);
                    return paymentRepository.save(payment);
                });
    }

    public PaymentDto processCheckout(String paymentId, CheckoutRequest request, CustomUserDetails caller) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (caller.getRole() != Role.ADMIN && !payment.getPatientUserId().equals(caller.getUserId())) {
            throw new ForbiddenException("You can only pay for your own consultation invoices");
        }
        Appointment appointment = appointmentRepository.findById(payment.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent appointment not found"));

        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("Cannot pay an invoice for a cancelled appointment");
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            throw new ConflictException("Invoice is already paid");
        }
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new ConflictException("Invoice has been refunded");
        }

        String maskedAccount = validateAndMaskPaymentAccount(request);

        if (request.simulateFailure()) {
            payment.setPaymentMethod(request.paymentMethod());
            payment.setMaskedPaymentAccount(maskedAccount);
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Sandbox gateway declined the transaction (simulated failure)");
            Payment failed = paymentRepository.save(payment);
            auditService.record(caller.getUserId(), caller.getUsername(), "PAYMENT_FAILED",
                    "PAYMENT", failed.getId(), failed.getInvoiceNumber());
            return PaymentDto.from(failed);
        }

        payment.setPaymentMethod(request.paymentMethod());
        payment.setMaskedPaymentAccount(maskedAccount);
        payment.setTransactionRefId("TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        payment.setStatus(PaymentStatus.PAID);
        payment.setFailureReason(null);
        payment.setPaidAt(Instant.now());

        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setUpdatedAt(Instant.now());
        appointmentRepository.save(appointment);
        consultationService.createForConfirmedAppointment(appointment);

        Payment saved = paymentRepository.save(payment);
        auditService.record(caller.getUserId(), caller.getUsername(), "PAYMENT_PAID",
                "PAYMENT", saved.getId(),
                saved.getInvoiceNumber() + " ref=" + saved.getTransactionRefId());
        return PaymentDto.from(saved);
    }

    public PaymentDto refundPayment(String paymentId, CustomUserDetails caller) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        if (caller.getRole() != Role.ADMIN && !payment.getPatientUserId().equals(caller.getUserId())) {
            throw new ForbiddenException("Access denied to refund this payment");
        }
        if (payment.getStatus() != PaymentStatus.PAID) {
            throw new ConflictException("Only PAID transactions can be refunded");
        }
        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setRefundedAt(Instant.now());
        Payment saved = paymentRepository.save(payment);
        auditService.record(caller.getUserId(), caller.getUsername(), "PAYMENT_REFUNDED",
                "PAYMENT", saved.getId(), saved.getInvoiceNumber());
        return PaymentDto.from(saved);
    }

    public List<PaymentDto> getMyPayments(CustomUserDetails caller) {
        List<Payment> payments = caller.getRole() == Role.ADMIN
                ? paymentRepository.findAllByOrderByCreatedAtDesc()
                : paymentRepository.findByPatientUserIdOrderByCreatedAtDesc(caller.getUserId());
        return payments.stream().map(PaymentDto::from).toList();
    }

    public PaymentDto getPaymentAuthorized(String paymentId, CustomUserDetails caller) {
        Payment payment = findAndVerifyAccess(paymentId, caller);
        return PaymentDto.from(payment);
    }

    public byte[] generateReceiptPdf(String paymentId, CustomUserDetails caller) {
        Payment payment = findAndVerifyAccess(paymentId, caller);
        return pdfExportService.generateReceiptPdf(payment);
    }

    private Payment findAndVerifyAccess(String paymentId, CustomUserDetails caller) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        boolean isPatient = payment.getPatientUserId().equals(caller.getUserId());
        boolean isDoctor = payment.getDoctorUserId().equals(caller.getUserId());
        if (caller.getRole() != Role.ADMIN && !isPatient && !isDoctor) {
            throw new ForbiddenException("You do not have permission to view this billing record");
        }
        return payment;
    }

    public FeePolicy getOrCreateDefaultPolicy() {
        return feePolicyRepository.findFirstByActiveTrueOrderByIdDesc()
                .orElseGet(() -> {
                    FeePolicy policy = new FeePolicy();
                    policy.setPolicyName("Default Telehealth Policy 2026");
                    policy.setTaxRatePercent(new BigDecimal("5.00"));
                    policy.setServiceChargeFlat(new BigDecimal("25.00"));
                    policy.setMinConsultationFee(new BigDecimal("100.00"));
                    policy.setMaxConsultationFee(new BigDecimal("10000.00"));
                    policy.setActive(true);
                    return feePolicyRepository.save(policy);
                });
    }

    public FeePolicyDto getActivePolicyDto() {
        return FeePolicyDto.from(getOrCreateDefaultPolicy());
    }

    private String validateAndMaskPaymentAccount(CheckoutRequest req) {
        if (req.paymentMethod() == PaymentMethod.CARD) {
            String digits = req.cardNumber() == null ? "" : req.cardNumber().replaceAll("[\\s-]", "");
            if (!digits.matches("\\d{13,19}")) {
                throw new BadRequestException("Card number must contain 13 to 19 digits");
            }
            if (req.cardExpiry() == null || !EXPIRY_PATTERN.matcher(req.cardExpiry().trim()).matches()) {
                throw new BadRequestException("Card expiry must be in MM/YY format");
            }
            if (req.cardCvv() == null || !req.cardCvv().trim().matches("\\d{3,4}")) {
                throw new BadRequestException("Card CVV must be 3 or 4 digits");
            }
            return "CARD ****" + digits.substring(digits.length() - 4);
        } else {
            String upi = req.upiId() == null ? "" : req.upiId().trim();
            if (!UPI_PATTERN.matcher(upi).matches()) {
                throw new BadRequestException("Please provide a valid UPI ID (e.g., patient@okaxis)");
            }
            return "UPI " + upi;
        }
    }

    private String generateInvoiceNumber() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "INV-" + datePart + "-" + suffix;
    }
}
