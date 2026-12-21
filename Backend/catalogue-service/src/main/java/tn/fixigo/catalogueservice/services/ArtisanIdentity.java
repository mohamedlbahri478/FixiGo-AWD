package tn.fixigo.catalogueservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.fixigo.catalogueservice.entities.Professional;
import tn.fixigo.catalogueservice.exceptions.GlobalExceptionHandler.ForbiddenException;
import tn.fixigo.catalogueservice.repositories.ProfessionalRepository;

import java.util.Optional;
import java.util.UUID;

/** Resout l'artisan (Professional) a partir des claims du JWT Keycloak : preferred_username, puis email, puis sub. */
@Service
@RequiredArgsConstructor
public class ArtisanIdentity {

    private final ProfessionalRepository professionals;

    public boolean isAdmin(Authentication auth) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public String username(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwt) {
            String u = jwt.getToken().getClaimAsString("preferred_username");
            if (u != null) return u;
        }
        return auth == null ? null : auth.getName();
    }

    public Optional<Professional> findProfessional(Authentication auth) {
        if (auth == null) return Optional.empty();
        String username = username(auth);
        if (username != null) {
            Optional<Professional> byUsername = professionals.findByUsernameIgnoreCase(username);
            if (byUsername.isPresent()) return byUsername;
        }
        if (auth instanceof JwtAuthenticationToken jwt) {
            String email = jwt.getToken().getClaimAsString("email");
            if (email != null) {
                Optional<Professional> byEmail = professionals.findFirstByEmailIgnoreCase(email);
                if (byEmail.isPresent()) return byEmail;
            }
            String sub = jwt.getToken().getSubject();
            if (sub != null) {
                Optional<Professional> bySub = professionals.findByUsernameIgnoreCase(sub);
                if (bySub.isPresent()) return bySub;
            }
        }
        return Optional.empty();
    }

    public Professional requireProfessional(Authentication auth) {
        return findProfessional(auth).orElseThrow(() -> new ForbiddenException(
                "Aucun profil artisan n'est associe au compte " + username(auth)));
    }

    /** Verifie qu'un artisan (non admin) agit bien sur son propre profil. */
    public void checkOwnership(Authentication auth, UUID professionalId, String action) {
        if (isAdmin(auth)) return;
        Professional me = requireProfessional(auth);
        if (professionalId == null || !me.getId().equals(professionalId)) {
            throw new ForbiddenException("Acces refuse : vous ne pouvez " + action + " que vos propres offres");
        }
    }
}
