#!/bin/bash
# cmd.sh <run> <command>...: types commands into the running server's console
S=/tmp/hydraulic-work; R=$S/runs/$1; shift; printf '%s\n' "$@" > $R/COMMANDS; while [ -e $R/COMMANDS ]; do sleep 0.1; done; sleep 0.6
