package tn.fixigo.catalogueservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.fixigo.catalogueservice.entities.ServiceOffer;

import java.util.List;
import java.util.UUID;

public interface ServiceOfferRepository extends JpaRepository<ServiceOffer, UUID>, JpaSpecificationExecutor<ServiceOffer> {
    List<ServiceOffer> findByProfessionalId(UUID professionalId);
}
