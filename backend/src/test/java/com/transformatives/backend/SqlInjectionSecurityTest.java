
package com.transformatives.backend;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.transformatives.backend.entity.Shipment;
import com.transformatives.backend.repository.ShipmentRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SqlInjectionSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ShipmentRepository shipmentRepository;

    private String createTestShipment() {

        String trackingNumber = "TRF-" +
                UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 16)
                        .toUpperCase();

        Shipment shipment = new Shipment(
                trackingNumber,
                "testcustomer01",
                "SQL Injection Test Recipient",
                "Dublin",
                "12 Test Street, Dublin",
                "+353 871234567",
                "D02 X285",
                "STANDARD_PARCEL"
        );

        shipmentRepository.saveAndFlush(shipment);

        return trackingNumber;
    }

    private void verifyPending(String trackingNumber) {

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(trackingNumber)
                .orElseThrow();

        assertEquals("PENDING", shipment.getStatus());
    }

    // Test 1: SQL injection cannot bypass login via username.
    @Test
    void sqlInjectionInUsernameCannotBypassLogin()
            throws Exception {

        String payload = "admin' OR '1'='1";

        mockMvc.perform(
                post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "admin' OR '1'='1",
                                  "password": "InvalidPassword123!"
                                }
                                """)
        ).andExpect(status().is4xxClientError());

        // The payload must be rejected, never authenticated.
        // Query parameter binding treats it as literal text.
    }

    // Test 2: Injected passwords cannot bypass login.
    @Test
    void sqlInjectionInPasswordCannotBypassLogin()
            throws Exception {

        mockMvc.perform(
                post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "testcustomer01",
                                  "password": "' OR '1'='1"
                                }
                                """)
        ).andExpect(status().is4xxClientError());
    }

    // Test 3: Customer cancellation cannot be manipulated.
    @Test
    @WithMockUser(
            username = "testcustomer01",
            roles = "CUSTOMER"
    )
    void sqlInjectionCannotCancelShipment()
            throws Exception {

        String trackingNumber = createTestShipment();

        String maliciousTrackingNumber =
                trackingNumber + "' OR '1'='1";

        mockMvc.perform(
                patch(
                        "/api/customer/shipments/{trackingNumber}/cancel",
                        maliciousTrackingNumber
                ).with(csrf())
        ).andExpect(status().isNotFound());

        verifyPending(trackingNumber);
    }

    // Test 4: SQL injection cannot bypass courier assignment.
    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void sqlInjectionCannotUpdateCourierShipment()
            throws Exception {

        String trackingNumber = createTestShipment();

        int assigned =
                shipmentRepository.assignIfPendingAndUnassigned(
                        trackingNumber,
                        "jetdeliveries"
                );

        assertEquals(1, assigned);

        String maliciousTrackingNumber =
                trackingNumber + "' OR '1'='1";

        mockMvc.perform(
                patch(
                        "/api/courier/shipments/{trackingNumber}/status",
                        maliciousTrackingNumber
                )
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}")
        ).andExpect(status().isNotFound());

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(trackingNumber)
                .orElseThrow();

        assertEquals("PENDING", shipment.getStatus());
        assertEquals(
                "jetdeliveries",
                shipment.getAssignedCourier()
        );
    }
}
