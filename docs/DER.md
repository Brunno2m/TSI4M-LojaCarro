# Diagrama entidade-relacionamento — Brunno Car

**Referência:** database/schema_carros_trabalho_final.sql e deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql, branch TrabalhoFinal, 04/12/2026.

~~~mermaid
erDiagram
    USUARIO ||--o{ AGENDAMENTO : realiza
    CARRO ||--o{ AGENDAMENTO : recebe

    USUARIO {
      BIGINT id PK
      VARCHAR nome
      VARCHAR email UK
      VARCHAR senha_hash
      VARCHAR perfil
      BOOLEAN ativo
      DATETIME criado_em
    }
    CARRO {
      BIGINT id PK
      VARCHAR marca
      VARCHAR modelo
      INT ano
      INT ano_modelo
      VARCHAR cor
      BIGINT quilometragem
      VARCHAR tipo_combustivel
      VARCHAR tipo_transmissao
      DECIMAL preco
      TEXT descricao
      VARCHAR situacao
      VARCHAR foto_principal
      DATETIME criado_em
      DATETIME atualizado_em
    }
    AGENDAMENTO {
      BIGINT id PK
      BIGINT usuario_id FK
      BIGINT carro_id FK
      DATETIME inicio
      DATETIME fim
      VARCHAR status
      DATETIME criado_em
      DATETIME cancelado_em
    }
    LOG_OPERACAO {
      BIGINT id PK
      BIGINT usuario_id
      VARCHAR usuario_nome
      VARCHAR entidade
      VARCHAR acao
      BIGINT referencia_id
      TEXT detalhes
      DATETIME data_hora
    }
~~~

## Relacionamentos

- **usuario (1) → agendamento (N):** agendamento.usuario_id referencia usuario.id.
- **carro (1) → agendamento (N):** agendamento.carro_id referencia carro.id.
- **log_operacao:** armazena dados de auditoria. Embora possua usuario_id e referencia_id, **não há chaves estrangeiras declaradas para essa tabela no SQL fornecido**. Os campos identificam o contexto de eventos, sem vínculo relacional obrigatório.

## Regras relevantes do esquema

| Tabela | Regra |
| --- | --- |
| usuario | email único; perfil limitado a ADMIN ou CLIENTE; senha armazenada como hash |
| carro | situacao limitada a DISPONIVEL, VENDIDO ou INATIVO; preço positivo; fotografia referenciada por caminho |
| agendamento | status em CONFIRMADO, EM_ANDAMENTO, CANCELADO ou REALIZADO; fim posterior a inicio |
| log_operacao | registros de auditoria ordenáveis por data_hora, com índices para usuário, entidade e ação |

Os índices de agendamento **não garantem, sozinhos**, a ausência de sobreposição de horários. A aplicação realiza validação de disponibilidade na camada de serviço, com transação e bloqueio do veículo durante a criação da reserva.

## Bancos e importação

- Ambiente local: **carros**, script **database/schema_carros_trabalho_final.sql**.
- Ambiente do professor: **brunno**, script **deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql** (não contém CREATE DATABASE).
- O perfil Spring Boot de deploy usa **spring.jpa.hibernate.ddl-auto=validate**, portanto não cria tabelas automaticamente.

**Não recrie nem apague bancos que contenham dados existentes.** Faça backup e confirme o banco ativo antes de importar o esquema.
