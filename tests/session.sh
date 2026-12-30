#!/usr/bin/env bash
# Host only. Use fake device nodes and mocked Android commands.
set -eu
cd "$(dirname "$0")/../app/src/main/res/raw"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
for script in trigger watch recover; do
    sed -e "s|/sys/|$tmp/|g" -e 's/\r$//' "$script.sh" > "$tmp/$script"
done
cd "$tmp"
mkdir -p class/{xm_power/typec,typec/port0,tcpc/type_c_port0}
echo 1 > class/xm_power/typec/dp_in_exist
echo 1 > class/xm_power/typec/has_dp_in
echo 'source [sink]' > class/typec/port0/power_role
pd=class/tcpc/type_c_port0/pd_test
echo '5: hard reset' > "$pd"
seq() { printf '1 2 3\n'; }
sleep() { :; }
log() { :; }
nohup() { :; }
flock() { :; }
printf '%s\n' '#!/usr/bin/env bash' 'echo "$*" >> actions' >setprop
chmod +x setprop
export PATH="$tmp:$PATH"
getprop() {
    case "$1" in
        ro.product.device) echo yingtian ;;
        init.svc_debug_pid*) if test -e actions; then echo 20; else echo 10; fi ;;
        *) echo running ;;
    esac
}
dumpsys() {
    if [ "$3" = input ]; then
        head -n1 modes
        sed -i '1d' modes
        return
    fi
    n=$(($(cat count)+1))
    echo "$n" > count
    echo '== Camera device 5 dynamic info: =='
    echo " Client package: $owner"
    echo " Frames produced: $((n*step+10)), last timestamp: 1 ns"
    echo '== Camera device 6 dynamic info: =='
    echo " Frames produced: $n, last timestamp: 2 ns"
}
run_case() {
    local code=0
    echo 0 >count
    (set +eu; file=$1; set -- ignored; source "./$file") 2>/dev/null && code=0 || code=$?
    [ "$code" = "$2" ] || { echo "unexpected $code for $1"; exit 1; }
}
mode() { for v; do echo "mDpInMonitorMode=$v"; done > modes; }
owner=com.milink.service
step=1
mode true true true
run_case trigger 0
step=0
mode $(printf 'true %.0s' {1..31})
run_case trigger 7
owner=other
step=1
mode $(printf 'true %.0s' {1..31})
run_case trigger 7
mode true false true unknown
run_case watch 1
grep -qx '5: hard reset' "$pd"
mode false false
run_case watch 0
grep -qx 5 "$pd"
mode true
run_case recover 1
test ! -e actions
mode false false
run_case recover 0
test "$(cat actions)" = $'ctl.restart vendor.displayfeatureaidl-hal\nctl.restart zygote'
echo 'All DP-in script checks passed'
