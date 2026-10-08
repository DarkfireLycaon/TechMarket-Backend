package com.galvan.inventarios.repositorio;
import com.galvan.inventarios.modelo.Historial;
import com.galvan.inventarios.modelo.Producto;
import com.galvan.inventarios.modelo.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HistorialRepositorio extends JpaRepository<Historial, Long> {
    // Busca los registros del usuario, ordenados por fecha, limitado a los últimos 3
    List<Historial> findByUsuarioOrderByFechaVisitaDesc(Usuario usuario);

    List<Historial> findTop3ByUsuarioOrderByFechaVisitaDesc(Usuario usuario);

    @Query("SELECT h.producto FROM Historial h WHERE h.usuario = :usuario ORDER BY h.fechaVisita DESC")
    List<Producto> findTopRecomendados(@Param("usuario") Usuario usuario);

    List<Historial> findTop50ByUsuarioIdOrderByFechaVisitaDesc(Long usuarioId);
}