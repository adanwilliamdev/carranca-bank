-- Depósitos não têm conta de origem (NULL não colide em UNIQUE): a chave deles é única por conta de destino.
ALTER TABLE transacoes ADD COLUMN chave_deposito VARCHAR(64);

ALTER TABLE transacoes
    ADD CONSTRAINT uk_transacoes_deposito_chave UNIQUE (conta_destino_id, chave_deposito);
