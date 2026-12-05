# Arquitetura da Brunno Car — Semana 4

**Projeto:** TSI4M-LojaCarro — Desenvolvimento Web na Nuvem (IFRN)  
**Branch:** TrabalhoFinal  
**Revisão:** 04/12/2026

## Visão geral

A interface é uma aplicação Django 5.2; as regras de negócio são implementadas em Java 17 com Spring Boot 3.5.7. A persistência principal é MySQL. A auditoria é um processo Spring Boot independente (**auditoria-service/**) que recebe eventos pelo RabbitMQ e grava na tabela **log_operacao**.

~~~mermaid
flowchart TD
    U["Usuário (visitante, cliente ou administrador)"] -->|HTTP/HTTPS| D["Frontend Django :8000"]
    D -->|HTTP/JSON + JWT| B["Backend Spring Boot :8080"]
    D --> S[("SQLite: sessões Django")]
    B -->|JPA/Hibernate| M[("MySQL: carros (local) / brunno (EC2)")]
    B -->|Fotos| I["Diretório IMG/"]
    B -->|Publicação de eventos| R[["RabbitMQ :5672 — fila brunno"]]
    R -->|Consumo e ACK manual| A["Microsserviço de auditoria (JAR independente)"]
    A -->|JDBC INSERT| M
~~~

A conexão Django–Spring Boot é feita pela variável **API_BASE_URL**; os dados de negócio não são gravados diretamente no SQLite do Django.

## Responsabilidades

| Componente | Tecnologia | Responsabilidade |
| --- | --- | --- |
| Navegador | HTML/CSS/JavaScript | Interação do usuário e formulários |
| Frontend | Python / Django | Páginas, sessão e chamadas à API |
| Backend | Java / Spring Boot | Autenticação, JWT, regras de veículos, usuários e Test Drives |
| Banco principal | MySQL | Tabelas usuario, carro, agendamento, log_operacao |
| Imagens | Sistema de arquivos | Fotografias de veículos em IMG/ |
| Broker | RabbitMQ | Distribuição de eventos pela fila brunno |
| Auditoria | Spring Boot / JDBC | Consumir eventos, inserir logs e confirmar entregas |
| Banco de sessões | SQLite | Sessões HTTP do Django, não dados comerciais |

## Fluxo de auditoria

~~~mermaid
sequenceDiagram
    participant Cliente as Django / cliente
    participant API as API Spring Boot
    participant MQ as RabbitMQ (brunno)
    participant Worker as Auditoria (JAR)
    participant DB as MySQL
    Cliente->>API: Operação autenticada
    API->>DB: Gravação/alteração dos dados
    API->>MQ: Publica evento (quando há auditoria)
    MQ->>Worker: Entrega mensagem
    Worker->>DB: INSERT em log_operacao
    alt Gravação bem-sucedida
        Worker->>MQ: ACK manual
    else Falha de persistência
        Worker->>MQ: NACK e reencaminhamento à fila
    else Mensagem inválida
        Worker->>MQ: REJECT sem reencaminhamento
    end
~~~

**Nota:** a política atual é de entrega *ao menos uma vez*. A reentrega após falhas pode causar registros duplicados; não há deduplicação por identificador de evento nem fila de mensagens mortas (DLQ) implementadas no worker atual. O consumidor legado **Receber.java** só é instanciado automaticamente se **app.audit.embedded-consumer.enabled=true**. Mantenha essa opção desativada ao executar o worker separado.

## Perfis e autorização

O backend emite JWT (validade informada de 3600 segundos) com perfis **ADMIN** e **CLIENTE**. O Spring Security autoriza os endpoints; verificações no Django servem também à navegação, não substituem as permissões da API.

- Visitante: catálogo e disponibilidade pública.
- CLIENTE: agendamentos próprios, consulta e cancelamento autorizado.
- ADMIN: gestão de veículos, clientes e agendamentos.

## Ambientes

| Item | Desenvolvimento local | EC2 / ambiente do professor |
| --- | --- | --- |
| Banco MySQL | carros | brunno |
| URL API local | http://127.0.0.1:8080 | Definida na EC2 |
| Django | http://127.0.0.1:8000 | Atrás de proxy reverso/HTTPS |
| RabbitMQ | localhost:5672 | localhost:5672, conforme orientação do professor |
| Auditoria | BrunnoCar-auditoria.jar | Mesmo JAR, com credenciais do servidor |

**Segurança:** não publique arquivos **deploy/.env.local**, chaves JWT, credenciais, bancos locais ou fotografias privadas. Em ambiente público, usar HTTPS, configuração de hosts, permissões mínimas e acesso restrito às portas internas.

## Referências do repositório

- **frontend/catalogo/** e **frontend/config/** — interface Django.
- **src/main/java/br/org/edu/ifrn/LojaCarro/** — API e regras de negócio.
- **src/main/java/br/org/edu/ifrn/LojaCarro/mensageria/** — produtor e consumidor legado (desabilitado por padrão).
- **auditoria-service/src/main/java/br/org/edu/ifrn/auditoria/** — worker independente.
- **deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql** — esquema previsto para EC2.
- **docs/DER.md** — modelo de dados.
- **docs/API.md** — endpoints.
- **docs/VALIDACAO_E_DEPLOY.md** — checklist de validação e implantação.
