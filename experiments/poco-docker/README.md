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
e o script `debian/streaks-docker-start` (a parte Linux: cgroups, dockerd e k3s). O loop passa a ter
número fixo, `loop200` (minor 1600). Log do boot em `/data/linux/boot.log`.

```bash
# no Mac (pasta do repositório)
scp -P 8022 -r experiments/poco-docker/magisk-module experiments/poco-docker/debian/streaks-docker-start experiments/poco-docker/debian/k3s-config.yaml u0_a274@192.168.3.111:

# no celular, como root (su)
H=/data/data/com.termux/files/home
mkdir -p /data/adb/modules/streaks-docker
cp $H/magisk-module/module.prop $H/magisk-module/service.sh /data/adb/modules/streaks-docker/
chmod 755 /data/adb/modules/streaks-docker/service.sh
cp $H/streaks-docker-start /data/linux/root/usr/local/sbin/
chmod 755 /data/linux/root/usr/local/sbin/streaks-docker-start
mkdir -p /data/linux/root/etc/rancher/k3s
cp $H/k3s-config.yaml /data/linux/root/etc/rancher/k3s/config.yaml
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

## k3s (Kubernetes de um nó)

Binário único: API server, scheduler, controller-manager, kubelet, kube-proxy, flannel,
CoreDNS, Traefik e sqlite no lugar do etcd. Aqui o nó é control plane e worker ao mesmo tempo,
e os pods rodam no Docker de cima (`docker ps` mostra os containers `k8s_...`).

```bash
# dentro do Debian (uma vez)
V=$(curl -sL -o /dev/null -w '%{url_effective}' https://update.k3s.io/v1-release/channels/stable | sed 's|.*/||')
curl -L -o /usr/local/bin/k3s "https://github.com/k3s-io/k3s/releases/download/$V/k3s-arm64"
chmod +x /usr/local/bin/k3s
k3s check-config                               # único "fail": XT_MATCH_IPVS (ver travas)
mkdir -p /etc/rancher/k3s && cp k3s-config.yaml /etc/rancher/k3s/config.yaml
```

As flags ficam em `debian/k3s-config.yaml` (cada uma comentada). O `streaks-docker-start` sobe o
k3s no boot depois que o dockerd responde; log em `/var/log/k3s.log`.

```bash
k3s kubectl get nodes -o wide                  # localhost Ready, runtime docker://
k3s kubectl get pods -A                        # coredns, traefik, metrics-server... 1/1
```

Testado com v1.37.2+k3s1.

Do Mac: copiar `/etc/rancher/k3s/k3s.yaml` (tem a chave de administrador: não imprimir nem
commitar) para `~/.kube/poco.yaml`, trocar `127.0.0.1` pelo IP do celular e `default` por
`poco`, e chamar sempre com `--kubeconfig ~/.kube/poco.yaml` (alias `kpoco`; sem isso o
`kubectl` usa o contexto padrão do `~/.kube/config`, que é outro cluster). Primeiro app: `k8s/whoami.yaml` (Deployment com
3 réplicas, Service e Ingress no Traefik em `http://<celular>/whoami`).

### As travas do k3s

| Sintoma | Causa | Ajuste |
|---|---|---|
| `check-config`: `CONFIG_NETFILTER_XT_MATCH_IPVS: missing (fail)` | match de iptables usado pelo controlador de NetworkPolicy (kube-router) | `disable-network-policy: true`; recompilar com `IP_VS` + `XT_MATCH_IPVS` se um dia quiser NetworkPolicy |
| nó sem IP / flannel sem interface | o k3s procura a rota padrão na tabela `main`; no Android ela fica na tabela `wlan0` | `node-ip` e `flannel-iface: wlan0` |
| kubelet recusa subir | Kubernetes novo rejeita cgroup v1 e swap (zram) por padrão | `kubelet-arg: fail-cgroupv1=false, fail-swap-on=false` |
| `ip rule add ... lookup wlan0` dentro do Debian: `invalid table ID` (e `ip rule` mostra `lookup 1032`) | o nome `wlan0` só existe em `/data/misc/net/rt_tables`, que só o `ip` do Android lê; o número (1000 + índice da interface) pode mudar | criar as regras pelo Android (Termux/`service.sh`), pelo nome |
| coredns e traefik `0/1`, reiniciando; log do coredns: `Local health request to "http://:8080/health" failed: context deadline exceeded` | o filtro eBPF do Android (preso à raiz dos cgroups, vale dentro dos containers) trata uid ≥ 10000 como app; com o Doze ligado (`dumpsys connectivity trafficcontroller` → `ownerMatch configuration: ... DOZABLE_MATCH`) só passam os uids da lista de permitidos. Esses pods rodam como 65532 e perdiam até o `lo`. Teste: `docker run --user 9999` passa, `--user 65532` não | `dumpsys deviceidle disable` (no `service.sh`, não sobrevive ao reboot) |
| metrics-server `0/1` (`no metrics to serve`); `/metrics/resource` do kubelet lista os containers com CPU e memória `0`; `docker stats` `0B`; dockerd.log: `loading cgroup for <pid>: cgroups: cannot find cgroup mount destination` | quem mede é o shim do containerd: ele lê `/proc/<pid>/cgroup` e, para cada hierarquia ali, procura a montagem; `cpuset` e `schedtune` não estão montados no chroot e ele desiste do container. (O cAdvisor do kubelet vê os cgroups, mas sem rótulos: o suporte a Docker saiu do kubelet no 1.24, então ele depende do que o Docker informa) | **pendente**: montar `schedtune` é fácil; `cpuset` precisa de ajuste no kernel (ver pendências) |
| pod → pod (mesmo sem NAT), pod → Service, DNS dos pods e Mac → Traefik: timeout. `iptables -L FORWARD -v`: os pacotes terminam no `tetherctrl_FORWARD` (`-j DROP`); `FLANNEL-FWD` com 0 pacotes | com `br_netfilter` (`bridge-nf-call-iptables=1`) até o tráfego dentro da `cni0` passa pela `FORWARD` do Android (policy DROP, tetherctrl terminando em DROP). Docker e kube-proxy inserem no topo; o flannel acrescenta no fim, depois do DROP | `iptables -I FORWARD 1 -s 10.42.0.0/16 -j ACCEPT` e o mesmo com `-d` (no `streaks-docker-start`) |
| `docker run --user 10000` sem rede mesmo sem Doze | segundo filtro: na criação do socket, o Android nega rede a uid de app instalado sem a permissão `INTERNET`; uid fora do mapa passa | não usar uid 10000–19999 em pods |
| probe `exec` falha com `executable file not found`; `kubectl exec postgres-0 -- cat /etc/os-release` → `No such file`; `kubectl cp` também falha (usa `exec` + `tar`) | o runc roda com `DOCKER_RAMDISK=true` (chroot em vez de `pivot_root`, ver a trava do Docker acima) e o processo do `exec` entra nos namespaces do container mas cai fora da raiz dele | probes `tcpSocket`/`httpGet`; nada de `kubectl exec`/`cp`: logs, Jobs/Pods próprios e cópia de arquivos pelo lado do celular (ver `deploy/README.md`). **Pendente** (correção de raiz): namespace de montagem privado para o Docker, para o runc voltar a usar `pivot_root` (ver "Sem `DOCKER_RAMDISK`" nas pendências) |

## Tailscale (entrada HTTPS de qualquer lugar)

O `tailscaled` roda em modo userspace: sem interface de rede e sem `ip rule`, então não mexe no
roteamento do Android. O `streaks-docker-start` sobe o daemon antes do k3s, desde que o binário
exista em `/usr/sbin/tailscaled`. Log em `/var/log/tailscaled.log`.

Uma vez, dentro do Debian:

```bash
curl -fsSL https://pkgs.tailscale.com/stable/debian/trixie.noarmor.gpg -o /usr/share/keyrings/tailscale-archive-keyring.gpg
curl -fsSL https://pkgs.tailscale.com/stable/debian/trixie.tailscale-keyring.list -o /etc/apt/sources.list.d/tailscale.list
apt update && apt install -y tailscale
```

Copiar o `streaks-docker-start` atualizado para `/usr/local/sbin/` (como em "Subir sozinho no boot"),
subir o `tailscaled` uma vez à mão com a mesma linha do script e logar:

```bash
mkdir -p /run/tailscale /var/lib/tailscale
setsid tailscaled --tun=userspace-networking --statedir=/var/lib/tailscale --socket=/run/tailscale/tailscaled.sock > /var/log/tailscaled.log 2>&1 < /dev/null &
tailscale up --hostname=streaks               # imprime um link: abrir no navegador e autorizar
```

No painel do Tailscale, habilitar MagicDNS e HTTPS. Mac e celular pessoal também entram na tailnet
(app do Tailscale). Conferir:

```bash
tailscale status                              # lista "streaks"
tailscale status --json | grep MagicDNSSuffix # nome da tailnet (tail1234.ts.net)
```

Publicar o Traefik na tailnet, com HTTPS:

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1/whoami   # esperado: 200
tailscale serve --bg http://127.0.0.1:80
```

Confirmado no celular: `curl http://127.0.0.1/whoami` dá 200 (o DNAT do ServiceLB vale para
loopback), então o alvo do `serve` é `http://127.0.0.1:80`. (Se um dia não der, a alternativa é
`http://192.168.3.111:80`.)

