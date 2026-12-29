S=/tmp/hydraulic-work; B=$S/tools/bot; r=driftwild-neoforge; L=$B/logs/dw3
show(){ python3 -I $B/menu.py $L | tail -${1:-14} | cut -c1-150; }
bash $B/cmd.sh $r 'gamemode survival BedrockBot' 'clear BedrockBot' 'tp BedrockBot 0.5 -60 0.5' 'item replace entity BedrockBot weapon.mainhand with sophisticatedbackpacks:netherite_backpack' 'item replace entity BedrockBot hotbar.1 with minecraft:diamond 5'; sleep 1; show >/dev/null
bash $B/ctl.sh useair; sleep 1.5; echo "== opened"; show 8
echo "== next page"; bash $B/ctl.sh 'move LEVEL_ENTITY 53 LEVEL_ENTITY 52 1'; sleep 1; show 9
echo "== store on it"; bash $B/ctl.sh 'move HOTBAR 1 LEVEL_ENTITY 4 5'; sleep 1; show 9
bash $B/ctl.sh close; sleep 1; bash $B/cmd.sh $r 'data get entity BedrockBot Inventory'; bash $B/ctl.sh useair; sleep 1; echo "== reopened"; show 8; bash $B/ctl.sh 'move LEVEL_ENTITY 53 LEVEL_ENTITY 52 1'; sleep 1; echo "== next page"; show 8; bash $B/ctl.sh close
