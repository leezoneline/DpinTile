#!/system/bin/sh
# Hold a lock on a read-only node for this session. Never write port/power roles.
XM=/sys/class/xm_power/typec
PD=/sys/class/tcpc/type_c_port0/pd_test
note() { log -t DpinTile "$*"; }
attached() {
    [ "$(cat "$XM/dp_in_exist")" = 1 ] &&
    [ "$(cat "$XM/has_dp_in")" = 1 ] &&
    [ "$(cat /sys/class/typec/port0/power_role)" = "source [sink]" ]
}
mode() { dumpsys -t 2 input | grep -m1 'mDpInMonitorMode='; }
[ "$(getprop ro.product.device)" = yingtian ] || exit 1
exec 0< "$XM/dp_in_exist" || exit 1
flock -n 0 || exit 1
while attached; do
    sleep 2
    case "$(mode)" in
        *Mode=true) continue ;;
        *Mode=false) ;;
        *) exit 1 ;;
    esac
    sleep 2
    case "$(mode)" in *Mode=false) ;; *) continue ;; esac
    attached || exit 0
    grep -qx '5: hard reset' "$PD" || exit 1
    echo 5 > "$PD" || { note "PD reset rejected"; exit 1; }
    note "Requested PD renegotiation after exit"
    exit 0
done
