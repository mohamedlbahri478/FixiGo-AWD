package tn.fixigo.catalogueservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.catalogueservice.entities.Professional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {
    List<Professional> findByCityIgnoreCase(String city);
    List<Professional> findByStatus(String status);
    Optional<Professional> findByUsernameIgnoreCase(String username);
    Optional<Professional> findFirstByEmailIgnoreCase(String email);
}
