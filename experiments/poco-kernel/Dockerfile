# Ambiente de build do kernel do POCO M3 Pro 5G (camellian, MT6833, Linux 4.14).
# Roda nativo em arm64 (Mac Apple Silicon): o compilador gera código aarch64 sem cross-compile.
# clang 11 é o mais próximo do clang-r383902 que a Xiaomi usa (build.config.mtk.aarch64).
FROM debian:bullseye

# O bullseye saiu de suporte (ago/2026) e o espelho de segurança ficou inconsistente (404).
# A imagem traz as linhas de um snapshot congelado; usamos só ele, que é estável.
RUN sed -i -e 's/^deb /# deb /' -e 's/^# deb http:\/\/snapshot/deb [check-valid-until=no] http:\/\/snapshot/' \
      /etc/apt/sources.list.d/debian.sources /etc/apt/sources.list 2>/dev/null; \
    f=$(ls /etc/apt/sources.list.d/* 2>/dev/null | head -1); \
    sed -i -e 's/^deb http:\/\/deb/# deb http:\/\/deb/' -e 's/^# deb http:\/\/snapshot/deb [check-valid-until=no] http:\/\/snapshot/' "$f"; \
    cat "$f"; \
    apt-get update && apt-get install -y --no-install-recommends -o Acquire::Retries=5 \
      git ca-certificates make bc bison flex libssl-dev libelf-dev \
      python3 python-is-python3 cpio kmod rsync xz-utils lz4 \
      clang-11 lld-11 llvm-11 binutils \
    && rm -rf /var/lib/apt/lists/*

ENV PATH=/usr/lib/llvm-11/bin:$PATH
WORKDIR /src/kernel
