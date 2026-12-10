package com.example.SIST25.Chamado_Emergencia.dtos;

import com.example.SIST25.Chamado_Emergencia.enums.Perfil;

public class PromocaoUsuarioDTO {
    private Long executorId;
    private Perfil novoPerfil;

    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public Perfil getNovoPerfil() { return novoPerfil; }
    public void setNovoPerfil(Perfil novoPerfil) { this.novoPerfil = novoPerfil; }
}
