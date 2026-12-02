-- Uma linha por login (aparelho). O token leva o id da sessão e só vale enquanto ela existir e não vencer:
-- sair apaga a linha, sair de todos os aparelhos apaga as do usuário.
CREATE TABLE sessions (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL
);
CREATE INDEX idx_sessions_user ON sessions (user_id);

-- Senhas erradas por e-mail (exista a conta ou não), para bloquear tentativas em sequência.
CREATE TABLE login_failures (
    email     text        NOT NULL,
    failed_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX idx_login_failures_email ON login_failures (email, failed_at);
CREATE INDEX idx_login_failures_failed_at ON login_failures (failed_at);
