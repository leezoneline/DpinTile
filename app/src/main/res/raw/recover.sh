#!/system/bin/sh
# Explicitly confirmed by the user. Never run from the tile or on timeout.
[ "$(getprop ro.product.device)" = yingtian ] || exit 1
[ "$(getprop init.svc.vendor.displayfeatureaidl-hal)" = running ] || exit 1
[ "$(getprop init.svc.zygote)" = running ] || exit 1
idle() { dumpsys -t 2 input | grep -q 'mDpInMonitorMode=false'; }
idle || exit 1
old=$(getprop init.svc_debug_pid.vendor.displayfeatureaidl-hal)
[ -n "$old" ] || exit 1
setprop ctl.restart vendor.displayfeatureaidl-hal || exit 1
for i in $(seq 1 10); do
    sleep 1
    pid=$(getprop init.svc_debug_pid.vendor.displayfeatureaidl-hal)
    [ -n "$pid" ] && [ "$pid" != "$old" ] || continue
    [ "$(getprop init.svc.vendor.displayfeatureaidl-hal)" = running ] || continue
    sleep 2
    idle && [ "$(getprop init.svc_debug_pid.vendor.displayfeatureaidl-hal)" = "$pid" ] || exit 1
    exec setprop ctl.restart zygote
done
exit 1
