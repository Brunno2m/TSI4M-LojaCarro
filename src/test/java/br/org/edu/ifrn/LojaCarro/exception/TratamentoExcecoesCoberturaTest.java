package br.org.edu.ifrn.LojaCarro.exception;

import br.org.edu.ifrn.LojaCarro.CarroException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;

class TratamentoExcecoesCoberturaTest {
    @Test void excecaoPreservaMensagemEHandlerDevolveBadRequest() {
        CarroException ex=new CarroException("Dados invalidos do carro");
        assertEquals("Dados invalidos do carro",ex.getMessage());
        var resposta=new GlobalExceptionHandler().handleCarroException(ex);
        assertEquals(HttpStatus.BAD_REQUEST,resposta.getStatusCode());
        assertEquals("Dados invalidos do carro",resposta.getBody().get("erro"));
    }
}
