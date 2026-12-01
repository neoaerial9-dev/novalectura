package com.novalectura.api.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "imagenes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Imagen {

    @Id
    @Column(length = 60)
    private String nombre;

    @Column(nullable = false, length = 20)
    private String tipo;

    @Lob
    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] contenido;

    @Column(nullable = false)
    private Instant fechaSubida;
}
