package com.educore.sge.auth;

import com.educore.sge.institution.infrastructure.entity.StaffJpaEntity;
import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.shared.Rol;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class StaffLeadership {
    private static final String RECOVERY_REQUIRED = "Dirección principal pendiente de recuperar.";
    private final TenantJpaRepository tenants;
    private final AuthUserRepository users;
    private final PrincipalDirectorStore principals;

    public StaffLeadership(TenantJpaRepository tenants, AuthUserRepository users, PrincipalDirectorStore principals) {
        this.tenants = tenants;
        this.users = users;
        this.principals = principals;
    }

    public record Context(String tenantId, AuthUser actor, List<AuthUser> directors,
                          String principalId, String storedPrincipalId) {
        AuthUser directorFor(StaffJpaEntity staff) {
            return directors.stream().filter(user -> staff.getId().equals(user.staffId)).findFirst().orElse(null);
        }

        boolean isPrincipal(AuthUser user) {
            return user != null && user.id.equals(principalId);
        }

        boolean isSelf(StaffJpaEntity staff) {
            return staff.getId().equals(actor.staffId)
                    || (actor.staffId == null && actor.email.equalsIgnoreCase(staff.getEmail()));
        }

        boolean recoveryRequired() {
            return directors.size() > 1 && principalId == null;
        }

        boolean isDirector(StaffJpaEntity staff) {
            return staff.getRole() == Rol.DIRECTOR || directorFor(staff) != null;
        }

        boolean canDeactivate(StaffJpaEntity staff) {
            AuthUser director = directorFor(staff);
            return !isSelf(staff) && !isPrincipal(director)
                    && !(recoveryRequired() && isDirector(staff))
                    && (director == null || directors.size() > 1)
                    && (actor.role == Rol.DIRECTOR || (director == null && staff.getRole() != Rol.DIRECTOR));
        }

        boolean canReceive(StaffJpaEntity staff) {
            AuthUser director = directorFor(staff);
            return isPrincipal(actor) && director != null && !director.mustChangePassword && !isPrincipal(director)
                    && staff.getRole() == Rol.DIRECTOR && "ACTIVE".equalsIgnoreCase(staff.getStatus());
        }
    }

    public Context read(String tenantId) {
        return context(tenants.findById(tenantId).orElseThrow(StaffLeadership::missingTenant));
    }

    // All staff mutations acquire this lock before reading or writing staff and accounts.
    public Context lock(String tenantId) {
        return context(tenants.lockById(tenantId).orElseThrow(StaffLeadership::missingTenant));
    }

    private Context context(TenantJpaEntity tenant) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getDetails() instanceof SessionAuthFilter.SessionIdentity identity)
                || !tenant.getId().equals(identity.tenantId())) {
            throw forbidden("La sesión no corresponde a esta institución.");
        }
        AuthUser actor = users.findById(identity.accountId())
                .filter(user -> tenant.getId().equals(user.tenantId))
                .filter(user -> user.enabled && (user.role == Rol.DIRECTOR || user.role == Rol.ADMINISTRATIVE))
                .orElseThrow(() -> forbidden("Tu cuenta ya no puede administrar personal."));
        List<AuthUser> directors = users.findByTenantIdAndRoleAndEnabledTrueOrderById(tenant.getId(), Rol.DIRECTOR);
        String stored = principals.read(tenant.getId());
        String principal = directors.stream().map(director -> director.id)
                .filter(id -> id.equals(stored)).findFirst()
                .orElse(directors.size() == 1 ? directors.getFirst().id : null);
        return new Context(tenant.getId(), actor, directors, principal, stored);
    }

    public void preservePrincipalBeforeAddingDirector(Context context, Rol requestedRole) {
        if (requestedRole == Rol.DIRECTOR && context.principalId != null
                && !context.principalId.equals(context.storedPrincipalId)) {
            principals.save(context.tenantId, context.principalId);
        }
    }

    public StaffJpaEntity decorate(Context context, StaffJpaEntity staff) {
        staff.setPrincipalDirector(context.isPrincipal(context.directorFor(staff)));
        staff.setDirectorshipRecoveryRequired(context.recoveryRequired());
        staff.setCanDeactivate(context.canDeactivate(staff));
        staff.setCanReceiveDirectorship(context.canReceive(staff));
        return staff;
    }

    public void requireDirectorPermission(Context context, StaffJpaEntity existing, Rol requestedRole) {
        if (context.actor.role != Rol.DIRECTOR && (requestedRole == Rol.DIRECTOR
                || (existing != null && (existing.getRole() == Rol.DIRECTOR || context.directorFor(existing) != null)))) {
            throw forbidden("Solo Dirección puede crear o modificar cuentas de director.");
        }
    }

    public void requireRoleChange(Context context, StaffJpaEntity staff, Rol requestedRole) {
        requireDirectorPermission(context, staff, requestedRole);
        AuthUser director = context.directorFor(staff);
        if (requestedRole == staff.getRole() && (director == null || requestedRole == Rol.DIRECTOR)) {
            if (director != null && !"ACTIVE".equalsIgnoreCase(staff.getStatus())) {
                throw conflict("La ficha del director activo tiene un estado inconsistente.");
            }
            return;
        }
        if (context.isSelf(staff)) throw forbidden("No podés cambiar tu propio rol.");
        if (context.recoveryRequired() && (context.isDirector(staff) || requestedRole == Rol.DIRECTOR)) {
            throw conflict(RECOVERY_REQUIRED);
        }
        if (director != null && (context.isPrincipal(director) || context.directors.size() == 1)) {
            throw conflict("Delegá la dirección principal antes de cambiar este rol.");
        }
    }

    public void requireDeactivation(Context context, StaffJpaEntity staff) {
        if (context.isSelf(staff)) throw forbidden("Otra persona autorizada debe gestionar tu baja.");
        requireDirectorPermission(context, staff, staff.getRole());
        if (context.recoveryRequired() && context.isDirector(staff)) throw conflict(RECOVERY_REQUIRED);
        if (!context.canDeactivate(staff)) throw conflict("Delegá la dirección principal antes de dar de baja a este director.");
    }

    public void transfer(Context context, StaffJpaEntity successor, String expectedEmail, String confirmation) {
        if (context.recoveryRequired()) throw conflict(RECOVERY_REQUIRED);
        if (!context.isPrincipal(context.actor)) throw forbidden("Solo el director principal puede delegar la dirección.");
        if (!context.canReceive(successor)) {
            throw conflict("Elegí otro director activo de esta escuela que haya cambiado su contraseña inicial.");
        }
        AuthUser next = context.directorFor(successor);
        if (!"CONFIRMAR".equals(confirmation)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribí CONFIRMAR para delegar la dirección.");
        }
        if (!next.email.equalsIgnoreCase(expectedEmail)) {
            throw conflict("Los datos del sucesor cambiaron. Volvé a cargar su ficha.");
        }
        principals.save(context.tenantId, next.id);
    }

    private static ResponseStatusException forbidden(String reason) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, reason);
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }

    private static ResponseStatusException missingTenant() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Institución no encontrada.");
    }
}
