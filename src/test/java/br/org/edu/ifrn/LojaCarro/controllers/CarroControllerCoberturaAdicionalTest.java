package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.LogOperacao;
import br.org.edu.ifrn.LojaCarro.services.CarroService;
import br.org.edu.ifrn.LojaCarro.services.ImagemService;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarCarro;
import br.org.edu.ifrn.LojaCarro.repository.LogOperacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarroControllerCoberturaAdicionalTest {
    @Mock CarroService carros;
    @Mock ImagemService imagens;
    @Mock EnviarCarro auditoria;
    @Mock LogOperacaoRepository logs;
    CarroController controller;
    Jwt admin;
    Jwt cliente;
    MockMultipartFile foto;

    @BeforeEach void preparar() {
        controller = new CarroController(carros, imagens, auditoria, logs);
        admin = token("ADMIN","42");
        cliente = token("CLIENTE","9");
        foto = new MockMultipartFile("foto","carro.png","image/png",new byte[]{1,2,3});
    }
    private Jwt token(String perfil,String subject) {
        return Jwt.withTokenValue("token-ficticio")
                .header("alg","HS256").subject(subject)
                .claim("perfil",perfil).claim("nome","Pessoa Teste").build();
    }
    private Carro carro() {
        Carro c=new Carro(); c.setId(4L); c.setMarca("Toyota"); c.setModelo("Corolla");
        c.setAno(2024); c.setPreco(100000.0); c.setSituacao("DISPONIVEL");
        c.setFotoPrincipal("IMG/1234.png"); return c;
    }
    private void rejeita(int esperado,Runnable operacao) {
        var erro=assertThrows(ResponseStatusException.class,operacao::run);
        assertEquals(esperado,erro.getStatusCode().value());
    }

    @Test void catalogoComFiltrosRepasseAoService() {
        when(carros.filtrar("Toyota","Corolla",50000.0,150000.0,2024))
            .thenReturn(List.of(carro()));
        assertEquals(1,controller.pesquisarTodosCarros("Toyota","Corolla",50000.0,150000.0,2024).getBody().size());
    }
    @Test void catalogoNaoMostraVendido() {
        Carro c=carro(); c.setSituacao("VENDIDO");
        when(carros.findById(4L)).thenReturn(Optional.of(c));
        rejeita(404,()->controller.pesquisarCarroPorId(4L));
    }
    @Test void fotoPublicaRespondeComMimeCorretoENosniff() {
        Carro c=carro();
        when(carros.findById(4L)).thenReturn(Optional.of(c));
        when(imagens.tipo(c.getFotoPrincipal())).thenReturn(MediaType.IMAGE_PNG);
        when(imagens.carregar(c.getFotoPrincipal())).thenReturn(new ByteArrayResource(new byte[]{1}));
        var resposta=controller.foto(4L);
        assertEquals(MediaType.IMAGE_PNG,resposta.getHeaders().getContentType());
        assertEquals("nosniff",resposta.getHeaders().getFirst("X-Content-Type-Options"));
        assertNotNull(resposta.getBody());
    }
    @Test void listarAdministrativoSomenteComJwtAdmin() {
        when(carros.findAll()).thenReturn(List.of(carro()));
        assertEquals(1,controller.listarAdministrativo(admin).size());
        rejeita(403,()->controller.listarAdministrativo(cliente));
        rejeita(401,()->controller.listarAdministrativo(null));
    }
    @Test void detalhesAdministrativosMostramVeiculoVendido() {
        Carro c=carro(); c.setSituacao("VENDIDO");
        when(carros.findById(4L)).thenReturn(Optional.of(c));
        assertSame(c,controller.detalhesAdministrativos(4L,admin));
    }
    @Test void fotoAdministrativaExigePermissao() {
        rejeita(403,()->controller.fotoAdministrativa(4L,cliente));
        verifyNoInteractions(imagens);
    }
    @Test void fotoAdministrativaMostraMesmoVeiculoInativo() {
        Carro c=carro(); c.setSituacao("INATIVO");
        when(carros.findById(4L)).thenReturn(Optional.of(c));
        when(imagens.tipo(c.getFotoPrincipal())).thenReturn(MediaType.IMAGE_PNG);
        when(imagens.carregar(c.getFotoPrincipal())).thenReturn(new ByteArrayResource(new byte[]{1}));
        assertNotNull(controller.fotoAdministrativa(4L,admin).getBody());
    }
    @Test void salvarFalhandoDescartaFotografiaNova() {
        Carro c=carro();
        when(imagens.salvar(foto)).thenReturn("IMG/nova.png");
        when(carros.save(c)).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,"Inválido"));
        rejeita(400,()->controller.salvarCarro(c,foto,admin));
        verify(imagens).apagarNovoArquivo("IMG/nova.png");
    }
    @Test void atualizarSemFotoMantemArquivoAntigo() {
        Carro antigo=carro(),dados=carro(); dados.setModelo("Corolla Cross");
        when(carros.findById(4L)).thenReturn(Optional.of(antigo));
        when(imagens.carregar("IMG/1234.png")).thenReturn(new ByteArrayResource(new byte[]{1}));
        when(carros.update(dados)).thenReturn(antigo);
        assertEquals(200,controller.atualizarCarro(4L,dados,null,admin).getStatusCode().value());
        assertNull(dados.getFotoPrincipal());
        verify(imagens).carregar("IMG/1234.png");
        verify(imagens,never()).salvar(any());
    }
    @Test void atualizarComFotoSalvaNovoArquivo() {
        Carro antigo=carro(),dados=carro();
        when(carros.findById(4L)).thenReturn(Optional.of(antigo));
        when(imagens.salvar(foto)).thenReturn("IMG/nova.png");
        when(carros.update(dados)).thenReturn(dados);
        controller.atualizarCarro(4L,dados,foto,admin);
        assertEquals("IMG/nova.png",dados.getFotoPrincipal());
        verify(imagens,never()).carregar(anyString());
    }
    @Test void falhaAoAtualizarComFotoNovaRemoveArquivoNovo() {
        Carro antigo=carro(),dados=carro();
        when(carros.findById(4L)).thenReturn(Optional.of(antigo));
        when(imagens.salvar(foto)).thenReturn("IMG/nova.png");
        when(carros.update(dados)).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,"Inválido"));
        rejeita(400,()->controller.atualizarCarro(4L,dados,foto,admin));
        verify(imagens).apagarNovoArquivo("IMG/nova.png");
    }
    @Test void atualizacaoProibidaAoCliente() {
        rejeita(403,()->controller.atualizarCarro(4L,carro(),null,cliente));
        verifyNoInteractions(carros,imagens);
    }
    @Test void adminPodeMarcarComoVendido() {
        Carro c=carro(); c.setSituacao("VENDIDO");
        when(carros.marcarComoVendido(4L)).thenReturn(c);
        assertSame(c,controller.marcarComoVendido(4L,admin));
        verify(carros).marcarComoVendido(4L);
    }
    @Test void clienteNaoPodeVender() {
        rejeita(403,()->controller.marcarComoVendido(4L,cliente));
        verifyNoInteractions(carros);
    }
    @Test void auditarFalhaMensageriaNaoReverteVenda() {
        Carro c=carro();
        when(carros.marcarComoVendido(4L)).thenReturn(c);
        doThrow(new RuntimeException("RabbitMQ fora do ar")).when(auditoria).enviar(any(br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO.class));
        assertSame(c,controller.marcarComoVendido(4L,admin));
    }
    @Test void listaLogsDoAdministrador() {
        when(logs.findAllByOrderByDataHoraDesc()).thenReturn(List.of(new LogOperacao()));
        assertEquals(1,controller.listarLogsOperacoes(admin).size());
        rejeita(403,()->controller.listarLogsOperacoes(cliente));
    }
    @Test void tokenComSubjectInvalidoEhRejeitado() {
        rejeita(401,()->controller.listarAdministrativo(token("ADMIN","texto")));
        rejeita(401,()->controller.listarAdministrativo(token("ADMIN","0")));
    }
    @Test void atualizarVeiculoInexistenteRetorna404() {
        when(carros.findById(4L)).thenReturn(Optional.empty());
        rejeita(404,()->controller.atualizarCarro(4L,carro(),null,admin));
    }
}
