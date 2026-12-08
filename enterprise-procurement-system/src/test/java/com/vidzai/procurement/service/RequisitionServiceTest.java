package com.vidzai.procurement.service;

import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests for the approval workflow. No database needed: repositories are mocked. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RequisitionServiceTest {

    @Mock RequisitionRepository requisitions;
    @Mock UserRepository users;
    @Mock CategoryRepository categories;
    @Mock SupplierRepository suppliers;
    @Mock AuditService audit;
    @Mock NotificationService notifications;

    RequisitionService service;
    User alice, bob, carol, dave, eve;

    @BeforeEach
    void setUp() {
        service = new RequisitionService(requisitions, users, categories, suppliers, audit, notifications);
        ReflectionTestUtils.setField(service, "financeThreshold", new BigDecimal("10000"));
        ReflectionTestUtils.setField(service, "adminThreshold", new BigDecimal("100000"));

        Department eng = department(1L, "Engineering");
        Department fin = department(2L, "Finance");
        alice = user(1L, Role.EMPLOYEE, eng);
        bob = user(2L, Role.MANAGER, eng);
        carol = user(3L, Role.FINANCE, fin);
        dave = user(4L, Role.ADMIN, fin);
        eve = user(5L, Role.MANAGER, fin);      // a manager of ANOTHER department
    }

    @Test
    void smallAmountNeedsOnlyManager() {
        Requisition pr = draft(alice, "5000");
        service.submit(10L, 1L);
        assertEquals(1, pr.getSteps().size());
        assertEquals(RequisitionStatus.PENDING_APPROVAL, pr.getStatus());
    }

    @Test
    void submitEmailsTheApprovers() {
        Requisition pr = draft(alice, "5000");
        service.submit(10L, 1L);
        verify(notifications).approvalNeeded(pr);
    }

    @Test
    void mediumAmountNeedsManagerThenFinance() {
        Requisition pr = draft(alice, "50000");
        service.submit(10L, 1L);
        assertEquals(2, pr.getSteps().size());
        assertEquals(Role.MANAGER, pr.getSteps().get(0).getApproverRole());
        assertEquals(Role.FINANCE, pr.getSteps().get(1).getApproverRole());
    }

    @Test
    void largeAmountNeedsThreeLevels() {
        Requisition pr = draft(alice, "250000");
        service.submit(10L, 1L);
        assertEquals(3, pr.getSteps().size());
        assertEquals(Role.ADMIN, pr.getSteps().get(2).getApproverRole());
    }

    @Test
    void fullApprovalFlowEndsAsApproved() {
        Requisition pr = draft(alice, "50000");
        service.submit(10L, 1L);

        service.approve(10L, 2L, "ok");                       // manager
        assertEquals(RequisitionStatus.PENDING_APPROVAL, pr.getStatus());
        assertEquals(2, pr.getCurrentLevel());

        service.approve(10L, 3L, "ok");                       // finance
        assertEquals(RequisitionStatus.APPROVED, pr.getStatus());
    }

    @Test
    void rejectionStopsTheWorkflow() {
        Requisition pr = draft(alice, "50000");
        service.submit(10L, 1L);
        service.reject(10L, 2L, "too expensive");
        assertEquals(RequisitionStatus.REJECTED, pr.getStatus());
    }

    @Test
    void wrongRoleCannotApprove() {
        draft(alice, "50000");
        service.submit(10L, 1L);
        assertThrows(BadRequestException.class, () -> service.approve(10L, 3L, "skip the manager"));
    }

    @Test
    void cannotApproveYourOwnRequisition() {
        draft(bob, "5000");                                   // requested by the manager himself
        service.submit(10L, 2L);
        assertThrows(BadRequestException.class, () -> service.approve(10L, 2L, "self approval"));
    }

    @Test
    void managerOfAnotherDepartmentCannotApprove() {
        draft(alice, "5000");
        service.submit(10L, 1L);
        assertThrows(BadRequestException.class, () -> service.approve(10L, 5L, "wrong department"));
    }

    // ---------- helpers ----------
    private Requisition draft(User requester, String total) {
        Requisition pr = new Requisition();
        pr.setId(10L);
        pr.setPrNumber("PR-00010");
        pr.setRequester(requester);
        pr.setDepartment(requester.getDepartment());
        pr.setTotalAmount(new BigDecimal(total));
        pr.setStatus(RequisitionStatus.DRAFT);
        when(requisitions.findById(10L)).thenReturn(Optional.of(pr));
        return pr;
    }

    private Department department(Long id, String name) {
        Department d = new Department(name);
        d.setId(id);
        return d;
    }

    private User user(Long id, Role role, Department dept) {
        User u = new User("User" + id, "u" + id + "@x.com", "x", role, dept);
        u.setId(id);
        when(users.findById(id)).thenReturn(Optional.of(u));
        return u;
    }
}
