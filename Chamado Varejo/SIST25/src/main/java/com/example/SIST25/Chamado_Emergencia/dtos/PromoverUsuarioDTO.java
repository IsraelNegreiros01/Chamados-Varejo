package com.example.SIST25.Chamado_Emergencia.dtos;

import com.example.SIST25.Chamado_Emergencia.enums.Perfil;

public class PromoverUsuarioDTO {
    private Perfil novoPerfil;

    public PromoverUsuarioDTO() {}

    public Perfil getNovoPerfil() { return novoPerfil; }
    public void setNovoPerfil(Perfil novoPerfil) { this.novoPerfil = novoPerfil; }
}
