#!/bin/bash
# ctl.sh <command>: gives the Bedrock test client a command
B=/tmp/hydraulic-work/tools/bot; echo "$*" > $B/control.tmp; mv $B/control.tmp $B/control; while [ -e $B/control ]; do sleep 0.05; done; sleep 0.8
