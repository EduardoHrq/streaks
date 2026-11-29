# Laboratório: kernel do POCO M3 Pro 5G com suporte a containers

Objetivo: rodar Docker e k3s direto no celular (POCO M3 Pro 5G, `camellian`, MT6833,
MIUI 14.0.4.0.TKSEUXM, Linux 4.14.186). O kernel de fábrica não tem as opções que
containers exigem; aqui compilamos o kernel da Xiaomi com elas ligadas.

## Por que o kernel de fábrica não serve

Comparado com os verificadores oficiais do Docker (`moby/contrib/check-config.sh`) e do k3s
(`k3s/contrib/util/check-config.sh`), faltavam:

| Opção | Sem ela |
|---|---|
| `SYSVIPC` / `IPC_NS` | o runc não cria o namespace de IPC do container |
| `POSIX_MQUEUE` | o runc falha ao montar `/dev/mqueue` |
| `CGROUP_DEVICE` | o Docker não inicia ("Devices cgroup isn't mounted") |
| `CGROUP_PIDS` | o kubelet do k3s não sobe |
| `NETFILTER_XT_MATCH_ADDRTYPE`, `MULTIPORT` | regras de iptables do Docker e do kube-proxy quebram |

A lista completa, com o motivo de cada uma, está em `containers.config`.

## Arquivos

| Arquivo | O que é |
|---|---|
| `stock.config` | config do kernel de fábrica, tirado do celular (`/proc/config.gz`) |
| `containers.config` | opções somadas para Docker e k3s |
| `Dockerfile` | ambiente de build: Debian bullseye + clang 11 (o mais próximo do clang-r383902 da Xiaomi) |
| `build.sh` | `config`, `check`, `kernel`, `shell` |

## Fonte

- Repositório oficial: `MiCode/Xiaomi_Kernel_OpenSource`, branch `camellian-t-oss` (Android 13).
- Fica no volume Docker `poco-kernel` (`/src/kernel`), não numa pasta do Mac: o SSD é APFS sem
  diferenciar maiúsculas, e o kernel tem arquivos como `xt_DSCP.c` e `xt_dscp.c`.
- Conferência: o config gerado do defconfig bate com o do celular em 4427 de 4434 opções.
  As 7 diferenças são nome do projeto (`camellia` × `camellian`), zram/MIUI e DRM de vídeo.

## Passo a passo

```bash
docker build -t poco-kernel-builder .      # uma vez
docker volume create poco-kernel           # uma vez
# clonar o fonte no volume (uma vez):
docker run --rm -v poco-kernel:/src poco-kernel-builder \
  git clone --depth 1 -b camellian-t-oss https://github.com/MiCode/Xiaomi_Kernel_OpenSource.git /src/kernel

./build.sh config    # stock.config + containers.config -> /src/out/.config
./build.sh check     # confirma que cada opção ficou ligada
./build.sh kernel    # compila /src/out/arch/arm64/boot/Image.gz
```

## O que precisou de ajuste para compilar

| Problema | Ajuste |
|---|---|
| `drivers/mihw` aponta para `vendor/xiaomi/.../millet`, não publicado | `CONFIG_MILLET` desligado (o freezer do cgroup usa funções `__weak` no lugar) |
| `fhctl` e `ccci` (MediaTek) convertem ponteiro para `u32` com `-Werror` | `KCFLAGS` rebaixa só `pointer-to-int-cast` e `void-pointer-to-int-cast` |
| `mtk-vcu/Makefile` liga `mtk_vcodec_mem.o` duas vezes (quebra com LTO) | `patches/0001-mtk-vcu-objeto-duplicado.patch` |
| versão saía `-gf4e416aea-dirty` ou com `+` | `LOCALVERSION="-perf-gf8d872e9279c"`, sem `LOCALVERSION_AUTO`, e `LOCALVERSION=` no make |
| CRCs dos módulos de `/vendor` mudavam | `patches/0002-abi-campos-novos-fora-do-genksyms.patch` (ver abaixo) |

## Módulos de /vendor: ABI preservada

