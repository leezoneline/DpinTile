# DpinTile

小米平板 9 Pro Max（yingtian）的快捷设置磁贴：**不用拔插 USB-C，点一下重新进入 DP-in 显示模式**。

[下载 APK](https://github.com/leezoneline/DpinTile/releases/latest) · [源码](https://github.com/leezoneline/DpinTile)

![控制中心里的 DP-In 磁贴](docs/qs-tile.png)

![应用界面](docs/app.png)

## 适用范围

- 小米平板 9 Pro Max（M367FC / `yingtian`）
- 实测环境：HyperOS `OS4.0.100.1.XBMCNXM`（Android 17）、KernelSU；其他系统版本或机型未验证
- 需要 root（应用通过 `su` 执行触发脚本）
- USB-C 连接 DP 信号源，平板已解锁。1.0.3 脚本在 OS4.0.100.3.XBMCNXM 上验证，其他版本的驱动节点可能不同。

## 用法

1. 在 KernelSU 管理器 →「超级用户」里给「DP-In 磁贴」（`com.iris.dpintile`）授予 root（授权前 `su` 会返回 EACCES，磁贴显示「DP-In 失败」；找不到条目时先打开一次应用或点一次磁贴，再回 KernelSU 管理器查看）。**更新 APK 后 KernelSU 会收回 root，需要重新打开这个开关。**
2. 下拉控制中心，点「DP-In」磁贴；或打开应用点「立即进入 DP-in」。
3. 磁贴显示「进入中…」，等 MiLink 的 Camera 5 连续出帧后提示成功。
4. 用原厂方式退出。应用启动的会话会在退出后请求 USB PD 重新协商，让电脑移除扩展屏。**USB 数据和供电会短暂中断，请勿在传输文件时使用。**

调试版包名为 `com.iris.dpintile.debug`，与正式版并存。请单独授权，首次测试可直接从调试版应用进入。

### 有信号但黑屏

先检查源端是否启用扩展屏。若持续无画面，退出 DP-in 并保存所有应用的工作，在应用内点「黑屏修复…」，确认后会依次重启小米显示服务和 Android zygote。所有应用将关闭，不会重启内核。解锁后重新进入。仅在本机测试中确认 root 保留，其他环境未验证。磁贴和超时处理均不会执行这项操作。

如果控制中心没有磁贴：下拉控制中心 → 编辑磁贴 → 添加「DP-In」；或者执行：

```sh
adb shell cmd statusbar add-tile com.iris.dpintile/.DpinTileService
```

安装 APK（HyperOS 可能拦截普通 `adb install`，返回 `INSTALL_FAILED_USER_RESTRICTED`）：

```sh
adb push DpinTile-1.0.3.apk /data/local/tmp/
adb shell su -c "pm install -r /data/local/tmp/DpinTile-1.0.3.apk"
```

## 原理

- `res/raw/trigger.sh` 通过 MiLink 插拔广播和必要时的 enter_monitor 广播进入。已在显示模式时跳过广播。只统计 Camera 5 动态区段内 com.milink.service 的帧数，连续两次正数递增才成功。
- `res/raw/watch.sh` 通过独立 shell 跟踪本次会话。两次确认退出后，核对机型、DP 输入状态、受电角色及驱动命令列表，再向 type_c_port0 请求一次 PD Hard Reset。不持续修改端口角色。拔线或退出后脚本结束。从原厂通知直接进入的会话不受管理。
- `res/raw/recover.sh` 只在用户确认后执行。实测黑屏时 displaycount 收到视频参数，但系统未记录 notifyDpInCallback，Camera 5 保持 UNCONFIGURED。依次重启显示服务和 zygote 后回调及出帧恢复。单独重启显示服务未奏效。

## 已知限制

- 仅针对 HyperOS 4 的 MiLinkOS4 行为（`com.milink.service`、上述 action 与 `enter_monitor` 广播）；米联升级后可能失效。
- 需要手动在 KernelSU 管理器授予 root（未授权时 `su` 直接 EACCES，应用自己拉不起授权弹窗）；每次更新 APK 后要重新授权。
- 锁屏时原厂流程会把动作延后到解锁；退出 DP-in 后系统会关闭屏幕，下次触发前需先唤醒并解锁。
- 退出后的 PD 重新协商可能使源端重新枚举设备，无法保证所有主机都保持退出 Alt Mode。\n- 首次进入后若源端断开，原厂行为会退出 DP-in；无信号界面可能无法自动恢复。
- 可通过 adb logcat -s DpinTile 查看出帧和重协商记录。后台脚本若被系统终止，将无法自动处理退出。\n
## 构建

要求：JDK 17、Android SDK（platform 34、build-tools 34.0.0）。

```powershell
.\gradlew.bat assembleDebug
```

生成签名的 release APK：把 `keystore.properties.example` 复制为 `keystore.properties`，填入你的 keystore（`keys/` 与 `keystore.properties` 已被 git 忽略），然后：

```powershell
.\gradlew.bat assembleRelease
# 输出：app/build/outputs/apk/release/app-release.apk
```

## 相关项目与致谢

- [DpinWindow](https://codeberg.org/jianchen/DpinWindow)（GitHub 镜像 [582856/DpinWindow](https://github.com/582856/DpinWindow)、[zzzzyppp/DpinWindow](https://github.com/zzzzyppp/DpinWindow)）——LSPosed 模块，在 Android 中以窗口显示 DP-in，并在 0.4.26 加入了通过切换 typec `port_type` 实现的「DP 重协商」磁贴。
- [InYvn/mipad-dp-touch](https://github.com/InYvn/mipad-dp-touch) —— 小米平板 9 Pro Max 的 Mac 触控副屏方案。
- [neoncloud/xiaomi-pad-dpin-hid](https://github.com/neoncloud/xiaomi-pad-dpin-hid) —— Windows 侧 DP-in 输入增强。
- [Nuo-L/DPInForMac](https://github.com/Nuo-L/DPInForMac) —— DP-in 的 Mac 适配。

本项目的实现方式（伪造 DP-in 状态广播 + 以应用 uid 补发 enter 广播）与上述项目不同；未复用它们的代码。

## License

[MIT](LICENSE)

---

## English

**DpinTile** is a Quick Settings tile for the Xiaomi Pad 9 Pro Max (`yingtian`) that re-enters DP-in without unplugging USB-C. It needs root (tested with KernelSU) and a USB-C DP source that is still linked in DP Alt Mode. Tap the tile or the button in the app; the tile fakes one DP-in state change (0 then 1) and, if needed, sends the MiLink enter-monitor broadcast from `com.milink.service`'s own uid. Success is only reported after a fresh `Preview started` log or an active Camera 5 stream with frames; `mDpInMonitorMode=true` alone is not enough. No system files are modified and no process is hooked. Tested on HyperOS `OS4.0.100.1.XBMCNXM` (Android 17). Build with `gradlew assembleRelease` (JDK 17, Android SDK 34). Licensed under MIT.
