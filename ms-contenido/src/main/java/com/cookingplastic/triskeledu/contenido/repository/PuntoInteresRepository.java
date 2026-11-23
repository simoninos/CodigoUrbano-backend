package com.cookingplastic.triskeledu.contenido.repository;

import com.cookingplastic.triskeledu.contenido.model.PuntoInteres;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PuntoInteresRepository extends JpaRepository<PuntoInteres, String> {

    List<PuntoInteres> findAllByOrderByNombreAsc();

    Optional<PuntoInteres> findByCodigoQr(String codigoQr);

    boolean existsByCodigoQr(String codigoQr);

    // RN-20: el punto que ya tiene esta cápsula, si hay alguno
    Optional<PuntoInteres> findByCapsulaId(String capsulaId);

    // ADM-08: los QR son TRISKEL-PI-NNN; el siguiente número parte del mayor que ya existe
    @Query("select p.codigoQr from PuntoInteres p where p.codigoQr like 'TRISKEL-PI-%'")
    List<String> codigosQr();
}
