package com.example.SIST25.Chamado_Emergencia.dtos;

public class ChamadoTransferenciaDTO {
    private Long novoResponsavelId;
    private Long usuarioExecutorId;
    private String motivo;

    public Long getNovoResponsavelId() { return novoResponsavelId; }
    public void setNovoResponsavelId(Long novoResponsavelId) { this.novoResponsavelId = novoResponsavelId; }
    public Long getUsuarioExecutorId() { return usuarioExecutorId; }
    public void setUsuarioExecutorId(Long usuarioExecutorId) { this.usuarioExecutorId = usuarioExecutorId; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
}
