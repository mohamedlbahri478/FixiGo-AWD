package tn.fixigo.bookingservice.services;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.fixigo.bookingservice.clients.CatalogueClient;
import tn.fixigo.bookingservice.entities.Booking;
import tn.fixigo.bookingservice.exceptions.GlobalExceptionHandler.ForbiddenException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Regles d'acces aux reservations / interventions, basees uniquement sur le JWT Keycloak :
 * - ADMIN : tout
 * - ARTISAN : uniquement les reservations dont professionalId = son profil Professional
 *   (resolu dans catalogue-service par preferred_username, puis email : meme mapping que
 *   catalogue-service, ex. artisan1 -> "Karim Plombier")
 * - CLIENT : uniquement ses propres reservations (clientId = preferred_username)
 */
@Service
@RequiredArgsConstructor
public class BookingAccess {

    private final CatalogueClient catalogueClient;

    public boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    public String username(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwt) {
            String u = jwt.getToken().getClaimAsString("preferred_username");
            if (u != null) return u;
        }
        return auth == null ? null : auth.getName();
    }

    /** Profil Professional de l'artisan connecte (Optional.empty si aucun profil lie). */
    public Optional<CatalogueClient.ProfessionalDto> findProfessional(Authentication auth) {
        if (auth == null) return Optional.empty();
        List<CatalogueClient.ProfessionalDto> pros;
        try {
            pros = catalogueClient.listProfessionals();
        } catch (FeignException e) {
            throw new ForbiddenException("Impossible de verifier le profil artisan (catalogue-service indisponible)");
        }
        String username = username(auth);
        String email = auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getClaimAsString("email") : null;
        Optional<CatalogueClient.ProfessionalDto> byUsername = pros.stream()
                .filter(p -> p.username() != null && username != null && p.username().equalsIgnoreCase(username))
                .findFirst();
        if (byUsername.isPresent()) return byUsername;
        return pros.stream()
                .filter(p -> p.email() != null && email != null && p.email().equalsIgnoreCase(email))
                .findFirst();
    }

    public UUID requireProfessionalId(Authentication auth) {
        return findProfessional(auth).map(CatalogueClient.ProfessionalDto::id)
                .orElseThrow(() -> new ForbiddenException("Aucun profil artisan n'est associe au compte " + username(auth)));
    }

    public void checkCanView(Authentication auth, Booking b) {
        if (hasRole(auth, "ADMIN")) return;
        if (hasRole(auth, "ARTISAN")) {
            if (!requireProfessionalId(auth).equals(b.getProfessionalId())) {
                throw new ForbiddenException("Acces refuse : cette intervention appartient a un autre artisan");
            }
            return;
        }
        String u = username(auth);
        if (u == null || !u.equals(b.getClientId())) {
            throw new ForbiddenException("Acces refuse : cette reservation appartient a un autre client");
        }
    }

    /** Acceptation / fin d'intervention : artisan proprietaire ou admin uniquement. */
    public void checkArtisanOwner(Authentication auth, Booking b, String action) {
        if (hasRole(auth, "ADMIN")) return;
        if (!hasRole(auth, "ARTISAN")) {
            throw new ForbiddenException("Acces refuse : seul l'artisan concerne peut " + action + " une intervention");
        }
        if (!requireProfessionalId(auth).equals(b.getProfessionalId())) {
            throw new ForbiddenException("Acces refuse : vous ne pouvez " + action + " que vos propres interventions");
        }
    }

    /** Annulation : client proprietaire, artisan concerne ou admin. */
    public void checkCanCancel(Authentication auth, Booking b) {
        checkCanView(auth, b);
    }
}
