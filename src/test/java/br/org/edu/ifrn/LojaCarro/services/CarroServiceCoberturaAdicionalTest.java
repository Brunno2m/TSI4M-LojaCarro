package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Testes de caminhos alternativos, validacoes e regras de estoque. */
@ExtendWith(MockitoExtension.class)
class CarroServiceCoberturaAdicionalTest {
    @Mock CarroRepository repositorio;
    CarroService service;

    @BeforeEach void preparar() {
        service = new CarroService();
        service.carroRepository = repositorio;
    }

    private Carro valido() {
        Carro c = new Carro();
        c.setId(4L); c.setMarca("Toyota"); c.setModelo("Corolla");
        c.setAno(2023); c.setAnoModelo(2024); c.setCor("Prata");
        c.setQuilometragem(25000L); c.setTipoCombustivel("FLEX");
        c.setTipoTransmissao("AUTOMATICO"); c.setPreco(90000.0);
        c.setDescricao("Sedan conservado"); c.setFotoPrincipal("IMG/foto.jpg");
        c.setSituacao("DISPONIVEL");
        return c;
    }

    private void rejeita(Runnable tarefa, HttpStatus status) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, tarefa::run);
        assertEquals(status, ex.getStatusCode());
    }

    @Test void cadastroNormalizaIdentificadorEStatusPadrao() {
        Carro c=valido(); c.setSituacao(null);
        when(repositorio.save(c)).thenReturn(c);
        assertSame(c,service.save(c));
        assertNull(c.getId());
        assertEquals("DISPONIVEL",c.getSituacao());
        verify(repositorio).save(c);
    }
    @Test void cadastroNuloEhRejeitado() {
        rejeita(()->service.save(null),HttpStatus.BAD_REQUEST);
        verifyNoInteractions(repositorio);
    }
    @Test void validaMarcaVazia() {
        Carro c=valido(); c.setMarca("   ");
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaModeloExcessivamenteLongo() {
        Carro c=valido(); c.setModelo("m".repeat(101));
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaCorNula() {
        Carro c=valido(); c.setCor(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaTipoCombustivelNulo() {
        Carro c=valido(); c.setTipoCombustivel(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaTransmissaoNula() {
        Carro c=valido(); c.setTipoTransmissao(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaDescricaoVazia() {
        Carro c=valido(); c.setDescricao(" ");
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaFotoAusente() {
        Carro c=valido(); c.setFotoPrincipal(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaAnoDeFabricacao() {
        Carro c=valido(); c.setAno(1800);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
        c.setAno(2101);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaAnoModelo() {
        Carro c=valido(); c.setAnoModelo(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
        c.setAnoModelo(1800);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaQuilometragem() {
        Carro c=valido(); c.setQuilometragem(null);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
        c.setQuilometragem(-1L);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaPrecoNegativoOuZero() {
        Carro c=valido(); c.setPreco(0);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
        c.setPreco(-1);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaPrecoNaoFinitoEExcessivo() {
        Carro c=spy(valido()); doReturn(Double.NaN).when(c).getPreco();
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
        Carro caro=valido(); caro.setPreco(10000000000.0);
        rejeita(()->service.save(caro),HttpStatus.BAD_REQUEST);
    }
    @Test void validaPrecisaoDePreco() {
        Carro c=valido(); c.setPreco(123.456);
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void validaSituacaoDesconhecida() {
        Carro c=valido(); c.setSituacao("RESERVADO");
        rejeita(()->service.save(c),HttpStatus.BAD_REQUEST);
    }
    @Test void atualizarNuloEhRejeitado() {
        rejeita(()->service.update(null),HttpStatus.BAD_REQUEST);
    }
    @Test void atualizarSemFotoPreservaFotoAntiga() {
        Carro anterior=valido();
        Carro novo=valido(); novo.setModelo("Corolla Cross"); novo.setFotoPrincipal(null);
        when(repositorio.findById(4L)).thenReturn(Optional.of(anterior));
        when(repositorio.save(anterior)).thenReturn(anterior);
        assertSame(anterior,service.update(novo));
        assertEquals("IMG/foto.jpg",anterior.getFotoPrincipal());
        assertEquals("Corolla Cross",anterior.getModelo());
    }
    @Test void atualizarComFotoSubstituiCaminho() {
        Carro anterior=valido(),novo=valido(); novo.setFotoPrincipal("IMG/nova.jpg");
        when(repositorio.findById(4L)).thenReturn(Optional.of(anterior));
        when(repositorio.save(anterior)).thenReturn(anterior);
        service.update(novo);
        assertEquals("IMG/nova.jpg",anterior.getFotoPrincipal());
    }
    @Test void atualizarVeiculoAusenteRetorna404() {
        when(repositorio.findById(4L)).thenReturn(Optional.empty());
        rejeita(()->service.update(valido()),HttpStatus.NOT_FOUND);
    }
    @Test void desativacaoEhLogica() {
        Carro c=valido();
        when(repositorio.findById(4L)).thenReturn(Optional.of(c));
        service.deleteById(4L);
        assertEquals("INATIVO",c.getSituacao());
        verify(repositorio).save(c);
        verify(repositorio,never()).delete(any(Carro.class));
    }
    @Test void marcarVendido() {
        Carro c=valido();
        when(repositorio.findById(4L)).thenReturn(Optional.of(c));
        when(repositorio.save(c)).thenReturn(c);
        assertSame(c,service.marcarComoVendido(4L));
        assertEquals("VENDIDO",c.getSituacao());
    }
    @Test void buscarPorIdRejeitaIdentificadoresInvalidos() {
        rejeita(()->service.findById(0L),HttpStatus.BAD_REQUEST);
        rejeita(()->service.findById(null),HttpStatus.BAD_REQUEST);
    }
    @Test void listagemCompletaDelegaAoRepositorio() {
        when(repositorio.findAll()).thenReturn(List.of(valido()));
        assertEquals(1,service.findAll().size());
    }
    @Test void listaSomenteCarrosDisponiveis() {
        Carro ativo=valido(),vendido=valido(); vendido.setSituacao("VENDIDO");
        when(repositorio.findAll()).thenReturn(List.of(ativo,vendido));
        assertEquals(List.of(ativo),service.listarDisponiveis());
    }
    @Test void buscarModeloIgnoraMaiusculas() {
        when(repositorio.findAll()).thenReturn(List.of(valido()));
        assertTrue(service.findByModelo("  COROLLA ").isPresent());
    }
    @Test void buscaModeloDuplicadoEhAmbigua() {
        when(repositorio.findAll()).thenReturn(List.of(valido(),valido()));
        rejeita(()->service.findByModelo("Corolla"),HttpStatus.CONFLICT);
    }
    @Test void buscarModeloVazioEhRejeitado() {
        rejeita(()->service.findByModelo("   "),HttpStatus.BAD_REQUEST);
    }
    @Test void legadoNaoPermiteCadastroIncompleto() {
        rejeita(()->service.saveFromLegacy("Civic",50000),HttpStatus.BAD_REQUEST);
    }
    @Test void edicaoPorModeloAtualizaPreco() {
        Carro c=valido();
        when(repositorio.findAll()).thenReturn(List.of(c));
        when(repositorio.save(c)).thenReturn(c);
        assertSame(c,service.updateByModelo("Corolla",91000.0));
        assertEquals(91000.0,c.getPreco());
    }
    @Test void desativacaoPorModelo() {
        Carro c=valido();
        when(repositorio.findAll()).thenReturn(List.of(c));
        when(repositorio.save(c)).thenReturn(c);
        assertSame(c,service.deleteByModelo("Corolla"));
        assertEquals("INATIVO",c.getSituacao());
    }
    @Test void filtroPorAtributos() {
        Carro c=valido();
        when(repositorio.findAll()).thenReturn(List.of(c));
        assertEquals(1,service.filtrar("TOY","roll",80000.0,100000.0,2024).size());
        assertTrue(service.filtrar("Honda",null,null,null,null).isEmpty());
        assertTrue(service.filtrar(null,null,95000.0,null,null).isEmpty());
        assertTrue(service.filtrar(null,null,null,80000.0,null).isEmpty());
        assertTrue(service.filtrar(null,null,null,null,2025).isEmpty());
    }
    @Test void filtroValidaIntervalosDePreco() {
        rejeita(()->service.filtrar(null,null,-1.0,null,null),HttpStatus.BAD_REQUEST);
        rejeita(()->service.filtrar(null,null,null,-1.0,null),HttpStatus.BAD_REQUEST);
        rejeita(()->service.filtrar(null,null,100.0,99.0,null),HttpStatus.BAD_REQUEST);
        rejeita(()->service.filtrar(null,null,Double.POSITIVE_INFINITY,null,null),HttpStatus.BAD_REQUEST);
    }
}
