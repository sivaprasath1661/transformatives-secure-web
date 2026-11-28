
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
import com.transformatives.backend.repository.ShipmentStatusHistoryRepository;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityHttpIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Autowired
    private ShipmentStatusHistoryRepository historyRepository;

    // Create a unique test shipment.
    // The test transaction rolls back database changes.
    private String createShipment(String ownerUsername) {

        String trackingNumber = "TRF-" +
                UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 16)
                        .toUpperCase();

        Shipment shipment = new Shipment(
                trackingNumber,
                ownerUsername,
                "Security Test Recipient",
                "Dublin",
                "12 Test Street, Dublin",
                "+353 871234567",
                "D02 X285",
                "STANDARD_PARCEL"
        );

        shipmentRepository.saveAndFlush(shipment);

        return trackingNumber;
    }

    private String createAssignedShipment(
            String ownerUsername,
            String courierUsername) {

        String trackingNumber = createShipment(ownerUsername);

        int assigned =
                shipmentRepository.assignIfPendingAndUnassigned(
                        trackingNumber,
                        courierUsername
                );

        assertEquals(1, assigned);

        return trackingNumber;
    }

    // ----------------------------------------------------
    // Authentication and role-based access control
    // ----------------------------------------------------

    @Test
    void anonymousUserCannotAccessAdminShipments()
            throws Exception {

        mockMvc.perform(get("/api/admin/shipments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousUserCannotAccessCourierShipments()
            throws Exception {

        mockMvc.perform(get("/api/courier/shipments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousUserCannotAccessCustomerShipments()
            throws Exception {

        mockMvc.perform(get("/api/customer/shipments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(
            username = "testcustomer01",
            roles = "CUSTOMER"
    )
    void customerCannotAccessAdminApi()
            throws Exception {

        mockMvc.perform(get("/api/admin/shipments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(
            username = "testcustomer01",
            roles = "CUSTOMER"
    )
    void customerCannotAccessCourierApi()
            throws Exception {

        mockMvc.perform(get("/api/courier/shipments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierCannotAccessAdminApi()
            throws Exception {

        mockMvc.perform(get("/api/admin/shipments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierCannotAccessCustomerApi()
            throws Exception {

        mockMvc.perform(get("/api/customer/shipments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(
            username = "logisticsadmin01",
            roles = "ADMIN"
    )
    void adminCannotAccessCourierApi()
            throws Exception {

        mockMvc.perform(get("/api/courier/shipments"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(
            username = "logisticsadmin01",
            roles = "ADMIN"
    )
    void administratorCanAccessAdminApi()
            throws Exception {

        mockMvc.perform(get("/api/admin/shipments"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierCanAccessOwnDashboardApi()
            throws Exception {

        mockMvc.perform(get("/api/courier/shipments"))
                .andExpect(status().isOk());
    }

    // ----------------------------------------------------
    // CSRF protection
    // ----------------------------------------------------

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierUpdateWithoutCsrfReturns403()
            throws Exception {

        String tracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        mockMvc.perform(
                patch("/api/courier/shipments/{tracking}/status",
                        tracking)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}")
        ).andExpect(status().isForbidden());

        assertEquals(
                "PENDING",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierUpdateWithInvalidCsrfReturns403()
            throws Exception {

        String tracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        mockMvc.perform(
                patch("/api/courier/shipments/{tracking}/status",
                        tracking)
                        .with(csrf().useInvalidToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}")
        ).andExpect(status().isForbidden());

        assertEquals(
                "PENDING",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    @WithMockUser(
            username = "logisticsadmin01",
            roles = "ADMIN"
    )
    void adminAssignmentWithoutCsrfReturns403()
            throws Exception {

        String tracking = createShipment("testcustomer01");

        mockMvc.perform(
                patch("/api/admin/shipments/{tracking}/assign",
                        tracking)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"courierUsername\":\"jetdeliveries\"}"
                        )
        ).andExpect(status().isForbidden());

        assertEquals(
                null,
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getAssignedCourier()
        );
    }

    @Test
    void registrationWithoutCsrfReturns403()
            throws Exception {

        mockMvc.perform(
                post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Test Person",
                                  "username": "securitytestuser",
                                  "email": "securitytest@example.com",
                                  "password": "SecureTesting@2026"
                                }
                                """)
        ).andExpect(status().isForbidden());
    }

    // ----------------------------------------------------
    // Courier object-level access control (IDOR)
    // ----------------------------------------------------

    @Test
    @WithMockUser(
            username = "jkcouriers",
            roles = "COURIER"
    )
    void courierCannotViewOtherCourierShipmentInList()
            throws Exception {

        String jetTracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        String jkTracking = createAssignedShipment(
                "testcustomer01",
                "jkcouriers"
        );

        mockMvc.perform(get("/api/courier/shipments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$[*].trackingNumber",
                        hasItem(jkTracking)
                ))
                .andExpect(jsonPath(
                        "$[*].trackingNumber",
                        not(hasItem(jetTracking))
                ));
    }

    @Test
    @WithMockUser(
            username = "jkcouriers",
            roles = "COURIER"
    )
    void courierCannotUpdateOtherCourierShipment()
            throws Exception {

        String tracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        mockMvc.perform(
                patch("/api/courier/shipments/{tracking}/status",
                        tracking)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}")
        ).andExpect(status().isNotFound());

        assertEquals(
                "PENDING",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );
    }

    // ----------------------------------------------------
    // Customer object-level access control (IDOR)
    // ----------------------------------------------------

    @Test
    @WithMockUser(
            username = "anothercustomer",
            roles = "CUSTOMER"
    )
    void customerCannotCancelAnotherCustomersShipment()
            throws Exception {

        String tracking = createShipment("testcustomer01");

        mockMvc.perform(
                patch("/api/customer/shipments/{tracking}/cancel",
                        tracking)
                        .with(csrf())
        ).andExpect(status().isNotFound());

        assertEquals(
                "PENDING",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );
    }

    // ----------------------------------------------------
    // Successful authenticated operation
    // ----------------------------------------------------

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void assignedCourierCanStartDeliveryWithValidCsrf()
            throws Exception {

        String tracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        mockMvc.perform(
                patch("/api/courier/shipments/{tracking}/status",
                        tracking)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_TRANSIT\"}")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.status"
                ).value("IN_TRANSIT"));

        assertEquals(
                "IN_TRANSIT",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );

        assertTrue(
                historyRepository
                        .findByTrackingNumberOrderByChangedAtDescIdDesc(
                                tracking
                        )
                        .stream()
                        .anyMatch(event ->
                                "PENDING".equals(event.getOldStatus())
                                        && "IN_TRANSIT".equals(
                                                event.getNewStatus()
                                        )
                                        && "jetdeliveries".equals(
                                                event.getChangedBy()
                                        )
                        )
        );
    }

    // ----------------------------------------------------
    // Invalid status transition
    // ----------------------------------------------------

    @Test
    @WithMockUser(
            username = "jetdeliveries",
            roles = "COURIER"
    )
    void courierCannotSkipPendingDirectlyToDelivered()
            throws Exception {

        String tracking = createAssignedShipment(
                "testcustomer01",
                "jetdeliveries"
        );

        mockMvc.perform(
                patch("/api/courier/shipments/{tracking}/status",
                        tracking)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELIVERED\"}")
        ).andExpect(status().isConflict());

        assertEquals(
                "PENDING",
                shipmentRepository
                        .findByTrackingNumber(tracking)
                        .orElseThrow()
                        .getStatus()
        );
    }
}
