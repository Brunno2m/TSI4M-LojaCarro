# API REST — Brunno Car (Semana 4)

Revisado em 04/12/2026 com base nos controllers Java da branch **TrabalhoFinal**. Base local: \`http://localhost:8080\`. A API valida JWT Bearer para recursos protegidos; os perfis são **ADMIN** e **CLIENTE**.

> Este documento é a relação de endpoints verificados no código, e **não** equivale à instalação do Swagger UI/OpenAPI. O POM consultado não inclui Springdoc.

## Autenticação e clientes

| Método | Endpoint | Perfil | Função |
| --- | --- | --- | --- |
| POST | \`/auth/cadastro\` | Público | Cria conta CLIENTE |
| POST | \`/auth/login\` | Público | Autentica e retorna JWT |
| GET | \`/auth/clientes\` | ADMIN | Lista clientes |
| POST | \`/auth/clientes\` | ADMIN | Cria cliente pelo administrador |
| DELETE | \`/auth/clientes/{id}\` | ADMIN | Desativa cliente (exclusão lógica) |

O cadastro público usa JSON com campos \`nome\`, \`email\` e \`senha\`. O login usa \`email\` e \`senha\`; a resposta traz \`token\`, \`tipo\`, \`expiresIn\` e \`usuario\`. A validade informada é 3600 segundos.

## Veículos

| Método | Endpoint | Perfil | Função |
| --- | --- | --- | --- |
| GET | \`/carro\`, \`/carro/listarCarros\` | Público | Catálogo de carros disponíveis |
| GET | \`/carro/{id}\`, \`/carro/{id}/foto\` | Público | Detalhes e imagem de carro disponível |
| GET | \`/carro/admin\` | ADMIN | Estoque completo |
| GET | \`/carro/admin/{id}\`, \`/carro/admin/{id}/foto\` | ADMIN | Detalhes e imagem administrativos |
| POST | \`/carro\`, \`/carro/salvar\` | ADMIN | Cadastra carro |
| PUT | \`/carro/{id}\` | ADMIN | Atualiza carro |
| PATCH | \`/carro/{id}/vender\` | ADMIN | Marca como vendido |
| DELETE | \`/carro/{id}\` | ADMIN | Desativação lógica |
| GET | \`/carro/logs\` | ADMIN | Lista logs |

O catálogo público aceita filtros opcionais \`marca\`, \`modelo\`, \`precoMinimo\`, \`precoMaximo\` e \`anoModelo\`. Para POST e PUT de carro, use **multipart/form-data** com a parte \`dados\` como JSON e a parte \`foto\` como imagem. A fotografia é obrigatória no cadastro e opcional na edição.

## Agendamentos de Test Drive

| Método | Endpoint | Perfil | Função |
| --- | --- | --- | --- |
| GET | \`/api/agendamentos/disponibilidade\` | Público | Consulta disponibilidade |
| POST | \`/api/agendamentos\` | CLIENTE | Agenda Test Drive |
| GET | \`/api/agendamentos/meus\` | CLIENTE | Lista próprios agendamentos |
| GET | \`/api/agendamentos/{id}\` | Proprietário ou ADMIN | Consulta agendamento |
| PATCH | \`/api/agendamentos/{id}/cancelar\` | Proprietário ou ADMIN | Cancela reserva |
| GET | \`/api/agendamentos/admin\` | ADMIN | Lista agendamentos com filtros |
| PATCH | \`/api/agendamentos/{id}/iniciar\` | ADMIN | Inicia Test Drive |
| PATCH | \`/api/agendamentos/{id}/concluir\` | ADMIN | Conclui Test Drive |

A consulta pública usa parâmetros \`carroId\` (número) e \`inicio\` (data/hora ISO 8601, por exemplo \`2026-12-07T09:00:00\`). A criação recebe JSON \`{"carroId":1,"inicio":"2026-12-07T09:00:00"}\`. A listagem administrativa permite filtros opcionais \`data\` (AAAA-MM-DD) e \`carroId\`.

Exemplos:

~~~http
POST /auth/login HTTP/1.1
Content-Type: application/json

{"email":"cliente@exemplo.com","senha":"SENHA_DE_TESTE"}
~~~

~~~http
POST /api/agendamentos HTTP/1.1
Authorization: Bearer SEU_TOKEN
Content-Type: application/json

{"carroId":1,"inicio":"2026-12-07T09:00:00"}
~~~

Os serviços aplicam validações de data, disponibilidade, duração de 30 minutos e conflitos de horário. Códigos HTTP comuns são 400, 401, 403, 404 e 409, dependendo do cenário.

## Frontend e auditoria

As rotas Django, como \`/entrar/\`, \`/veiculos/\` e \`/painel/agendamentos/\`, são páginas do frontend, não endpoints REST da API Java.

O microsserviço **BrunnoCar-auditoria.jar** não expõe endpoints HTTP; consome a fila RabbitMQ \`brunno\`, grava a tabela MySQL \`log_operacao\` por JDBC e confirma mensagens após persistência. Confira \`deploy/VERIFICAR_AUDITORIA.sql\` na base \`brunno\`, ou faça a mesma consulta na base local \`carros\`.
