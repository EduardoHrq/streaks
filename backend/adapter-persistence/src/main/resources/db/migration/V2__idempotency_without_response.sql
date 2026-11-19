-- A idempotência não guarda mais a resposta: repetições releem o estado atual (seguro na imagem nativa).
ALTER TABLE idempotency_keys DROP COLUMN response;
