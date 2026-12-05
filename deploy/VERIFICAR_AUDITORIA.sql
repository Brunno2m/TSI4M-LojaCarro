-- Execute no servidor da aula apos criar um Test Drive e cancelar outro.
-- Uma linha por evento de auditoria salvo no MySQL.
USE brunno;
SELECT id, entidade, acao, usuario_id, usuario_nome, detalhes, data_hora
  FROM log_operacao ORDER BY data_hora DESC LIMIT 25;
