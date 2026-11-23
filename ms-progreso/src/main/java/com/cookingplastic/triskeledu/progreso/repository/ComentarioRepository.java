package com.cookingplastic.triskeledu.progreso.repository;

import com.cookingplastic.triskeledu.progreso.model.Comentario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComentarioRepository extends JpaRepository<Comentario, String> {

    // D-16: del más nuevo al más antiguo
    List<Comentario> findByPuntoIdOrderByCreadoEnDesc(String puntoId);
}
