package com.edutrack.modules.usuario.repository;

import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface CodigoVerificacionRepository extends JpaRepository<CodigoVerificacion, Long> {

    Optional<CodigoVerificacion> findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(
            String email, String tipo);

    @Modifying
    @Transactional  
    @Query("UPDATE CodigoVerificacion c SET c.usado = true " +
        "WHERE c.email = :email AND c.tipo = :tipo AND c.usado = false")
    void invalidarCodigos(@Param("email") String email, @Param("tipo") String tipo);

    List<CodigoVerificacion> findByEmail(String email);
}