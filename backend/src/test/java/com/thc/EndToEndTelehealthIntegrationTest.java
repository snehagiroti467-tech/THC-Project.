package com.thc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EndToEndTelehealthIntegrationTest extends AbstractMongoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void clearCollections() {
        for (String name : mongoTemplate.getCollectionNames()) {
            mongoTemplate.remove(new Query(), name);
        }
    }

    @Test
    void fullTelehealthLifecycleAndRbacEnforcement() throws Exception {
        // 1. Register Admin, Doctor, Patient A, and Patient B
        String adminToken = registerAndGetToken("Admin User", "admin.e2e@thc.in", "AdminPass123", "ADMIN", null);
        String doctorToken = registerAndGetToken("Dr. Kavya Rao", "kavya.e2e@thc.in", "DoctorPass123", "DOCTOR",
                Map.of("specialization", "Cardiology", "medicalLicenseId", "MCI-E2E-1001", "consultationFee", 800));
        String patientAToken = registerAndGetToken("Riya Sen", "riya.e2e@thc.in", "PatientPass123", "PATIENT", null);
        String patientBToken = registerAndGetToken("Vikram Mehta", "vikram.e2e@thc.in", "PatientPass123", "PATIENT", null);

        // Duplicate email rejected with 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Dup User",
                                "email", "riya.e2e@thc.in",
                                "password", "PatientPass123",
                                "role", "PATIENT"
                        ))))
                .andExpect(status().isConflict());

        // Weak password rejected with 400 Bad Request
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Weak User",
                                "email", "weak@thc.in",
                                "password", "short",
                                "role", "PATIENT"
                        ))))
                .andExpect(status().isBadRequest());

        // Login works and /api/auth/me returns profile IDs
        JsonNode patientAMe = readJson(mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isOk())
                .andReturn());
        String patientAId = patientAMe.get("patientId").asText();
        assertThat(patientAId).isNotBlank();

        JsonNode doctorMe = readJson(mockMvc.perform(get("/api/doctors/me")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andReturn());
        String doctorId = doctorMe.get("id").asText();

        // Patient role cannot access /api/doctors/me or /api/admin/overview (strict RBAC)
        mockMvc.perform(get("/api/doctors/me").header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isForbidden());

        // 2. Admin verifies Doctor & configures Fee Policy
        mockMvc.perform(patch("/api/admin/doctors/" + doctorId + "/verification")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "VERIFIED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        // Doctor updates profile & publishes two future slots
        mockMvc.perform(put("/api/doctors/me")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Dr. Kavya Rao",
                                "phone", "+91-9876543210",
                                "specialization", "Cardiology",
                                "medicalLicenseId", "MCI-E2E-1001",
                                "consultationFee", 800,
                                "yearsExperience", 9,
                                "qualifications", "MD, DM Cardiology",
                                "bio", "Heart failure & preventive cardiology"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultationFee").value(800));

        LocalDate futureDate = LocalDate.now().plusDays(3);
        JsonNode slot1 = readJson(mockMvc.perform(post("/api/doctors/me/slots")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotDate", futureDate.toString(),
                                "startTime", "10:00",
                                "endTime", "10:30"
                        ))))
                .andExpect(status().isCreated())
                .andReturn());
        String slot1Id = slot1.get("id").asText();

        // Overlapping slot rejected with 409 Conflict
        mockMvc.perform(post("/api/doctors/me/slots")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotDate", futureDate.toString(),
                                "startTime", "10:15",
                                "endTime", "10:45"
                        ))))
                .andExpect(status().isConflict());

        JsonNode slot2 = readJson(mockMvc.perform(post("/api/doctors/me/slots")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotDate", futureDate.toString(),
                                "startTime", "11:00",
                                "endTime", "11:30"
                        ))))
                .andExpect(status().isCreated())
                .andReturn());
        String slot2Id = slot2.get("id").asText();

        // Patient A updates health profile; Patient B is blocked from viewing Patient A's profile
        mockMvc.perform(put("/api/patients/me")
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("fullName", "Riya Sen"),
                                Map.entry("phone", "+91-9999900001"),
                                Map.entry("dateOfBirth", "1997-04-12"),
                                Map.entry("gender", "FEMALE"),
                                Map.entry("bloodGroup", "B+"),
                                Map.entry("address", "Ghaziabad"),
                                Map.entry("allergies", "Sulfa drugs"),
                                Map.entry("medicalHistory", "Mild asthma"),
                                Map.entry("emergencyContactName", "Anil Sen"),
                                Map.entry("emergencyContactPhone", "+91-9999900002"),
                                Map.entry("emergencyContactRelation", "Father")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloodGroup").value("B+"));

        mockMvc.perform(get("/api/patients/" + patientAId)
                        .header("Authorization", "Bearer " + patientBToken))
                .andExpect(status().isForbidden());

        // 3. Patient A books Slot 1 -> Invoice generated; Patient B double-booking gets 409 Conflict
        JsonNode booked = readJson(mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "doctorId", doctorId,
                                "slotId", slot1Id,
                                "reasonForVisit", "Chest palpitations and fatigue"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andReturn());
        String appt1Id = booked.get("id").asText();
        String payment1Id = booked.get("paymentId").asText();
        // Base 800 + 5% tax (40) + flat 25 = 865.00
        assertThat(booked.get("totalAmount").decimalValue()).isEqualByComparingTo("865.00");

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "doctorId", doctorId,
                                "slotId", slot1Id,
                                "reasonForVisit", "Double booking test"
                        ))))
                .andExpect(status().isConflict());

        // 4. Simulated payment failure returns 402 Payment Required; retry succeeds via UPI & unlocks Consultation room
        mockMvc.perform(post("/api/billing/payments/" + payment1Id + "/checkout")
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentMethod", "UPI",
                                "upiId", "riya@okaxis",
                                "simulateFailure", true
                        ))))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value("FAILED"));

        mockMvc.perform(post("/api/billing/payments/" + payment1Id + "/checkout")
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentMethod", "UPI",
                                "upiId", "riya@okaxis",
                                "simulateFailure", false
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.transactionRefId").isNotEmpty());

        // Duplicate payment attempt rejected
        mockMvc.perform(post("/api/billing/payments/" + payment1Id + "/checkout")
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentMethod", "UPI",
                                "upiId", "riya@okaxis",
                                "simulateFailure", false
                        ))))
                .andExpect(status().isConflict());

        // PDF Receipt downloads cleanly
        byte[] receiptPdf = mockMvc.perform(get("/api/billing/payments/" + payment1Id + "/receipt")
                        .header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(receiptPdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        // Fetch confirmed appointment with consultation & room token; doctor can now view Patient A's health profile
        JsonNode confirmedAppt = readJson(mockMvc.perform(get("/api/appointments/" + appt1Id)
                        .header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn());
        String consultationId = confirmedAppt.get("consultationId").asText();
        String roomToken = confirmedAppt.get("roomToken").asText();
        assertThat(roomToken).startsWith("thc-");

        mockMvc.perform(get("/api/patients/" + patientAId)
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk());

        // Patient B cannot resolve Patient A's video room token
        mockMvc.perform(get("/api/consultations/room/" + roomToken)
                        .header("Authorization", "Bearer " + patientBToken))
                .andExpect(status().isForbidden());

        // 5. Consultation lifecycle: SCHEDULED -> IN_PROGRESS -> COMPLETED
        mockMvc.perform(post("/api/consultations/" + consultationId + "/complete")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/consultations/" + consultationId + "/start")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // 6. Digital Prescription creation + PDF export + RBAC isolation
        JsonNode rxNode = readJson(mockMvc.perform(post("/api/prescriptions")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "appointmentId", appt1Id,
                                "diagnosisNotes", "Sinus tachycardia, advise hydration and ECG",
                                "advice", "Avoid caffeine for 2 weeks",
                                "medications", List.of(Map.of(
                                        "drugName", "Metoprolol Succinate",
                                        "dosage", "25 mg",
                                        "frequency", "Once daily",
                                        "duration", "14 days",
                                        "instructions", "After breakfast"
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.prescriptionNumber").isNotEmpty())
                .andReturn());
        String rxId = rxNode.get("id").asText();

        byte[] rxPdf = mockMvc.perform(get("/api/prescriptions/" + rxId + "/pdf")
                        .header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(rxPdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        mockMvc.perform(get("/api/prescriptions/" + rxId)
                        .header("Authorization", "Bearer " + patientBToken))
                .andExpect(status().isForbidden());

        // 7. Threaded Consultation Messaging, Attachment Upload/Download & Read Receipts
        mockMvc.perform(post("/api/messages/consultation/" + consultationId)
                        .header("Authorization", "Bearer " + patientAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("body", "Uploading my resting ECG summary."))))
                .andExpect(status().isCreated());

        MockMultipartFile ecgFile = new MockMultipartFile(
                "file", "ecg-report.txt", "text/plain", "Normal sinus rhythm HR 78 bpm".getBytes(StandardCharsets.UTF_8));
        JsonNode msgWithAttachment = readJson(mockMvc.perform(multipart("/api/messages/consultation/" + consultationId + "/attachment")
                        .file(ecgFile)
                        .param("body", "ECG text attachment")
                        .header("Authorization", "Bearer " + patientAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasAttachment").value(true))
                .andReturn());
        String attachmentMsgId = msgWithAttachment.get("id").asText();

        mockMvc.perform(get("/api/messages/" + attachmentMsgId + "/attachment")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(content().string("Normal sinus rhythm HR 78 bpm"));

        mockMvc.perform(post("/api/messages/consultation/" + consultationId + "/read")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedRead").value(2));

        mockMvc.perform(get("/api/messages/consultation/" + consultationId)
                        .header("Authorization", "Bearer " + patientBToken))
                .andExpect(status().isForbidden());

        // Complete consultation & verify duration logged
        mockMvc.perform(post("/api/consultations/" + consultationId + "/complete")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("clinicalNotes", "Patient stable."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.durationSeconds").isNumber());

        // 8. Book Slot 2 via Card, then Cancel & Verify Slot Release + Automatic Refund
        JsonNode booked2 = readJson(mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "doctorId", doctorId,
                                "slotId", slot2Id,
                                "reasonForVisit", "Annual checkup"
                        ))))
                .andExpect(status().isCreated())
                .andReturn());
        String appt2Id = booked2.get("id").asText();
        String payment2Id = booked2.get("paymentId").asText();

        mockMvc.perform(post("/api/billing/payments/" + payment2Id + "/checkout")
                        .header("Authorization", "Bearer " + patientBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentMethod", "CARD",
                                "cardNumber", "4532148803436467",
                                "cardExpiry", "08/29",
                                "cardCvv", "412",
                                "cardHolderName", "Vikram Mehta",
                                "simulateFailure", false
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedPaymentAccount").value("CARD ****6467"));

        mockMvc.perform(post("/api/appointments/" + appt2Id + "/cancel")
                        .header("Authorization", "Bearer " + patientBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Rescheduling"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));

        // Slot 2 is available again for Patient A
        JsonNode availSlots = readJson(mockMvc.perform(get("/api/doctors/" + doctorId + "/slots"))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(availSlots.toString()).contains(slot2Id);

        // 9. Admin Governance: Fee Policy Update, Overview Revenue & Audit CSV Export
        mockMvc.perform(put("/api/admin/fee-policy")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "policyName", "Updated 2026 Policy",
                                "taxRatePercent", 10.00,
                                "serviceChargeFlat", 30.00,
                                "minConsultationFee", 200.00,
                                "maxConsultationFee", 5000.00
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taxRatePercent").value(10.0));

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPaidRevenue").value(865.0))
                .andExpect(jsonPath("$.verifiedDoctors").value(1));

        String csv = mockMvc.perform(get("/api/admin/audit-logs/export")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("PAYMENT_PAID").contains("PRESCRIPTION_ISSUED");
    }

    private String registerAndGetToken(
            String fullName, String email, String password, String role, Map<String, Object> extra) throws Exception {
        var payload = new java.util.HashMap<String, Object>();
        payload.put("fullName", fullName);
        payload.put("email", email);
        payload.put("password", password);
        payload.put("role", role);
        if (extra != null) {
            payload.putAll(extra);
        }
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(res).get("token").asText();
    }

    private JsonNode readJson(MvcResult res) throws Exception {
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }
}
