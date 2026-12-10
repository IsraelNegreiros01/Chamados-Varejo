package com.example.SIST25.Chamado_Emergencia.repositories;

import com.example.SIST25.Chamado_Emergencia.enums.Perfil;
import com.example.SIST25.Chamado_Emergencia.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Usuario> findByPerfil(Perfil perfil);
    List<Usuario> findByPerfilAndAtivoTrue(Perfil perfil);
    List<Usuario> findByPerfilAndUnidadeIdAndAtivoTrue(Perfil perfil, Long unidadeId);
}
