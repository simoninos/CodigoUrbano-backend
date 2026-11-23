package com.cookingplastic.triskeledu.usuarios.repository;

import com.cookingplastic.triskeledu.usuarios.model.Enums.EstadoSolicitud;
import com.cookingplastic.triskeledu.usuarios.model.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, String> {

    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    // el username es único sin importar mayúsculas: "Camila" choca con "camila"
    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, String id);

    // P22: las solicitudes pendientes, la más antigua primero
    List<Usuario> findBySolicitudCreadorOrderBySolicitadoEnAsc(EstadoSolicitud estado);
}