package com.educore.sge.auth;

import com.educore.sge.institution.infrastructure.entity.StaffJpaEntity;
import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.shared.Rol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StaffLeadershipTest {
    @TempDir
    Path directory;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void keepsTheOnlyDirectorAsPrincipalUntilAnExplicitTransfer() {
        var tenant = new TenantJpaEntity();
        tenant.setId("school");
        var tenants = mock(TenantJpaRepository.class);
        when(tenants.findById("school")).thenReturn(Optional.of(tenant));
        when(tenants.lockById("school")).thenReturn(Optional.of(tenant));
        var users = mock(AuthUserRepository.class);
        var initial = director("z-initial");
        var successor = director("a-successor");
        when(users.findById(initial.id)).thenReturn(Optional.of(initial));
        when(users.findByTenantIdAndRoleAndEnabledTrueOrderById("school", Rol.DIRECTOR))
                .thenReturn(List.of(initial));
        var auth = new UsernamePasswordAuthenticationToken(initial.email, null, List.of());
        auth.setDetails(new SessionAuthFilter.SessionIdentity(initial.id, "school"));
        SecurityContextHolder.getContext().setAuthentication(auth);

        var store = org.mockito.Mockito.mock(PrincipalDirectorStore.class);
        var leadership = new StaffLeadership(tenants, users, store);
        assertTrue(leadership.decorate(leadership.read("school"), staff(initial)).isPrincipalDirector());
        leadership.preservePrincipalBeforeAddingDirector(leadership.lock("school"), Rol.DIRECTOR);

        when(users.findByTenantIdAndRoleAndEnabledTrueOrderById("school", Rol.DIRECTOR))
                .thenReturn(List.of(successor, initial));
        org.mockito.Mockito.verify(store).save("school", initial.id);
        when(store.read("school")).thenReturn(initial.id);
        assertTrue(leadership.decorate(leadership.read("school"), staff(initial)).isPrincipalDirector());
        assertRecoveryProtection(new StaffLeadership(tenants, users,
                org.mockito.Mockito.mock(PrincipalDirectorStore.class)), successor);
        var invalid = org.mockito.Mockito.mock(PrincipalDirectorStore.class);
        when(invalid.read("school")).thenReturn("inactive-account");
        assertRecoveryProtection(new StaffLeadership(tenants, users, invalid), successor);

        successor.mustChangePassword = true;
        assertFalse(leadership.decorate(leadership.read("school"), staff(successor)).isCanReceiveDirectorship());
        assertThrows(ResponseStatusException.class,
                () -> leadership.transfer(leadership.lock("school"), staff(successor), successor.email, "CONFIRMAR"));
        successor.mustChangePassword = false;
        leadership.transfer(leadership.lock("school"), staff(successor), successor.email, "CONFIRMAR");

        org.mockito.Mockito.verify(store).save("school", successor.id);
        when(store.read("school")).thenReturn(successor.id);
        var restarted = new StaffLeadership(tenants, users, store);
        var context = restarted.read("school");
        assertTrue(restarted.decorate(context, staff(successor)).isPrincipalDirector());
        assertFalse(restarted.decorate(context, staff(initial)).isCanDeactivate());
    }

    private static void assertRecoveryProtection(StaffLeadership leadership, AuthUser successor) {
        var context = leadership.lock("school");
        var person = leadership.decorate(context, staff(successor));
        assertTrue(person.isDirectorshipRecoveryRequired());
        assertFalse(person.isCanDeactivate());
        assertFalse(person.isCanReceiveDirectorship());
        assertFalse(person.isPrincipalDirector());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> leadership.requireDeactivation(context, person)).getStatusCode().value());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> leadership.requireRoleChange(context, person, Rol.TEACHER)).getStatusCode().value());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> leadership.transfer(context, person, successor.email, "CONFIRMAR")).getStatusCode().value());
    }

    private static AuthUser director(String id) {
        var account = new AuthUser();
        account.id = id;
        account.tenantId = "school";
        account.role = Rol.DIRECTOR;
        account.email = id + "@example.invalid";
        account.staffId = id + "-staff";
        return account;
    }

    private static StaffJpaEntity staff(AuthUser account) {
        var person = new StaffJpaEntity();
        person.setId(account.staffId);
        person.setEmail(account.email);
        person.setRole(Rol.DIRECTOR);
        return person;
    }
}
