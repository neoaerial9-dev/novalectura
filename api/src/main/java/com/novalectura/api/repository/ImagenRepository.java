package com.novalectura.api.repository;

import com.novalectura.api.model.Imagen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ImagenRepository extends JpaRepository<Imagen, String> {

    @Query("select i.nombre from Imagen i where i.fechaSubida < :limite")
    List<String> findNombresSubidosAntesDe(@Param("limite") Instant limite);
}
