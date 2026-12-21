package tn.fixigo.catalogueservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "professionals")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Professional {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String city;

    @Column(nullable = false, length = 20)
    private String status; // PENDING, APPROVED, REJECTED

    private String phone;
    private String email;

    /** Nom d'utilisateur Keycloak (preferred_username) lie a cet artisan, ex. artisan1 */
    @Column(unique = true, length = 100)
    private String username;
    @Column(length = 1000)
    private String bio;
}
