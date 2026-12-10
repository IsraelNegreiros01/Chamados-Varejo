package com.example.SIST25.Chamado_Emergencia.dtos;

import com.example.SIST25.Chamado_Emergencia.enums.NivelSuporte;

public class TransferenciaChamadoDTO {
    private Long novoTecnicoId;
    private NivelSuporte novoNivel;
    private String motivo;
    private Long usuarioId;

    public TransferenciaChamadoDTO() {}

    public Long getNovoTecnicoId() { return novoTecnicoId; }
    public void setNovoTecnicoId(Long novoTecnicoId) { this.novoTecnicoId = novoTecnicoId; }
    public NivelSuporte getNovoNivel() { return novoNivel; }
    public void setNovoNivel(NivelSuporte novoNivel) { this.novoNivel = novoNivel; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
}
