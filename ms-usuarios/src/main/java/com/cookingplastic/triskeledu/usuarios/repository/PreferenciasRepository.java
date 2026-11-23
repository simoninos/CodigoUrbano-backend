package com.cookingplastic.triskeledu.usuarios.repository;

import com.cookingplastic.triskeledu.usuarios.model.Preferencias;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreferenciasRepository extends JpaRepository<Preferencias, String> {
}