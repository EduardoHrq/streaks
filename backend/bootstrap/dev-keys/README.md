Chaves RSA SOMENTE para desenvolvimento e testes locais.
Ficam fora de src/main/resources para nunca entrarem na imagem de produção.
Em produção as chaves vêm de um Secret do Kubernetes (JWT_PRIVATE_KEY_LOCATION / JWT_PUBLIC_KEY_LOCATION).
