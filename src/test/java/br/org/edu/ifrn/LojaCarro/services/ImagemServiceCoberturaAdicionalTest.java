package br.org.edu.ifrn.LojaCarro.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Exercita arquivos reais SOMENTE em pasta temporaria isolada. */
class ImagemServiceCoberturaAdicionalTest {
    @TempDir Path pasta;
    ImagemService imagens;

    @BeforeEach void preparar() {
        imagens = new ImagemService(pasta.toString());
    }
    private byte[] pngValido() throws IOException {
        BufferedImage imagem = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(imagem,"png",saida));
        return saida.toByteArray();
    }
    private MockMultipartFile foto(byte[] bytes) {
        return new MockMultipartFile("foto","carro.png","image/png",bytes);
    }
    private void status(int esperado,Runnable executar) {
        var e=assertThrows(ResponseStatusException.class,executar::run);
        assertEquals(esperado,e.getStatusCode().value());
    }

    @Test void uploadValidoPersisteImagemEPermiteCarregar() throws Exception {
        String caminho=imagens.salvar(foto(pngValido()));
        assertTrue(caminho.matches("IMG/[0-9a-f-]+\\.png"));
        Resource arquivo=imagens.carregar(caminho);
        assertTrue(arquivo.exists());
        assertArrayEquals(pngValido(),arquivo.getInputStream().readAllBytes());
        assertEquals(MediaType.IMAGE_PNG,imagens.tipo(caminho));
    }
    @Test void limpezaApagaSomenteNovoArquivo() throws Exception {
        String caminho=imagens.salvar(foto(pngValido()));
        assertTrue(imagens.carregar(caminho).exists());
        imagens.apagarNovoArquivo(caminho);
        status(404,()->imagens.carregar(caminho));
    }
    @Test void uploadNaoPermiteFotoNulaOuVazia() {
        status(400,()->imagens.salvar(null));
        status(400,()->imagens.salvar(foto(new byte[0])));
    }
    @Test void uploadLimitaTamanhoEmCincoMegabytes() {
        MultipartFile grande=mock(MultipartFile.class);
        when(grande.isEmpty()).thenReturn(false);
        when(grande.getSize()).thenReturn(5L*1024*1024+1);
        status(HttpStatus.PAYLOAD_TOO_LARGE.value(),()->imagens.salvar(grande));
    }
    @Test void uploadRejeitaArquivoNaoImagem() {
        status(400,()->imagens.salvar(foto("nao eh png".getBytes())));
    }
    @Test void uploadTrataFalhaDeLeitura() throws Exception {
        MultipartFile falha=mock(MultipartFile.class);
        when(falha.isEmpty()).thenReturn(false);
        when(falha.getSize()).thenReturn(100L);
        when(falha.getBytes()).thenThrow(new IOException("falha simulada"));
        status(400,()->imagens.salvar(falha));
    }
    @Test void carregarFotoInexistenteRetorna404() {
        String caminho="IMG/"+UUID.randomUUID()+".png";
        status(404,()->imagens.carregar(caminho));
    }
    @Test void rejeitaCaminhosInseguros() {
        status(404,()->imagens.carregar("../segredo.txt"));
        status(404,()->imagens.carregar("IMG/../../senha.png"));
        status(404,()->imagens.carregar(null));
        status(404,()->imagens.tipo("IMG/../foto.png"));
    }
    @Test void identificaTipoPelaExtensaoValida() {
        String id="IMG/"+UUID.randomUUID();
        assertEquals(MediaType.IMAGE_PNG,imagens.tipo(id+".png"));
        assertEquals(MediaType.IMAGE_JPEG,imagens.tipo(id+".jpg"));
        assertEquals(MediaType.parseMediaType("image/webp"),imagens.tipo(id+".webp"));
    }
    @Test void apagarCaminhoMaliciosoNaoExcluiArquivoExterno() {
        assertDoesNotThrow(()->imagens.apagarNovoArquivo("../alvo.txt"));
    }
}
