# DpinTile

小米平板 9 Pro Max（yingtian）的快捷设置磁贴：**不用拔插 USB-C，点一下重新进入 DP-in 显示模式**。

[下载 APK](https://github.com/leezoneline/DpinTile/releases/latest) · [源码](https://github.com/leezoneline/DpinTile)

![控制中心里的 DP-In 磁贴](docs/qs-tile.png)

![应用界面](docs/app.png)

## 适用范围

- 小米平板 9 Pro Max（M367FC / `yingtian`）
- 实测环境：HyperOS `OS4.0.100.1.XBMCNXM`（Android 17）、KernelSU；其他系统版本或机型未验证
- 需要 root（应用通过 `su` 执行触发脚本）
- USB-C 仍连接 DP 信号源、链路仍在 DP Alt Mode；平板处于解锁状态

## 用法

1. 在 KernelSU 管理器 →「超级用户」里给「DP-In 磁贴」（`com.iris.dpintile`）授予 root（授权前 `su` 会返回 EACCES，磁贴显示「DP-In 失败」；找不到条目时先打开一次应用或点一次磁贴，再回 KernelSU 管理器查看）。**更新 APK 后 KernelSU 会收回 root，需要重新打开这个开关。**
2. 下拉控制中心，点「DP-In」磁贴；或打开应用点「立即进入 DP-in」。
3. 磁贴先显示「进入中…」，**等到 DP-in 预览真正启动**（新的 `Preview started` 日志，或 Camera 5 流已配置且产生帧）后才恢复为「DP-In」并提示成功；失败会显示「DP-In 失败」。通常约 8–10 秒，重启后的首次触发可能需要等待 30–40 秒。

如果控制中心没有磁贴：下拉控制中心 → 编辑磁贴 → 添加「DP-In」；或者执行：

```sh
adb shell cmd statusbar add-tile com.iris.dpintile/.DpinTileService
```

安装 APK（HyperOS 可能拦截普通 `adb install`，返回 `INSTALL_FAILED_USER_RESTRICTED`）：

```sh
adb push DpinTile-1.0.2.apk /data/local/tmp/
adb shell su -c "pm install -r /data/local/tmp/DpinTile-1.0.2.apk"
```

## 原理

DP-in 的原厂入口是 `com.milink.service`（MiLinkOS4）里的 `UsbBroadcastReceiver`。系统本来在热插拔时发送 `miui.intent.action.ACTION_USB_DP_IN_STATE_CHANGED`（extra：`miui.intent.extra.EXTRA_USB_DP_IN_STATE`，1=插入，0=拔出），而只要 USB-C 还保持 DP Alt Mode，视频链路其实没有断——断的只是应用状态机。

本应用在 root 下按下面顺序执行（`DpinTileService.TRIGGER`）：

1. 发送状态 `0`（模拟拔出）——清掉应用内的去重状态，并在应用原本处于 Running 时打开 5000ms 的 quick-reconnect 窗口；
2. 等 1 秒后发送状态 `1`（模拟插入）。如果应用刚退出过，会命中 `Quick reconnect detected, auto-entering display mode` 直接进入；
3. 若 2 秒后 `dumpsys input` 的 `mDpInMonitorMode` 仍不是 `true`（比如应用本来就不在 Running），用 `pm list packages -U` 查出 `com.milink.service` 的 uid，以该 uid 发送应用内部的 `com.milink.service.notification.enter_monitor` 广播——等价于点了原厂通知里的“进入”；
4. 成功后不再只看 `mDpInMonitorMode=true`：脚本记录触发前的 `Preview started` 日志时间戳，触发后等待一条新的 `Preview started`（最长 30 秒）；若日志未出现，再用 `dumpsys media.camera` 检查 Camera 5 是否已有 `3408 x 2272` 流且 `Frames produced` 大于 0。两者任一满足才返回成功，否则返回失败。

这套流程不修改系统文件、不 hook 任何进程，只复用原厂已经暴露的广播入口，因此退出/重启后无需常驻服务。

## 已知限制

- 仅针对 HyperOS 4 的 MiLinkOS4 行为（`com.milink.service`、上述 action 与 `enter_monitor` 广播）；米联升级后可能失效。
- 需要手动在 KernelSU 管理器授予 root（未授权时 `su` 直接 EACCES，应用自己拉不起授权弹窗）；每次更新 APK 后要重新授权。
- 锁屏时原厂流程会把动作延后到解锁；退出 DP-in 后系统会关闭屏幕，下次触发前需先唤醒并解锁。
- 触发依赖 USB-C 链路仍处于 DP Alt Mode 且源端仍在输出 DP；若源端已停止输出，需要源端重协商或物理重插。
- 首次进入后若源端断开，原厂行为会退出 DP-in；无信号界面可能无法自动恢复。
- 重启后 Camera provider / displayfeature 可能尚未就绪：本版本会等到新的预览启动或 Camera 5 流有帧才报成功；若 30 秒内未出现则报失败，稍等后重试磁贴即可。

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
