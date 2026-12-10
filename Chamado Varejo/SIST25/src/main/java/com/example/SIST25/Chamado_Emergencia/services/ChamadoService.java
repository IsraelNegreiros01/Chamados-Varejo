package com.example.SIST25.Chamado_Emergencia.services;

import com.example.SIST25.Chamado_Emergencia.dtos.ChamadoCriacaoDTO;
import com.example.SIST25.Chamado_Emergencia.dtos.ChamadoAtualizacaoDTO;
import com.example.SIST25.Chamado_Emergencia.dtos.ChamadoEscalonamentoDTO;
import com.example.SIST25.Chamado_Emergencia.dtos.EncerramentoChamadoDTO;
import com.example.SIST25.Chamado_Emergencia.dtos.ChamadoTransferenciaDTO;
import com.example.SIST25.Chamado_Emergencia.enums.*;
import com.example.SIST25.Chamado_Emergencia.models.*;
import com.example.SIST25.Chamado_Emergencia.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class ChamadoService {

    @Autowired private ChamadoRepository chamadoRepository;
    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private HistoricoChamadoRepository historicoRepository;

    @Transactional
    public Chamado transferirChamado(Long chamadoId, ChamadoTransferenciaDTO dto) {
        if (dto == null) {
            throw new RuntimeException("Dados da transferência não informados.");
        }
        if (dto.getNovoResponsavelId() == null) {
            throw new RuntimeException("Técnico de destino não informado.");
        }
        if (dto.getUsuarioExecutorId() == null) {
            throw new RuntimeException("Usuário executor não informado.");
        }

        Chamado chamado = chamadoRepository.findById(chamadoId)
                .orElseThrow(() -> new RuntimeException("Chamado não encontrado."));

        Usuario novoResponsavel = usuarioRepository.findById(dto.getNovoResponsavelId())
                .orElseThrow(() -> new RuntimeException("Técnico de destino não encontrado."));

        Usuario executor = usuarioRepository.findById(dto.getUsuarioExecutorId())
                .orElseThrow(() -> new RuntimeException("Usuário executor não encontrado."));

        if (novoResponsavel.getPerfil() == Perfil.SOLICITANTE) {
            throw new RuntimeException("Não é possível transferir um chamado para um usuário Solicitante.");
        }

        String responsavelAnterior = chamado.getTecnicoAtribuido() != null
                ? chamado.getTecnicoAtribuido().getNome()
                : "Sem responsável";

        chamado.setTecnicoAtribuido(novoResponsavel);
        if (chamado.getStatus() == StatusChamado.NOVO) {
            chamado.setStatus(StatusChamado.EM_ATENDIMENTO);
        }

        HistoricoChamado historico = new HistoricoChamado();
        historico.setChamado(chamado);
        historico.setUsuario(executor);
        historico.setAcao("TRANSFERENCIA");
        historico.setMotivo("Transferência de responsável");
        String descricao = String.format(
                "Chamado transferido de [%s] para [%s]. Motivo: %s",
                responsavelAnterior,
                novoResponsavel.getNome(),
                dto.getMotivo() != null && !dto.getMotivo().isBlank()
                        ? dto.getMotivo()
                        : "Não informado"
        );
        historico.setObservacao(descricao);

        historicoRepository.save(historico);
        return chamadoRepository.save(chamado);
    }

    public List<Chamado> listarTodos() {
        return chamadoRepository.findAll();
    }

    public List<Chamado> listarTodos(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        if (usuario.getPerfil() == Perfil.SOLICITANTE) {
            return chamadoRepository.findBySolicitanteId(usuarioId);
        }
        return chamadoRepository.findAll();
    }

    public Chamado buscarPorId(Long id, Long usuarioId) {
        Chamado chamado = buscarPorId(id);
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        if (usuario.getPerfil() == Perfil.SOLICITANTE
                && !chamado.getSolicitante().getId().equals(usuarioId)) {
            throw new AccessDeniedException("Você não pode consultar este chamado.");
        }
        return chamado;
    }

    public Chamado buscarPorId(Long id) {
        return chamadoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Chamado não encontrado com o ID: " + id));
    }

    @Transactional
    public Chamado criarChamado(ChamadoCriacaoDTO dto) {
        Usuario solicitante = usuarioRepository.findById(dto.getSolicitanteId())
                .orElseThrow(() -> new RuntimeException("Solicitante não encontrado"));
        Unidade unidade = solicitante.getPerfil() == Perfil.SOLICITANTE
                ? solicitante.getUnidade()
                : unidadeRepository.findById(dto.getUnidadeId())
                        .orElseThrow(() -> new RuntimeException("Unidade não encontrada"));
        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new RuntimeException("Categoria não encontrada"));

        Chamado chamado = new Chamado();
        chamado.setTitulo(dto.getTitulo());
        chamado.setDescricao(dto.getDescricao());
        chamado.setTipo(dto.getTipo());
        chamado.setImpacto(dto.getImpacto());
        chamado.setUrgencia(dto.getUrgencia());
        chamado.setUnidade(unidade);
        chamado.setCategoria(categoria);
        chamado.setSolicitante(solicitante);
        chamado.setSuporteRemoto(dto.getSuporteRemoto());
        chamado.setStatus(StatusChamado.NOVO);

        Prioridade prioridade = calcularPrioridade(dto.getImpacto(), dto.getUrgencia(), categoria, unidade);
        chamado.setPrioridade(prioridade);
        chamado.setPrazoLimiteSLA(calcularPrazoSLA(prioridade));

        NivelSuporte nivelDestino = determinarNivelSuporte(
                dto.getImpacto(),
                dto.getUrgencia(),
                prioridade,
                dto.getTitulo(),
                dto.getDescricao()
        );
        chamado.setNivelSuporte(nivelDestino);

        Usuario tecnicoDirecionado = selecionarTecnicoAutomaticamente(nivelDestino, unidade.getId()).orElse(null);
        chamado.setTecnicoAtribuido(tecnicoDirecionado);

        Chamado chamadoSalvo = chamadoRepository.save(chamado);

        String resumoDirecionamento = tecnicoDirecionado != null
                ? String.format(
                        "Chamado aberto e direcionado automaticamente para [%s] (%s) — Impacto: %s, Urgência: %s, Prioridade: %s.",
                        tecnicoDirecionado.getNome(),
                        nivelDestino,
                        dto.getImpacto(),
                        dto.getUrgencia(),
                        prioridade
                )
                : String.format(
                        "Chamado aberto e direcionado para a fila %s (nenhum técnico disponível no momento) — Impacto: %s, Urgência: %s, Prioridade: %s.",
                        nivelDestino,
                        dto.getImpacto(),
                        dto.getUrgencia(),
                        prioridade
                );

        registrarHistorico(chamadoSalvo, solicitante, "CRIACAO", resumoDirecionamento, null, nivelDestino);

        return chamadoSalvo;
    }

    @Transactional
    public Chamado escalarChamado(Long id, ChamadoEscalonamentoDTO dto) {
        validarTecnico(dto.getUsuarioId());
        Chamado chamado = buscarPorId(id);
        Usuario usuario = usuarioRepository.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        NivelSuporte nivelOrigem = chamado.getNivelSuporte();
        chamado.setNivelSuporte(dto.getNovoNivel());
        chamado.setStatus(StatusChamado.ESCALADO);
        Usuario novoTecnico = selecionarTecnicoAutomaticamente(dto.getNovoNivel(), chamado.getUnidade().getId()).orElse(null);
        chamado.setTecnicoAtribuido(novoTecnico);

        Chamado chamadoSalvo = chamadoRepository.save(chamado);
        String detalheEscalonamento = novoTecnico != null
                ? dto.getMotivo() + " | Direcionado automaticamente para: " + novoTecnico.getNome() + " (" + dto.getNovoNivel() + ")"
                : dto.getMotivo();
        registrarHistorico(chamadoSalvo, usuario, "ESCALONAMENTO", detalheEscalonamento, nivelOrigem, dto.getNovoNivel());

        return chamadoSalvo;
    }

    @Transactional
    public Chamado encerrarChamado(Long id, EncerramentoChamadoDTO dto) {
        validarTecnico(dto.getUsuarioId());
        Chamado chamado = buscarPorId(id);
        Usuario usuario = usuarioRepository.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        if (dto.getSolucao() == null || dto.getSolucao().trim().isEmpty()) {
            throw new IllegalArgumentException("Erro: É obrigatório registrar a solução antes de encerrar o chamado.");
        }

        chamado.setSolucaoRegistrada(dto.getSolucao());
        chamado.setStatus(StatusChamado.FECHADO);
        chamado.setDataEnvolvimento(LocalDateTime.now());

        Chamado chamadoSalvo = chamadoRepository.save(chamado);
        registrarHistorico(chamadoSalvo, usuario, "ENCERRAMENTO", "Solução: " + dto.getSolucao(), null, null);

        return chamadoSalvo;
    }

    @Transactional
    public Chamado atualizarChamado(Long id, ChamadoAtualizacaoDTO dto) {
        validarTecnico(dto.getUsuarioId());
        Chamado chamado = buscarPorId(id);
        Usuario usuario = usuarioRepository.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        String solucao = dto.getSolucao() == null ? "" : dto.getSolucao().trim();
        StatusChamado novoStatus = dto.getStatus();
        if (novoStatus == null) {
            throw new IllegalArgumentException("O status do chamado é obrigatório.");
        }
        if ((novoStatus == StatusChamado.RESOLVIDO || novoStatus == StatusChamado.FECHADO)
                && solucao.isEmpty()) {
            throw new IllegalArgumentException("Registre a solução antes de resolver ou encerrar o chamado.");
        }

        NivelSuporte nivelAnterior = chamado.getNivelSuporte();
        if (dto.getNovoNivel() != null && dto.getNovoNivel() != nivelAnterior) {
            chamado.setNivelSuporte(dto.getNovoNivel());
            Usuario tecnicoNivel = selecionarTecnicoAutomaticamente(dto.getNovoNivel(), chamado.getUnidade().getId()).orElse(null);
            chamado.setTecnicoAtribuido(tecnicoNivel);
            String msgEscalonamento = "Chamado escalonado de " + nivelAnterior + " para " + dto.getNovoNivel()
                    + (tecnicoNivel != null ? " e direcionado para " + tecnicoNivel.getNome() : "");
            registrarHistorico(chamado, usuario, "ESCALONAMENTO",
                    msgEscalonamento,
                    nivelAnterior, dto.getNovoNivel());
        }

        if (chamado.getStatus() != novoStatus) {
            StatusChamado statusAnterior = chamado.getStatus();
            chamado.setStatus(novoStatus);
            registrarHistorico(chamado, usuario, "ATUALIZACAO",
                    "Status alterado de " + statusAnterior + " para " + novoStatus, null, null);
        }
        if (!solucao.isEmpty() && !solucao.equals(chamado.getSolucaoRegistrada())) {
            chamado.setSolucaoRegistrada(solucao);
            registrarHistorico(chamado, usuario, "SOLUCAO", "Solução: " + solucao, null, null);
        }
        if (dto.getSuporteRemoto() != null
                && !dto.getSuporteRemoto().equals(chamado.getSuporteRemoto())) {
            chamado.setSuporteRemoto(dto.getSuporteRemoto());
            registrarHistorico(chamado, usuario, "SUPORTE_REMOTO",
                    dto.getSuporteRemoto() ? "Suporte remoto autorizado." : "Suporte remoto desativado.",
                    null, null);
        }

        return chamadoRepository.save(chamado);
    }

    private void validarTecnico(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        if (usuario.getPerfil() == Perfil.SOLICITANTE) {
            throw new AccessDeniedException("Somente a equipe de suporte pode alterar chamados.");
        }
    }

    /**
     * Define o nível de suporte (N1, N2 ou N3) de acordo com o grau (urgência/prioridade),
     * o impacto da situação e a recorrência do problema.
     */
    private NivelSuporte determinarNivelSuporte(
            Impacto impacto,
            Urgencia urgencia,
            Prioridade prioridade,
            String titulo,
            String descricao
    ) {
        String texto = ((titulo != null ? titulo : "") + " " + (descricao != null ? descricao : "")).toLowerCase();
        boolean recorrenteOuCritico = texto.contains("recorrente")
                || texto.contains("reincidente")
                || texto.contains("causa raiz")
                || texto.contains("parada geral");

        if (recorrenteOuCritico || (impacto == Impacto.ALTO && urgencia == Urgencia.ALTA)) {
            return NivelSuporte.N3;
        }

        if (impacto == Impacto.ALTO
                || urgencia == Urgencia.ALTA
                || prioridade == Prioridade.CRITICA
                || prioridade == Prioridade.ALTA) {
            return NivelSuporte.N2;
        }

        return NivelSuporte.N1;
    }

    /**
     * Seleciona automaticamente o técnico ativo do nível correspondente,
     * priorizando técnicos da mesma unidade e com menor carga de chamados em aberto.
     */
    private Optional<Usuario> selecionarTecnicoAutomaticamente(NivelSuporte nivel, Long unidadeId) {
        List<Perfil> ordemPerfis = switch (nivel) {
            case N3 -> List.of(Perfil.TECNICO_N3, Perfil.ADMINISTRADOR, Perfil.TECNICO_N2);
            case N2 -> List.of(Perfil.TECNICO_N2, Perfil.TECNICO_N3, Perfil.TECNICO_N1);
            case N1 -> List.of(Perfil.TECNICO_N1, Perfil.TECNICO_N2);
        };

        List<StatusChamado> statusEncerrados = List.of(StatusChamado.RESOLVIDO, StatusChamado.FECHADO);

        for (Perfil perfil : ordemPerfis) {
            List<Usuario> candidatos = unidadeId != null
                    ? usuarioRepository.findByPerfilAndUnidadeIdAndAtivoTrue(perfil, unidadeId)
                    : List.of();

            if (candidatos.isEmpty()) {
                candidatos = usuarioRepository.findByPerfilAndAtivoTrue(perfil);
            }

            if (!candidatos.isEmpty()) {
                return candidatos.stream()
                        .min(Comparator.comparingLong(u ->
                                chamadoRepository.countByTecnicoAtribuidoIdAndStatusNotIn(u.getId(), statusEncerrados)
                        ));
            }
        }

        return Optional.empty();
    }

    private Prioridade calcularPrioridade(Impacto impacto, Urgencia urgencia, Categoria categoria, Unidade unidade) {
       if (impacto == Impacto.BAIXO && urgencia == Urgencia.BAIXA) {
            return Prioridade.BAIXA;
        }

        if (unidade.getTipo() == TipoUnidade.LOJA && categoria != null) {
            String catNome = categoria.getNome().toUpperCase();
            if (catNome.contains("PDV") || catNome.contains("INTERNET")) {
                LocalTime agora = LocalTime.now();
                if (!agora.isBefore(LocalTime.of(8, 0)) && !agora.isAfter(LocalTime.of(22, 0))) {
                    return Prioridade.CRITICA;
                }
            }
        }

        if (impacto == Impacto.ALTO && urgencia == Urgencia.ALTA) return Prioridade.CRITICA;
        if ((impacto == Impacto.ALTO && urgencia == Urgencia.MEDIA) || (impacto == Impacto.MEDIO && urgencia == Urgencia.ALTA)) return Prioridade.ALTA;
        if (impacto == Impacto.BAIXO && urgencia == Urgencia.BAIXA) return Prioridade.BAIXA;
        return Prioridade.MEDIA;
    }

    private LocalDateTime calcularPrazoSLA(Prioridade prioridade) {
        LocalDateTime agora = LocalDateTime.now();
        return switch (prioridade) {
            case CRITICA -> agora.plusHours(2);
            case ALTA    -> agora.plusHours(8);
            case MEDIA   -> agora.plusHours(24);
            case BAIXA   -> agora.plusHours(48);
        };
    }

    private void registrarHistorico(Chamado chamado, Usuario usuario, String acao, String observacao, NivelSuporte origem, NivelSuporte destino) {
        HistoricoChamado hist = new HistoricoChamado();
        hist.setChamado(chamado);
        hist.setUsuario(usuario);
        hist.setAcao(acao);
        hist.setMotivo(observacao == null || observacao.isBlank() ? acao : observacao);
        hist.setObservacao(observacao);
        hist.setNivelOrigem(origem);
        hist.setNivelDestino(destino);
        historicoRepository.save(hist);
    }
}
