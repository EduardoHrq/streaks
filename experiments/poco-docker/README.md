# Laboratório: Docker no POCO M3 Pro 5G

Continuação de `../poco-kernel/`: com o kernel que tem as opções de container, um Debian 13
roda em chroot dentro do Android e, dentro dele, o Docker. Tudo como root, pelo SSH do Termux
(`ssh -p 8022 <usuario>@<ip>`), no namespace de montagem global (`su --mount-master`).

```
debian.img (arquivo em /data/linux)
  └─ loop36 ─ ext4 ─ /data/linux/root  (Debian 13, chroot)
                        └─ dockerd + containerd + runc ─ containers
```

## Passo a passo (do zero)

```bash
# 1. disco virtual (uma vez)
mkdir -p /data/linux/root
truncate -s 32G /data/linux/debian.img            # esparso: ocupa só o que usar
mke2fs -t ext4 -L debian /data/linux/debian.img

# 2. montar (a cada boot)
magiskpolicy --live "allow kernel system_data_root_file file { read write getattr open }"
losetup /dev/block/loop36 /data/linux/debian.img  # nó: b 7 288 (ver travas)
mount -t ext4 /dev/block/loop36 /data/linux/root

# 3. Debian (uma vez): rootfs da imagem oficial, gerado no Mac
#    docker create --name deb-rootfs --platform linux/arm64 debian:trixie
#    docker export deb-rootfs -o debian-trixie-rootfs.tar && docker rm deb-rootfs
tar -xpf debian-trixie-rootfs.tar -C /data/linux/root
R=/data/linux/root
printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > $R/etc/resolv.conf
printf '127.0.0.1 localhost\n::1 localhost\n' > $R/etc/hosts

# 4. janelas para o kernel (a cada boot)
mount -t proc proc $R/proc
mount -t sysfs sysfs $R/sys
mount -o bind /sys/fs/bpf $R/sys/fs/bpf
mount -o bind /dev $R/dev
mount -o bind /dev/pts $R/dev/pts
mkdir -p /dev/shm && mount -t tmpfs -o mode=1777 tmpfs $R/dev/shm
mount -t tmpfs -o mode=1777 tmpfs $R/tmp

# 5. rede dos containers (a cada boot; ver travas)
ip rule add to 172.17.0.0/16 lookup main priority 9000    # volta: para o container, use a main
ip rule add iif docker0 lookup wlan0 priority 21000       # ida: da docker0, use a tabela do Wi-Fi

# 6. entrar
chroot $R /usr/bin/env -i HOME=/root TERM=$TERM \
  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/bash -l
```

Dentro do Debian:

```bash
# uma vez
printf '#!/bin/sh\nexit 101\n' > /usr/sbin/policy-rc.d && chmod +x /usr/sbin/policy-rc.d
apt update && apt install -y docker.io iptables
update-alternatives --set iptables /usr/sbin/iptables-legacy
update-alternatives --set ip6tables /usr/sbin/ip6tables-legacy

# a cada boot
mount -t tmpfs -o mode=755 cgroup /sys/fs/cgroup
for c in cpu cpuacct blkio memory freezer devices pids; do
  mkdir -p /sys/fs/cgroup/$c && mount -t cgroup -o $c cgroup /sys/fs/cgroup/$c
done
DOCKER_RAMDISK=true dockerd > /var/log/dockerd.log 2>&1 &
docker run --rm hello-world
```

## As travas, na ordem em que apareceram

