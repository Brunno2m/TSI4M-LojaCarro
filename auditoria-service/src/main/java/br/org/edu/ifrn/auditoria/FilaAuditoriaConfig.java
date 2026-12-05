package br.org.edu.ifrn.auditoria;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

@Configuration
public class FilaAuditoriaConfig {
    @Bean
    public Queue filaAuditoria(@Value("${app.auditoria.fila:brunno}") String nome) {
        return new Queue(nome, true, false, false);
    }
}
