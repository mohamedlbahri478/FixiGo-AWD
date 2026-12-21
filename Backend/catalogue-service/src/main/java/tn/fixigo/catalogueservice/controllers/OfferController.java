package tn.fixigo.catalogueservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.catalogueservice.dto.Dtos.*;
import tn.fixigo.catalogueservice.entities.Professional;
import tn.fixigo.catalogueservice.entities.ServiceOffer;
import tn.fixigo.catalogueservice.exceptions.GlobalExceptionHandler.NotFoundException;
import tn.fixigo.catalogueservice.repositories.CategoryRepository;
import tn.fixigo.catalogueservice.repositories.ProfessionalRepository;
import tn.fixigo.catalogueservice.repositories.ServiceOfferRepository;
import tn.fixigo.catalogueservice.services.ArtisanIdentity;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
@Tag(name = "Offers", description = "Offres de service : CRUD, recherche et filtrage")
public class OfferController {

    private final ServiceOfferRepository repo;
    private final ProfessionalRepository professionals;
    private final CategoryRepository categories;
    private final ArtisanIdentity identity;

    @GetMapping
    @Operation(summary = "Rechercher / filtrer les offres (q, categoryId, city, minPrice, maxPrice, professionalId)")
    public List<OfferResponse> search(@RequestParam(required = false) String q,
                                      @RequestParam(required = false) UUID categoryId,
                                      @RequestParam(required = false) String category,
                                      @RequestParam(required = false) String city,
                                      @RequestParam(required = false) BigDecimal minPrice,
                                      @RequestParam(required = false) BigDecimal maxPrice,
                                      @RequestParam(required = false) UUID professionalId,
                                      @RequestParam(required = false, defaultValue = "true") boolean onlyActive) {
        Specification<ServiceOffer> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + q.toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(root.get("professional").get("name")), like)));
            }
            if (categoryId != null) ps.add(cb.equal(root.get("category").get("id"), categoryId));
            if (category != null) ps.add(cb.equal(cb.lower(root.get("category").get("name")), category.toLowerCase()));
            if (city != null) ps.add(cb.equal(cb.lower(root.get("professional").get("city")), city.toLowerCase()));
            if (minPrice != null) ps.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            if (maxPrice != null) ps.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            if (professionalId != null) ps.add(cb.equal(root.get("professional").get("id"), professionalId));
            if (onlyActive) ps.add(cb.isTrue(root.get("active")));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return repo.findAll(spec).stream().map(OfferResponse::from).toList();
    }

    @GetMapping("/mine")
    @Operation(summary = "Mes offres : offres de l'artisan connecte (identifie par le JWT Keycloak) ; ADMIN : toutes les offres")
    public List<OfferResponse> mine(Authentication auth) {
        if (identity.isAdmin(auth)) {
            return repo.findAll().stream().map(OfferResponse::from).toList();
        }
        Professional me = identity.requireProfessional(auth);
        return repo.findByProfessionalId(me.getId()).stream().map(OfferResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une offre (utilise par booking-service)")
    public OfferResponse get(@PathVariable UUID id) {
        return OfferResponse.from(find(id));
    }

    @PostMapping
    @Operation(summary = "Creer une offre (ARTISAN : uniquement pour son propre profil ; ADMIN : pour tout artisan)")
    public ResponseEntity<OfferResponse> create(@Valid @RequestBody OfferRequest r, Authentication auth) {
        identity.checkOwnership(auth, r.professionalId(), "creer");
        ServiceOffer o = new ServiceOffer();
        apply(o, r);
        o = repo.save(o);
        return ResponseEntity.created(URI.create("/api/offers/" + o.getId())).body(OfferResponse.from(o));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une offre (ARTISAN : uniquement ses propres offres, 403 sinon)")
    public OfferResponse update(@PathVariable UUID id, @Valid @RequestBody OfferRequest r, Authentication auth) {
        ServiceOffer o = find(id);
        identity.checkOwnership(auth, o.getProfessional().getId(), "modifier");
        identity.checkOwnership(auth, r.professionalId(), "modifier");
        apply(o, r);
        return OfferResponse.from(repo.save(o));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une offre (ARTISAN : uniquement ses propres offres, 403 sinon)")
    public void delete(@PathVariable UUID id, Authentication auth) {
        ServiceOffer o = find(id);
        identity.checkOwnership(auth, o.getProfessional().getId(), "supprimer");
        repo.delete(o);
    }

    private void apply(ServiceOffer o, OfferRequest r) {
        o.setTitle(r.title());
        o.setPrice(r.price());
        o.setDurationMinutes(r.durationMinutes());
        o.setDescription(r.description());
        o.setActive(r.active() == null || r.active());
        o.setProfessional(professionals.findById(r.professionalId())
                .orElseThrow(() -> new NotFoundException("Professionnel introuvable : " + r.professionalId())));
        o.setCategory(categories.findById(r.categoryId())
                .orElseThrow(() -> new NotFoundException("Categorie introuvable : " + r.categoryId())));
    }

    private ServiceOffer find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Offre introuvable : " + id));
    }
}
