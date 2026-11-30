#!/system/bin/sh
# Lado Android do boot. O Magisk roda este arquivo como root, no namespace de montagem
# global, na fase "late_start service" do boot. Tudo que sai vai para o log abaixo.
LOG=/data/linux/boot.log
exec > "$LOG" 2>&1
set -x

IMG=/data/linux/debian.img
R=/data/linux/root
# Loop com número fixo, para o script ser previsível. Este kernel usa max_part=7:
# minor = número × 8 (200 × 8 = 1600). Abrir um minor que ainda não existe faz o
# driver de loop criar o dispositivo na hora.
DEV=/dev/block/loop200

# Já montado? (o script rodou antes, ou foi montado à mão) Não faz nada.
if mountpoint -q "$R"; then echo "Debian já montado"; exit 0; fi

# Espera o Android terminar de subir (rede, /data, SELinux carregado).
until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 2; done

# SELinux: a thread do loop (domínio kernel) precisa ler e gravar o debian.img.
magiskpolicy --live "allow kernel system_data_root_file file { read write getattr open }"

# Disco virtual.
[ -b "$DEV" ] || mknod "$DEV" b 7 1600
losetup "$DEV" "$IMG"
mount -t ext4 "$DEV" "$R"

# Janelas para o kernel dentro do Debian.
mount -t proc proc "$R/proc"
mount -t sysfs sysfs "$R/sys"
mount -o bind /sys/fs/bpf "$R/sys/fs/bpf"   # regras eBPF do Android (iptables do Docker)
mount -o bind /dev "$R/dev"
mount -o bind /dev/pts "$R/dev/pts"
mkdir -p /dev/shm
mount -t tmpfs -o mode=1777 tmpfs "$R/dev/shm"
mount -t tmpfs -o mode=1777 tmpfs "$R/tmp"
mount -t tmpfs -o mode=755 tmpfs "$R/run"   # /run limpo a cada boot (pid e socket velhos)

# Rede dos containers. O Android roteia só por regras próprias (ip rule) e nenhuma
# delas casa com um pacote que entra pela docker0: ele cai no "unreachable" (32000).
#   ida   (21000): o que entra pela docker0 usa a tabela da wlan0 (rota para a internet)
#   volta  (9000): o que vai para 172.17.x usa a main, onde o Docker põe a rota da docker0
# A tabela "wlan0" só existe com o Wi-Fi conectado: espera até 2 min por ela.
#
# /system/bin/ip, e não "ip": o Magisk roda este script no BusyBox em modo standalone,
# onde "ip" é o do BusyBox. Ele só conhece os nomes de tabela fixos (main, local...);
# "wlan0" é um nome que o netd registra em /data/misc/net/rt_tables, e só o ip do
# Android lê esse arquivo.
IP=/system/bin/ip
i=0
while [ $i -lt 60 ] && ! $IP route show table wlan0 2>/dev/null | grep -q default; do
  sleep 2; i=$((i + 1))
done
$IP rule | grep -q '^9000:'  || $IP rule add to 172.17.0.0/16 lookup main priority 9000
$IP rule | grep -q '^21000:' || $IP rule add iif docker0 lookup wlan0 priority 21000
# O mesmo para a rede dos pods do k3s (flannel: cni0, 10.42.0.0/16).
$IP rule | grep -q '^9001:'  || $IP rule add to 10.42.0.0/16 lookup main priority 9001
$IP rule | grep -q '^21001:' || $IP rule add iif cni0 lookup wlan0 priority 21001

# Doze desligado. Com a tela apagada e o celular parado, o Android liga a corrente
# DOZABLE do seu filtro eBPF (preso à raiz dos cgroups, vale até dentro dos containers):
# todo uid >= 10000 fora da lista de permitidos perde a rede, inclusive no lo. Os pods
# que rodam como 65532 (coredns, traefik) ficavam sem conseguir falar nem consigo mesmos.
# Não sobrevive ao reboot, por isso fica aqui.
dumpsys deviceidle disable

# Lado Linux: cgroups, dockerd e k3s, com as ferramentas do próprio Debian.
chroot "$R" /usr/bin/env -i HOME=/root \
  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
  /bin/sh /usr/local/sbin/streaks-docker-start

echo "boot ok"
