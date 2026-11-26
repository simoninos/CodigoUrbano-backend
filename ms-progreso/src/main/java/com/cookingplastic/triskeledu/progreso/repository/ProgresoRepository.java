package com.cookingplastic.triskeledu.progreso.repository;

import com.cookingplastic.triskeledu.progreso.model.ProgresoPunto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgresoRepository extends JpaRepository<ProgresoPunto, String> {

    List<ProgresoPunto> findByUsuarioIdOrderByEscaneadoEnDesc(String usuarioId);

    Optional<ProgresoPunto> findByUsuarioIdAndPuntoId(String usuarioId, String puntoId);

    // RN-30: ms-contenido pregunta esto antes de eliminar un punto
    boolean existsByPuntoId(String puntoId);

    // P17-B: veces que la cápsula del punto se vio completa
    long countByPuntoIdAndCapsulaVistaEnIsNotNull(String puntoId);

    // SEG-02: los escaneos marcados para revisión, del más nuevo al más antiguo
    List<ProgresoPunto> findBySospechaIsNotNullOrderByEscaneadoEnDesc();
}
