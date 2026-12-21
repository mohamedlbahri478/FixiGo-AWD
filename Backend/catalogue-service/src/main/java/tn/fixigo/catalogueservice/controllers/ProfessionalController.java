package tn.fixigo.catalogueservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.catalogueservice.services.ArtisanIdentity;
import tn.fixigo.catalogueservice.dto.Dtos.*;
import tn.fixigo.catalogueservice.entities.Professional;
import tn.fixigo.catalogueservice.exceptions.GlobalExceptionHandler.NotFoundException;
import tn.fixigo.catalogueservice.repositories.ProfessionalRepository;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/professionals")
@RequiredArgsConstructor
@Tag(name = "Professionals", description = "Artisans / professionnels")
public class ProfessionalController {

    private final ProfessionalRepository repo;
    private final ArtisanIdentity identity;

    @GetMapping
    @Operation(summary = "Lister les professionnels (filtres city, status)")
    public List<ProfessionalResponse> list(@RequestParam(required = false) String city,
                                           @RequestParam(required = false) String status) {
        List<Professional> l;
        if (city != null) l = repo.findByCityIgnoreCase(city);
        else if (status != null) l = repo.findByStatus(status.toUpperCase());
        else l = repo.findAll();
        return l.stream().map(ProfessionalResponse::from).toList();
    }

    @GetMapping("/me")
    @Operation(summary = "Profil Professional de l'artisan connecte (derive du JWT Keycloak)")
    public ProfessionalResponse me(Authentication auth) {
        return ProfessionalResponse.from(identity.requireProfessional(auth));
    }

    @GetMapping("/{id}")
    public ProfessionalResponse get(@PathVariable UUID id) {
        return ProfessionalResponse.from(find(id));
    }

    @PostMapping
    public ResponseEntity<ProfessionalResponse> create(@Valid @RequestBody ProfessionalRequest r) {
        Professional p = repo.save(Professional.builder().name(r.name()).city(r.city())
                .status(r.status() == null ? "PENDING" : r.status().toUpperCase())
                .phone(r.phone()).email(r.email()).bio(r.bio()).build());
        return ResponseEntity.created(URI.create("/api/professionals/" + p.getId())).body(ProfessionalResponse.from(p));
    }

    @PutMapping("/{id}")
    public ProfessionalResponse update(@PathVariable UUID id, @Valid @RequestBody ProfessionalRequest r) {
        Professional p = find(id);
        p.setName(r.name());
        p.setCity(r.city());
        if (r.status() != null) p.setStatus(r.status().toUpperCase());
        p.setPhone(r.phone());
        p.setEmail(r.email());
        p.setBio(r.bio());
        return ProfessionalResponse.from(repo.save(p));
    }

    @PatchMapping("/{id}/approve")
    @Operation(summary = "Valider un professionnel (admin)")
    public ProfessionalResponse approve(@PathVariable UUID id) {
        Professional p = find(id);
        p.setStatus("APPROVED");
        return ProfessionalResponse.from(repo.save(p));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        repo.delete(find(id));
    }

    private Professional find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Professionnel introuvable : " + id));
    }
}
