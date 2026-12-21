package tn.fixigo.catalogueservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.catalogueservice.entities.Category;

import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    Optional<Category> findByNameIgnoreCase(String name);
}
