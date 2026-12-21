package tn.fixigo.catalogueservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.fixigo.catalogueservice.entities.Category;
import tn.fixigo.catalogueservice.entities.Professional;
import tn.fixigo.catalogueservice.entities.ServiceOffer;
import tn.fixigo.catalogueservice.repositories.CategoryRepository;
import tn.fixigo.catalogueservice.repositories.ProfessionalRepository;
import tn.fixigo.catalogueservice.repositories.ServiceOfferRepository;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final CategoryRepository categories;
    private final ProfessionalRepository professionals;
    private final ServiceOfferRepository offers;

    @Override
    public void run(String... args) {
        if (categories.count() == 0) seed();
        linkKeycloakAccounts();
    }

    private void seed() {
        Category plomb = categories.save(Category.builder().name("Plomberie").description("Fuites, installations sanitaires").build());
        Category elec = categories.save(Category.builder().name("Electricite").description("Depannage et installation electrique").build());
        Category menage = categories.save(Category.builder().name("Menage").description("Nettoyage a domicile").build());
        Category clim = categories.save(Category.builder().name("Climatisation").description("Installation et entretien de climatiseurs").build());

        Professional p1 = professionals.save(Professional.builder().name("Karim Plombier").city("Tunis").status("APPROVED").phone("20000001").build());
        Professional p2 = professionals.save(Professional.builder().name("Sami Electricien").city("Ariana").status("APPROVED").phone("20000002").build());
        Professional p3 = professionals.save(Professional.builder().name("Leila Menage").city("Tunis").status("APPROVED").phone("20000003").build());
        Professional p4 = professionals.save(Professional.builder().name("Nour Clim").city("Sousse").status("PENDING").phone("20000004").build());

        offers.save(offer("Reparation fuite d'eau", "45.00", 60, p1, plomb));
        offers.save(offer("Installation chauffe-eau", "120.00", 180, p1, plomb));
        offers.save(offer("Depannage electrique urgent", "60.00", 60, p2, elec));
        offers.save(offer("Installation tableau electrique", "250.00", 300, p2, elec));
        offers.save(offer("Menage complet appartement", "35.00", 120, p3, menage));
        offers.save(offer("Entretien climatiseur", "50.00", 90, p4, clim));
    }

    /** Lie le compte Keycloak artisan1 (email artisan1@fixigo.tn) a son profil Professional. */
    private void linkKeycloakAccounts() {
        professionals.findAll().forEach(p -> {
            if ("Karim Plombier".equals(p.getName()) && (p.getUsername() == null || p.getUsername().isBlank())) {
                p.setUsername("artisan1");
                if (p.getEmail() == null) p.setEmail("artisan1@fixigo.tn");
                professionals.save(p);
            }
        });
    }

    private ServiceOffer offer(String title, String price, int minutes, Professional p, Category c) {
        return ServiceOffer.builder().title(title).price(new BigDecimal(price)).durationMinutes(minutes)
                .description(title + " - " + c.getName()).active(true).professional(p).category(c).build();
    }
}
