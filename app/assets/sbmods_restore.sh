#!/system/bin/sh
# Stops the helper and removes every speed limit it set. Safe to run any time.
# "Normal" = the hardware maximum: writing it only drops our request; Samsung's own heat limit keeps working.
#   sh sbmods_restore.sh        speeds only (the battery charge limit is a battery-care choice and stays)
#   sh sbmods_restore.sh all    "everything": the same, plus the charge limit back to what it was before the mod, and every file and setting
#                               the mod made (used by uninstall, by the app's "Undo everything" button and by the helper when the app is gone)
B=/data/adb/sbmods   # root-only folder: the adb shell user can write /data/local/tmp, so nothing root runs lives there
ST=$B/sbmods_state
G=/sys/class/kgsl/kgsl-3d0/devfreq
p=$(cat $B/sbmods_cpud.pid 2>/dev/null); [ -n "$p" ] && grep -q sbmods_cpud /proc/$p/cmdline 2>/dev/null && { kill $p; i=0; while [ $i -lt 20 ] && [ -d /proc/$p ]; do sleep 0.1; i=$((i+1)); done; }   # never a reused PID; wait for it to end, so it cannot write a setting after the clean-up below
rm -f $B/sbmods_cpud.pid
w=$(cat $ST/inotify.pid 2>/dev/null); [ -n "$w" ] && grep -q inotifyd /proc/$w/cmdline 2>/dev/null && kill $w   # the helper's settings watcher (never a reused PID)
rm -f $ST/inotify.pid
for p in /sys/devices/system/cpu/cpufreq/policy*; do
  m=$(stat -c %a $p/scaling_max_freq); [ -f $ST/$(basename $p).mode ] && m=$(cat $ST/$(basename $p).mode)
  chmod 644 $p/scaling_max_freq; cat $p/cpuinfo_max_freq > $p/scaling_max_freq; chmod $m $p/scaling_max_freq
done
if [ -d $G ]; then
  tr ' ' '\n' < $G/available_frequencies | sort -n | tail -1 > $G/max_freq
  [ -f $ST/gpu.min ] && cat $ST/gpu.min > $G/min_freq
fi
# parked cores: put core_ctl's saved min / max back (max first); nothing saved = nothing of ours, leave core_ctl alone
for f in $ST/cc*.max; do [ -f "$f" ] || continue; c=${f##*/cc}; c=${c%.max}; d=/sys/devices/system/cpu/cpu$c/core_ctl
  cat $ST/cc$c.max > $d/max_cpus; cat $ST/cc$c.min > $d/min_cpus; done
[ -f $ST/ps.set ] && settings put global low_power 0
# maximum saving while the screen is off: power saving back if it was ours. Automatic sync cannot be switched from a shell: the status bar part
# is asked (2 = put it back now) and answers with 0; with no answer the note stays, so it still happens at its next start or screen-on.
[ "$(settings get global sbmods_off_ps)" = "1" ] && { settings put global low_power 0; settings put global sbmods_off_ps 0; }
case "$(settings get global sbmods_off_sync)" in 1|2)
  settings put global sbmods_off_sync 2
  for i in 1 2 3 4 5 6; do [ "$(settings get global sbmods_off_sync)" = "0" ] && break; sleep 0.5; done;; esac
# renderer: skiavk back to OpenGL (nothing is restarted; apps follow when they next open)
[ "$(getprop debug.hwui.renderer)" = "skiavk" ] && { setprop debug.hwui.renderer skiagl; settings put global sbmods_gfx opengl; settings put global sbmods_gfx_keep 0; }
# the battery charge limit stays unless asked ("all"): then the saved original goes back, but only if it is one of the allowed numbers
if [ "$1" = "all" ]; then
  o=$(cat $B/sbmods_chg.orig 2>/dev/null); cf=/sys/class/power_supply/battery/batt_full_capacity
  case "$o" in 80|85|90|95|100) [ -f $cf ] && echo $o > $cf 2>/dev/null;; esac
  rm -f $B/sbmods_chg.orig
  # animation speed: the three scales back to what they were before the first change
  o=$(settings get global sbmods_anim_orig)
  case "$o" in [0-9.]*,[0-9.]*,[0-9.]*) w=${o%%,*}; r=${o#*,}; t=${r%%,*}; a=${r#*,}; settings put global window_animation_scale $w; settings put global transition_animation_scale $t; settings put global animator_duration_scale $a;; esac
  # top screen speed: remove the cap only if it is ours (the note is a global that is wiped below)
  o=$(settings get global sbmods_hz_set); c=$(settings get system peak_refresh_rate)
  case "$o" in 60|96) if [ "${c%%.*}" = "$o" ]; then
    p=$(settings get global sbmods_hz_prev)
    case "$p" in [0-9]*) settings put system peak_refresh_rate "$p";; *) settings delete system peak_refresh_rate >/dev/null 2>&1;; esac
  fi;; esac
  # system apps the owner took off the doze whitelist: back on it (the list is a global that is wiped below)
  for p in $(settings get global sbmods_wl_sys 2>/dev/null); do case "$p" in ''|*[!A-Za-z0-9._]*) ;; *.*) dumpsys deviceidle sys-whitelist +$p >/dev/null 2>&1;; esac; done
  # ... and the other apps the owner took off it (sbmods_wl_user)
  for p in $(settings get global sbmods_wl_user 2>/dev/null); do case "$p" in ''|*[!A-Za-z0-9._]*) ;; *.*) dumpsys deviceidle whitelist +$p >/dev/null 2>&1;; esac; done
  # Sleep sooner: the doze setting back to what it was (nothing = nothing); lost note = delete our own value
  if [ -f $B/sbmods_dz.orig ]; then
    o=$(cat $B/sbmods_dz.orig 2>/dev/null)
    case "$o" in ''|null|*[!A-Za-z0-9_=,.]*) settings delete global device_idle_constants >/dev/null 2>&1;; *) settings put global device_idle_constants "$o" >/dev/null 2>&1;; esac
    rm -f $B/sbmods_dz.orig
  else case "$(settings get global sbmods_sleep)" in 1|2) settings delete global device_idle_constants >/dev/null 2>&1;; esac; fi
fi
for k in sbmods_cpu_pct sbmods_gpu_pct sbmods_cool sbmods_cores sbmods_cmd sbmods_until sbmods_watch sbmods_game_hold; do settings put global $k 0; done
rm -rf $ST /data/local/tmp/sbmods_orig /data/local/tmp/sbmods_cpu_orig
if [ "$1" = "all" ]; then
  # every other setting the mod keeps, the one-off job notes and our own scripts (this one is deleted last; the shell has it open)
  for k in $(settings list global | grep '^sbmods_' | grep -v '^sbmods_off_sync=[12]$' | cut -d= -f1); do settings delete global $k >/dev/null 2>&1; done   # (an unanswered sync note stays)
  rm -rf $B/sbmods_job $B/sbmods_cpud.sh $B/sbmods_lib.sh
  rm -rf /proc/1/root/data/user_de/0/com.android.systemui/files/sbmods_wx   # the weather hand-over folder (see sbmods_cpud.sh; global path)
  rm -f $B/sbmods_restore.sh   # (also when this run is a copy from the app's cache folder)
  rmdir $B 2>/dev/null
  echo "SBMods: everything undone"
else echo "SBMods: speeds restored"; fi