Do Mac, com a tailnet ativa, o `whoami` responde em `https://streaks.<tailnet>/whoami`. O `Host`
passa pelo `tailscale serve` sem mudar: o `whoami` mostrou `Host: streaks.taila5e12c.ts.net`, e
é por esse nome que o Ingress do Traefik escolhe a rota:

```bash
curl -s https://streaks.<tailnet>/whoami | grep -E "^(Host|Hostname):"
```

## Pendências

- **Rodada de kernel** (um flash só):
  - `cpuset` com prefixo: o Android monta o cpuset com `noprefix` (arquivos `cpus`, `mems`), e o
    runc e o kubelet procuram `cpuset.cpus`. Ideia: no `kernel/cgroup/cpuset.c`, registrar também
    as entradas com o nome prefixado (apelidos dos mesmos handlers). Com isso o cpuset pode ser
    montado no chroot (`-o cpuset,noprefix`, mesmas opções do Android) junto com o `schedtune`, o
    shim volta a medir os containers e o metrics-server (`kubectl top`, HPA) funciona.
  - `IP_VS` + `NETFILTER_XT_MATCH_IPVS`: NetworkPolicy (kube-router) e o modo IPVS do kube-proxy.

- **Rede só pelo Wi-Fi**: a regra de ida aponta para a tabela `wlan0`; sem Wi-Fi (só dados
  móveis, `rmnet_data*`) os containers ficam sem internet. Para um servidor em casa, serve.
- **Terminal de verdade no Debian**: o `su -c` não dá TTY próprio, então não há controle de jobs
  e um `Ctrl+C` derruba a sessão inteira. Um `sshd` dentro do Debian (porta 2222) resolve.
- **Sem `DOCKER_RAMDISK`**: rodar o chroot num namespace de montagem próprio, com `/` privado,
  para o `pivot_root` funcionar sem afetar o Android.
