package com.tpo_api.haversack.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "usuario")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_user")
    private Long id;
    
    @Column(name = "email", unique = true, nullable = false)
    private String email;
    
    @JsonIgnore
    @Column(name = "contrasena", nullable = false)
    private String password;
    
    @Column(name = "nombre", nullable = false)
    private String nombre;
    
    @Column(name = "apellido", nullable = false)
    private String apellido;
    
    @Column(name = "username", unique = true)
    private String usuario;
    
    private String name;
    
    private String phone;
    
    @Embedded
    private Direccion direccion;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "rol")
    private Role role = Role.USER;

    @JsonIgnore
    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Cart cart;
    
    public enum Role {
        USER, ADMIN, SUPERADMIN
    }
}
