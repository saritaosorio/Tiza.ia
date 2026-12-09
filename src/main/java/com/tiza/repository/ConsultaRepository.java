package com.tiza.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tiza.model.entity.Consulta;

public interface ConsultaRepository extends JpaRepository<Consulta, Long> {

    List<Consulta> findByUsuarioIdOrderByFechaCreacionDesc(Long usuarioId);
}
