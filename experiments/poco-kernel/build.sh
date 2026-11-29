#!/usr/bin/env bash
# Compila o kernel do POCO M3 Pro 5G dentro do container poco-kernel-builder.
# Uso (no Mac, nesta pasta):
#   ./build.sh patch     aplica patches/*.patch no fonte (correções de build)
#   ./build.sh config    gera out/.config a partir do defconfig da Xiaomi (+ fragmento, se existir)
#   ./build.sh kernel    compila out/arch/arm64/boot/Image.gz
#   ./build.sh shell     abre um shell no container
set -euo pipefail

DEFCONFIG="${DEFCONFIG:-camellian_in_eea_defconfig}"
JOBS="${JOBS:-6}"
HERE="$(cd "$(dirname "$0")" && pwd)"

# O código e a saída ficam no volume Docker (sistema de arquivos Linux, diferencia maiúsculas).
run() {
  docker run --rm -t \
    -v poco-kernel:/src \
    -v "$HERE":/lab:ro \
    -w /src/kernel \
    poco-kernel-builder bash -c "$1"
}

# Nativo em arm64: clang gera aarch64 e o "as" do sistema já é aarch64, então não há cross-compile.
MAKE="make O=/src/out ARCH=arm64 LLVM=1 CC=clang LD=ld.lld HOSTCC=clang HOSTCXX=clang++ \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip \
  CLANG_TRIPLE=aarch64-linux-gnu- CROSS_COMPILE=aarch64-linux-gnu- -j$JOBS LOCALVERSION= \
  KCFLAGS='-Wno-error=pointer-to-int-cast -Wno-error=void-pointer-to-int-cast'"
# KCFLAGS: drivers da MediaTek (fhctl, ccci) convertem ponteiro para u32 e usam -Werror;
# rebaixamos só esses dois avisos. O código gerado é o mesmo.
# LOCALVERSION= (vazio): sem isso o setlocalversion põe "+" na versão por causa dos patches,
# e a vermagic deixaria de bater com a dos módulos de /vendor.

case "${1:-}" in
  config)
    # Base = config real do celular (stock.config), para o kernel novo ficar igual ao que já funciona.
    # Depois somamos containers.config e deixamos o Kconfig resolver dependências (olddefconfig).
    run "mkdir -p /src/out && cp /lab/stock.config /src/out/.config && $MAKE olddefconfig >/dev/null && \
      scripts/kconfig/merge_config.sh -m -O /src/out /src/out/.config /lab/containers.config >/dev/null && \
      $MAKE olddefconfig >/dev/null && echo 'config pronto em /src/out/.config'"
    ;;
  patch)
    # Aplica patches/*.patch no fonte (pula os já aplicados).
    run "for p in /lab/patches/*.patch; do \
      if git apply --reverse --check \"\$p\" 2>/dev/null; then echo \"já aplicado: \$(basename \$p)\"; \
      else git apply \"\$p\" && echo \"aplicado: \$(basename \$p)\"; fi; done"
    ;;
  check)
    # Confere se cada opção pedida em containers.config ficou ligada de verdade.
    run "grep -E '^CONFIG_' /lab/containers.config | cut -d= -f1 | while read o; do \
      v=\$(grep -E \"^\$o=\" /src/out/.config | cut -d= -f2); printf '%-36s %s\n' \"\$o\" \"\${v:-NAO}\"; done; \
      grep -E '^CONFIG_LOCALVERSION=' /src/out/.config"
    ;;
  kernel)
    # Log completo em /src/out/build.log; na tela, só os erros (ou o resultado).
    run "set -o pipefail; $MAKE Image.gz > /src/out/build.log 2>&1 \
      && ls -la /src/out/arch/arm64/boot/ \
      || { grep -nE 'error:|Error [0-9]|undefined reference|No such file' /src/out/build.log | head -40; exit 1; }"
    ;;
  shell)
    docker run --rm -it -v poco-kernel:/src -v "$HERE":/lab:ro -w /src/kernel poco-kernel-builder bash
    ;;
  *)
    echo "uso: $0 {config|kernel|shell}"; exit 1 ;;
esac
