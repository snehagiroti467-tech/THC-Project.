package com.thc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.thc.config.DataInitializer;
import com.thc.doctor.DoctorRepository;
import com.thc.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DataInitializerAndGovernanceTest extends AbstractMongoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private DoctorRepository doctorRepository;
    @Autowired
    private com.thc.doctor.DoctorAvailabilitySlotRepository slotRepository;
    @Autowired
    private com.thc.patient.PatientRepository patientRepository;
    @Autowired
    private com.thc.admin.FeePolicyRepository feePolicyRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void dataInitializerSeedsAndDoctorSearchAndAdminUserGovernanceWork() throws Exception {
        userRepository.deleteAll();
        doctorRepository.deleteAll();
        slotRepository.deleteAll();
        patientRepository.deleteAll();

        DataInitializer seeder = new DataInitializer(
                userRepository, doctorRepository, slotRepository, patientRepository,
                feePolicyRepository, passwordEncoder, true);
        seeder.run();

        assertThat(doctorRepository.count()).isEqualTo(4);
        assertThat(userRepository.count()).isEqualTo(6);

        // Idempotent second run does not duplicate
        seeder.run();
        assertThat(doctorRepository.count()).isEqualTo(4);

        // Login as seeded Admin and Patient
        String adminJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@telehealth.in",
                                "password", "ThcDemo@2026"
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String adminToken = objectMapper.readTree(adminJson).get("token").asText();

        String docJson = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "cardio@telehealth.in",
                                "password", "ThcDemo@2026"
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String docToken = objectMapper.readTree(docJson).get("token").asText();

        // Public doctor search filters
        mockMvc.perform(get("/api/doctors").param("specialization", "Cardio").param("maxFee", "900"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].specialization").value("Cardiology"));

        // Doctor creates and deletes an unbooked slot
        String slotJson = mockMvc.perform(post("/api/doctors/me/slots")
                        .header("Authorization", "Bearer " + docToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "slotDate", LocalDate.now().plusDays(12).toString(),
                                "startTime", "14:00",
                                "endTime", "14:30"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String newSlotId = objectMapper.readTree(slotJson).get("id").asText();

        mockMvc.perform(delete("/api/doctors/me/slots/" + newSlotId)
                        .header("Authorization", "Bearer " + docToken))
                .andExpect(status().isNoContent());

        // Admin lists users, doctors, payments, and toggles user active status
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/doctors").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/payments").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        String patientUserId = userRepository.findByEmailIgnoreCase("patient@telehealth.in").orElseThrow().getId();
        mockMvc.perform(patch("/api/admin/users/" + patientUserId + "/active")
                        .param("active", "false")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(patch("/api/admin/users/" + patientUserId + "/active")
                        .param("active", "true")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }
}