| Sintoma | Causa | Ajuste |
|---|---|---|
| `losetup: /dev/block/loop36: No such file` | o `ueventd` do Android só cria os nós dos loops que o sistema usa, e cria tarde | esperar/criar o nó; aqui o loop usa `max_part=7`, então **minor = n × 8** (loop36 = `b 7 288`) |
| `mount: Invalid argument`; no `dmesg`: `avc: denied { read } ... scontext=u:r:kernel:s0 tcontext=...system_data_root_file` | SELinux: a thread do loop (domínio `kernel`) não pode ler arquivos da raiz do `/data` | `magiskpolicy --live "allow kernel system_data_root_file file { read write getattr open }"` |
| pacotes tentariam iniciar serviços no chroot | não há systemd | `policy-rc.d` devolvendo 101 (convenção do Debian para containers) |
| iptables do Debian 13 é `nft` | o kernel não tem `nf_tables` | `iptables-legacy` (o mesmo netfilter que o Android usa; as tabelas são compartilhadas) |
| Docker não acha cgroups | as montagens do Android (`/dev/cpuctl`...) ficam fora da raiz do chroot | montar de novo em `/sys/fs/cgroup`; no v1 isso reabre a mesma hierarquia |
| `cpuset` | o Android o montou com `noprefix` (arquivos sem o prefixo `cpuset.`) | não montar; o Docker só avisa "No cpuset support" |
| `dockerd`: `iptables -t filter -N DOCKER: No chain/target/match by that name` | o iptables legacy reenvia a tabela inteira; as regras do Android usam `-m bpf --object-pinned /sys/fs/bpf/...`, e o kernel resolve esse caminho dentro do chroot, onde não existe | bind de `/sys/fs/bpf` para dentro do Debian |
| `runc`: `pivot_root .: invalid argument` | o `pivot_root` exige que a montagem acima da raiz não seja *shared*; acima do Debian está o `/data` do Android, que é | `DOCKER_RAMDISK=true` (runc usa chroot reforçado; isolamento um pouco menor) |
| container na bridge: `ping` com 100% de perda (com `--network host` funciona); `ip route get 1.1.1.1 from 172.17.0.2 iif docker0` → `Network is unreachable` | o Android roteia só por `ip rule`: as regras que levam à tabela `wlan0` exigem `iif lo` (tráfego do próprio celular) ou a marca (`fwmark`) que o `netd` põe por app; não há regra `lookup main`, então a rota da `docker0` nunca é vista, nem na ida nem na volta. O pacote cai no `32000: unreachable` | duas regras (abaixo); é o mesmo que o Android faz no hotspot (faixa 21000) |
| no boot só a regra `9000` aparece | o Magisk roda o `service.sh` no BusyBox em modo standalone: `ip` vira o do BusyBox, que não lê `/data/misc/net/rt_tables` e não conhece a tabela `wlan0` (a `main` é nome fixo, por isso a 9000 passa) | chamar `/system/bin/ip` |

## Subir sozinho no boot

Módulo Magisk em `magisk-module/` (o `service.sh` faz a parte Android: SELinux, loop, montagens, regras de rota)
e o script `debian/streaks-docker-start` (a parte Linux: cgroups e dockerd). O loop passa a ter
número fixo, `loop200` (minor 1600). Log do boot em `/data/linux/boot.log`.

```bash
# no Mac (pasta do repositório)
scp -P 8022 -r experiments/poco-docker/magisk-module experiments/poco-docker/debian/streaks-docker-start u0_a274@192.168.3.111:

# no celular, como root (su)
H=/data/data/com.termux/files/home
mkdir -p /data/adb/modules/streaks-docker
cp $H/magisk-module/module.prop $H/magisk-module/service.sh /data/adb/modules/streaks-docker/
chmod 755 /data/adb/modules/streaks-docker/service.sh
cp $H/streaks-docker-start /data/linux/root/usr/local/sbin/
chmod 755 /data/linux/root/usr/local/sbin/streaks-docker-start
```

Desligar sem desinstalar: Magisk → Módulos → desativar "Streaks Docker".

### SSH no boot (Termux:Boot)

O `sshd` roda no Termux, não no módulo: o Termux:Boot executa os scripts de
`~/.termux/boot/` quando o Android termina de ligar, sem abrir o Termux.

- Baixar da **mesma origem do Termux** (aqui: GitHub, arquivo `...+github.debug.apk`). Os apps
  do Termux só conversam entre si com a mesma assinatura; GitHub e F-Droid usam chaves diferentes.
- Abrir o Termux:Boot uma vez (registra o app para o aviso de boot).
- MIUI, para Termux e Termux:Boot: Início automático ligado, Economia de bateria "Sem restrições".

```bash
mkdir -p ~/.termux/boot
printf '#!/data/data/com.termux/files/usr/bin/sh\ntermux-wake-lock\nsshd\n' > ~/.termux/boot/start-sshd
chmod +x ~/.termux/boot/start-sshd
```

`termux-wake-lock` impede o processador de dormir com a tela apagada (sem ele o Android
congela o Termux e o SSH para de responder).

## Pendências

- **Rede só pelo Wi-Fi**: a regra de ida aponta para a tabela `wlan0`; sem Wi-Fi (só dados
  móveis, `rmnet_data*`) os containers ficam sem internet. Para um servidor em casa, serve.
- **k3s**: os pods usam outra rede (`cni0`, `10.42.0.0/16`) e vão precisar das mesmas duas regras.
- **Sem `DOCKER_RAMDISK`**: rodar o chroot num namespace de montagem próprio, com `/` privado,
  para o `pivot_root` funcionar sem afetar o Android.
