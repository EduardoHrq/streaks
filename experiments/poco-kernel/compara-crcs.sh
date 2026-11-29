#!/bin/bash
# Diz, módulo a módulo, se os .ko de /vendor carregam no kernel compilado.
# Roda dentro do poco-kernel-builder:
#   compara-crcs.sh <pasta com os .ko> <Module.symvers>
# "diferente" > 0 = o kernel recusa o módulo ("disagrees about version of symbol").
# "fora_do_kernel" = símbolos que outro módulo de /vendor exporta (ex.: wmt_drv); normal.
M=$1; SV=$2
awk '{print $2" "$1}' "$SV" | sort > /tmp/kern.txt
for ko in "$M"/*.ko; do
  n=$(basename "$ko" .ko)
  vm=$(modinfo -F vermagic "$ko")
  modprobe --dump-modversions "$ko" 2>/dev/null | awk '{print $2" "$1}' | sort > /tmp/need.txt
  total=$(wc -l < /tmp/need.txt)
  join /tmp/need.txt /tmp/kern.txt > /tmp/both.txt
  ok=$(awk '$2==$3' /tmp/both.txt | wc -l)
  bad=$(awk '$2!=$3' /tmp/both.txt | wc -l)
  miss=$(join -v1 /tmp/need.txt /tmp/kern.txt | wc -l)
  printf '%-26s total=%-4s ok=%-4s diferente=%-3s fora_do_kernel=%-3s vermagic=%s\n' "$n" "$total" "$ok" "$bad" "$miss" "$vm"
  awk '$2!=$3{print "    DIFERENTE: "$1}' /tmp/both.txt
  join -v1 /tmp/need.txt /tmp/kern.txt | awk '{print "    fora: "$1}' | head -20
done
