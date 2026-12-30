#!/system/bin/sh
PKG=com.milink.service
XM=/sys/class/xm_power/typec
note() { log -t DpinTile "$*"; }
monitor() { dumpsys -t 2 input | grep -q 'mDpInMonitorMode=true'; }
state() {
    timeout 5 am broadcast -a miui.intent.action.ACTION_USB_DP_IN_STATE_CHANGED \
        -p "$PKG" --ei miui.intent.extra.EXTRA_USB_DP_IN_STATE "$1" >/dev/null
}
frames() {
    dumpsys -t 3 media.camera | awk '
        /^== Camera device 5 dynamic info:/ { camera=1; next }
        /^== Camera device / { camera=0 }
        camera && /Client package: com\.milink\.service$/ { owner=1 }
        camera && owner && /Frames produced:/ { count+=$3 }
        END { print count+0 }'
}
[ "$(getprop ro.product.device)" = yingtian ] || exit 2
[ "$(cat "$XM/dp_in_exist")" = 1 ] || exit 3
if ! monitor; then
    state 0 || exit 4
    sleep 1
    state 1 || exit 4
    sleep 2
    if ! monitor; then
        app_id=$(pm list packages -U "$PKG" | awk '$1=="package:com.milink.service" {sub(/^uid:/,"",$2); print $2; exit}')
        case "$app_id" in ""|*[!0-9]*) exit 5 ;; esac
        timeout 5 su "$app_id" -c "am broadcast -a com.milink.service.notification.enter_monitor -p $PKG" || exit 5
    fi
fi

started=0
prev=0
for i in $(seq 1 30); do
    sleep 1
    if ! monitor; then
        [ "$started" = 0 ] || exit 6
        continue
    fi
    if [ "$started" = 0 ]; then
        [ "$(cat "$XM/has_dp_in")" = 1 ] || continue
        nohup setsid /system/bin/sh -c "$1" </dev/null >/dev/null 2>&1 &
        started=1
    fi
    now=$(frames)
    if [ "$prev" -gt 0 ] && [ "$now" -gt "$prev" ]; then
        note "Camera 5 frames $prev -> $now"
        exit 0
    fi
    prev=$now
done
note "No live preview"
exit 7
