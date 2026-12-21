package tn.fixigo.availabilityservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.fixigo.availabilityservice.clients.CatalogueClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Identites de notification de l'utilisateur connecte, derivees du JWT :
 * - tout le monde : son preferred_username (ex. client1)
 * - ARTISAN : en plus l'id de son profil Professional (catalogue-service, mapping preferred_username / email),
 *   car les notifications destinees a l'artisan sont adressees a son professionalId.
 */
@Service
@RequiredArgsConstructor
public class NotificationAccess {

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

    public Optional<String> professionalId(Authentication auth) {
        if (!hasRole(auth, "ARTISAN")) return Optional.empty();
        List<CatalogueClient.ProfessionalDto> pros;
        try {
            pros = catalogueClient.listProfessionals();
        } catch (Exception e) {
            return Optional.empty();
        }
        String username = username(auth);
        String email = auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getClaimAsString("email") : null;
        Optional<CatalogueClient.ProfessionalDto> p = pros.stream()
                .filter(x -> x.username() != null && username != null && x.username().equalsIgnoreCase(username))
                .findFirst();
        if (p.isEmpty()) {
            p = pros.stream().filter(x -> x.email() != null && email != null && x.email().equalsIgnoreCase(email)).findFirst();
        }
        return p.map(x -> x.id().toString());
    }

    public List<String> recipients(Authentication auth) {
        List<String> ids = new ArrayList<>();
        String u = username(auth);
        if (u != null) ids.add(u);
        professionalId(auth).ifPresent(ids::add);
        return ids;
    }
}