Wi-Fi, Bluetooth, GPS e rádio FM da MediaTek são módulos prontos em `/vendor/lib/modules`
(sem fonte publicado). Com `MODVERSIONS=y`, o kernel só carrega um módulo se a versão
(vermagic) e o CRC de cada símbolo usado baterem com os dele.

O que aconteceu, medido com `compara-crcs.sh` contra os 9 `.ko` do celular:

| Kernel | CRCs diferentes |
|---|---|
| config de fábrica puro (base) | 0 em todos: fonte e compilador reproduzem a ROM |
| + opções de container, sem patch | centenas (`module_layout` inclusive): nenhum módulo carregaria |
| + `patches/0002` | 0 em todos |

Causa: o genksyms calcula o CRC a partir do texto das estruturas. `SYSVIPC` põe campos na
`task_struct`, `POSIX_MQUEUE` na `user_struct`, os cgroups novos mudam `CGROUP_SUBSYS_COUNT`
e `CFS_BANDWIDTH` muda `cfs_rq`; quase toda função exportada enxerga uma dessas.

O patch `0002` faz o que o Android chama de "preservar a ABI":
- campos novos vão para o **fim** da estrutura (os offsets que os módulos conhecem não mudam);
- ficam dentro de `#ifndef __GENKSYMS__`, então o CRC continua o de fábrica;
- `devices` e `pids` entram no fim da lista de cgroups (ids de fábrica intactos) e só o
  `enum` os esconde; os exports deles ganham CRC próprio.

Risco que sobra: `css_set` e `cgroup` crescem no meio (arrays por subsistema). Nenhum módulo
da lista acessa esses campos diretamente, mas é o ponto a olhar se algo travar.

```bash
# conferir (tar do /vendor/lib/modules do celular extraído em $MODS):
docker run --rm -v poco-kernel:/src:ro -v "$MODS":/mods:ro -v "$PWD":/lab:ro \
  poco-kernel-builder bash /lab/compara-crcs.sh /mods /src/out/Module.symvers
```

## Empacotar e gravar

O `boot.img` da ROM é header v2: kernel gzip, `dtb` em bloco separado, ramdisk sem módulos
(`lib/modules` vazio). Só o `kernel` é trocado. No celular (Termux, root), com o `boot.img`
original e o `out/Image` (sem compressão; o magiskboot comprime em gzip no repack) em Download:

```bash
mkdir -p /data/local/tmp/k && cd /data/local/tmp/k
cp /sdcard/Download/boot.img /sdcard/Download/Image .
/data/adb/magisk/magiskboot unpack boot.img          # kernel, dtb, ramdisk.cpio
/data/adb/magisk/magiskboot cpio ramdisk.cpio test   # 0 = ramdisk de fábrica
cp Image kernel && /data/adb/magisk/magiskboot repack boot.img
cp new-boot.img /sdcard/Download/boot-containers.img
```

Depois, Magisk → Instalar → **Patch firmware / image** → `boot-containers.img` (mantém o root).
No Windows, em modo fastboot (Power + Volume −):

```bash
fastboot flash boot magisk_patched-31100_XXXXX.img
fastboot reboot
```

`fastboot boot` (ligar sem gravar) é ignorado por este bootloader: o celular sobe com o kernel
da partição. Testar exige gravar.

## Resultado (29/11/2026)

Gravado e funcionando: `uname -v` = `#6 SMP PREEMPT Sun Nov 29 00:05:34 UTC 2026`; os 8 módulos
de sempre carregam (Wi-Fi, BT, GPS, FM, connfem, fpsgo); `/proc/cgroups` tem `devices` e `pids`;
root mantido. Os cgroups novos aparecem com hierarquia 0 (ainda não montados): quem monta é o
ambiente Linux onde o Docker vai rodar.

## Volta segura

Sempre ter o `boot.img` original da ROM 14.0.4.0.TKSEUXM e o `magisk_patched` anterior.
O modo fastboot não depende da partição `boot`, então sempre dá para voltar:

```bash
fastboot flash boot magisk_patched-ANTIGO.img   # kernel de fábrica, com root
fastboot flash boot boot.img                    # de fábrica, sem root
```
