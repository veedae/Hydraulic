#!/bin/bash
# drawfail.sh <run>: why blocks of a run couldn't be drawn
L=/tmp/hydraulic-work/runs/$1/console.log
grep -a "Could not use the renderer\|Could not find out what draws\|Could not draw the item\|Could not draw the block" $L | sed 's/.*WARN\]: \|.*ERROR\]: //' | cut -c1-200 | sort -u > /tmp/hydraulic-work/drawfail.txt; wc -l < /tmp/hydraulic-work/drawfail.txt
while read -r k; do n=$(grep -a -m1 -F -A200 "$k" $L | tail -n +2 | awk '/^\[[0-9][0-9]:/{exit} {print}' | grep -av "jdk.internal\|java.base\|hydraulic" | grep -a "Exception\|Error\|Caused\|	at" | head -${2:-4} | cut -c1-210); echo "$n" | md5sum | cut -c1-6 | tr '\n' ' '; echo "$k"; echo "$n"; done < /tmp/hydraulic-work/drawfail.txt
