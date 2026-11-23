package com.cookingplastic.triskeledu.contenido.repository;

import com.cookingplastic.triskeledu.contenido.model.Capsula;
import com.cookingplastic.triskeledu.contenido.model.Enums.EstadoCapsula;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data genera la implementación: save, findById, findAll, deleteById y estas consultas por nombre
public interface CapsulaRepository extends JpaRepository<Capsula, String> {

    List<Capsula> findByCreadorIdOrderByCreadaEnDesc(String creadorId);

    List<Capsula> findByEstadoOrderByTituloAsc(EstadoCapsula estado);
}
