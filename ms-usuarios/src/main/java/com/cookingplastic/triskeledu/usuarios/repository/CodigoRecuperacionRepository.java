package com.cookingplastic.triskeledu.usuarios.repository;

import com.cookingplastic.triskeledu.usuarios.model.CodigoRecuperacion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodigoRecuperacionRepository extends JpaRepository<CodigoRecuperacion, Long> {

    // el último código pedido es el único que vale
    Optional<CodigoRecuperacion> findFirstByUsuarioIdOrderByIdDesc(String usuarioId);

    List<CodigoRecuperacion> findByUsuarioIdAndUsadoFalse(String usuarioId);
}