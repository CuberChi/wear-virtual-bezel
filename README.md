# 虚拟表圈 · Virtual Bezel for Wear OS

给 Wear OS 手表加一圈「屏幕虚拟表圈」：沿着屏幕边缘转一圈，就能像三星 Galaxy Watch 的物理旋转表圈那样滚动列表、翻页。

用 **Jetpack Compose + Wear Material 3** 编写，向下兼容到 **Wear OS 3 / Android 11（API 30）**，向上支持到 Android 16。

- 仓库：<https://github.com/CuberChi/wear-virtual-bezel>
- **直接下载 APK**：<https://github.com/CuberChi/wear-virtual-bezel/releases/latest/download/wear-virtual-bezel-debug.apk>
- 自动构建：GitHub Actions（`.github/workflows/android.yml`），每次 push 到 `main` 都会重新构建并覆盖这个 release 资产

---

## 为什么是「无障碍悬浮层」

三星的旋转表圈是系统级硬件 + 框架能力，第三方应用拿不到。这个项目换了一条路：

1. 用 `AccessibilityService` 在屏幕最上层放一个**全屏但只有边缘可触摸**的窗口（`TYPE_ACCESSIBILITY_OVERLAY`）；
2. 用 `ViewTreeObserver.OnComputeInternalInsetsListener` 把窗口的 `touchableRegion` 设成一个圆环；
3. 手指在圆环里滑动时，用 `atan2` 跟踪绕屏幕中心的角度，累计到阈值就产生一格「步进」；
4. 每一格通过 `dispatchGesture()` 注入一次短滑动，或调用前台列表的 `ACTION_SCROLL_FORWARD / BACKWARD`。

所以它**不需要 root、不需要 Shizuku**，只需要用户在系统设置里手动开启一次无障碍服务。

---

## 功能

| 功能 | 说明 |
| --- | --- |
| 屏幕边缘虚拟表圈 | 沿圆环滑动 → 前台应用滚动 / 翻页，顺时针向下、逆时针向上 |
| 灵敏度 1–10（无级） | 每转 1° 滚动 0.35–2.33 dp，转多少滚多少，没有固定档位 |
| 表圈宽度 4–64 dp | 感应环厚度，最小几乎只是一条边 |
| 边缘留白 0–40 dp | 圆环离屏幕边缘的距离；默认 0（贴边），被系统返回手势抢触摸时再调大 |
| 滚动方式 | **自动**（有滚动节点就实时）/ **滚动节点**（只实时）/ **手势滑动**（只松手滚）/ **实时旋转**（Shizuku，无级实时） |
| 最大滑动 24–240 dp | 一次松手最多注入多长，防止大角度甩飞 |
| 触感反馈 + 强度/时长 | 每转 10° 一次短震（最快 60 ms 一次），力度 1–10、时长 10–60 ms 可调 |
| 视觉提示 | 触摸时在边缘显示一圈极淡的光弧，松手淡出；可关闭省电 |
| 反向旋转 | 顺时针改为向上 |
| 本应用内隐藏 | 打开本应用时自动撤掉系统悬浮层，避免和内置预览打架 |
| 熄屏 / 锁屏隐藏 | 收到 `SCREEN_OFF`、`USER_PRESENT` 或锁屏时自动隐藏 |
| 安全兜底 | 如果系统没有按触摸区域放行（悬浮层会挡住整块屏幕），检测到中心区域的触摸就立即自动关闭并提示，不会把表锁死 |

---

## 安装

### 方式一：直接下载（推荐）

<https://github.com/CuberChi/wear-virtual-bezel/releases/latest/download/VirtualBezel-1.0.0-release.apk>

正式签名版（v1.0.0，APK Signature Scheme v2）。

> **从旧调试版升级**：调试版和正式版签名不同，不能覆盖安装。先卸载旧版，再装这个：
>
> ```bash
> adb uninstall com.cuberchi.virtualbezel
> ```
>
> 卸载会清掉应用内的设置（无障碍服务开关也需要重新打开一次）。

### 方式二：adb 安装

```bash
adb install -r VirtualBezel-1.0.0-release.apk
```

### 方式三：从 Actions artifact 下载

1. 打开 <https://github.com/CuberChi/wear-virtual-bezel/actions>
2. 点进最新一次绿色的 **Build Wear APK**
3. 页面底部 **Artifacts** → 下载 `virtual-bezel-release`
4. 解压得到 `VirtualBezel-1.0.0-release.apk`

签名信息：`CN=Virtual Bezel, O=CuberChi, C=CN`，证书 SHA-256 `ce7f1b60e3a2d472f3e2dcc1f7241423a4d9d06700a38139ed4a51d6cc35b9ae`，2048-bit RSA，有效期至 2056。

---

## 首次使用

1. 手表上打开「虚拟表圈」。
2. 点中间的 **「点按开启无障碍」** 胶囊 → 跳到系统无障碍设置。
3. 找到 **「虚拟表圈 · 边缘表圈服务」** 并开启（系统会弹权限说明，确认即可）。
4. 返回应用：状态变成「无障碍已开启」，系统悬浮层同时生效。
5. 回到表盘或任意应用，**沿屏幕最外圈画圆**试试：列表会随转动滚动，每转一格有一声轻震。

> 想临时关掉：打开应用点一下状态胶囊（「表圈已暂停」），或到系统无障碍设置里关闭服务。

### 关于边缘返回手势

Wear OS 的「从左边缘右滑 = 返回」和表圈共用屏幕边缘。如果发现转表圈时老是触发返回：

- 设置 → **边缘留白** 调到 `8–16 dp`，把感应环往屏幕里面挪一点（默认 0 是贴边的）；
- 或者把感应环只当成「上下滚动」用，返回仍然走系统手势。

---

## 设置项

| 设置 | 范围 | 默认 | 作用 |
| --- | --- | --- | --- |
| 灵敏度 | 1–10 | 6 | 每度滚动 0.35–2.33 dp（无级） |
| 表圈宽度 | 4–64 dp，步进 2 | 20 | 感应环厚度，可贴到几乎只有一条边 |
| 边缘留白 | 0–40 dp，步进 2 | 0 | 环到屏幕边缘的距离 |
| 最大滑动 | 24–240 dp，步进 8 | 160 | 一次松手注入的滑动上限 |
| 滚动方式 | 自动 / 滚动节点 / 手势滑动 / 实时旋转 | 自动 | 见下 |
| 震动强度 | 1–10 | 6 | 短震的振幅 |
| 震动时长 | 10–60 ms，步进 5 | 20 | 单次震动脉宽 |
| 触感反馈 | 开 / 关 | 开 | 每转 10° 一次短震 |
| 视觉提示 | 开 / 关 | 开 | 触摸时的边缘光弧 |
| 反向旋转 | 开 / 关 | 关 | 反转方向 |
| 本应用内隐藏 | 开 / 关 | 开 | 进本应用时撤掉系统悬浮层 |

**滚动方式怎么选（重要）**

系统同一时刻只允许一条手势流：`dispatchGesture()` 注入手势会取消当前正在进行的触摸——包括正按在表圈上的那根手指（[Android 文档 / SO](https://stackoverflow.com/questions/67498311/accessibilityservice-dispatched-gesture-stops-when-user-touch-the-screen/70439042#1)）。所以：

- **自动**（默认）：旋转时先对可滚动节点发 `ACTION_SCROLL_FORWARD / BACKWARD`，**实时跟手**；应用没有可滚动节点时，退回松手时的比例滑动。
- **滚动节点**：只走实时节点滚动；应用不支持时没反应。
- **手势滑动**：只走松手时的比例滑动，无级、最兼容。

想要「转动时列表实时跟手」，选**滚动节点/自动**；想要「按转动量精确滚、最兼容」，选**手势滑动**。

---

## 实时旋转（Shizuku，可选）

无障碍只能注入触摸，而注入触摸会取消你按着表圈的手——所以「实时」和「无级」在纯无障碍下只能二选一。要同时做到，必须注入**旋转事件**（`ACTION_SCROLL`），它不属于触摸流，不会打断手指；`ScalingLazyColumn` 等 Wear 列表对旋转事件是原生支持、平滑无级的。

注入旋转需要 `INJECT_EVENTS`（只有 shell/root 有），所以走 [Shizuku](https://shizuku.rikka.app/)：

1. 手表：设置 → 系统 → 开发者选项 → 打开「无线调试」，记下 IP 和端口。
2. 电脑上：
   ```bash
   adb pair <IP>:<配对端口>      # 输入手表上的配对码
   adb connect <IP>:<调试端口>
   ```
3. 安装并启动 Shizuku（<https://shizuku.rikka.app/download/>）：
   ```bash
   adb install -r Shizuku.apk
   adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
   ```
4. 手表打开本应用 → 设置 → 滚动方式 → **实时旋转（Shizuku）**，再到 设置 → 诊断 → **请求 Shizuku 权限**。
5. 回桌面转表圈：手指按着，列表应实时无级跟手；诊断里「旋转注入」会持续增加。

> Shizuku 服务需要重启后手动再启动一次。如果诊断显示 Shizuku 已授权、「旋转注入」在涨但列表不动，说明该应用不处理旋转事件。

---

## 诊断

设置 → **诊断**，可以直接看到哪一段断了：

| 项目 | 正常 | 说明 |
| --- | --- | --- |
| 无障碍服务 | 已连接 | 未连接 = 系统没把服务跑起来，回系统设置重开 |
| 悬浮层 | 已添加 | 未添加 = `addView` 被系统拒绝（最近错误里会写异常类型） |
| 触摸区域 | 已生效 | 失败 = 系统没接受圆形触摸区，点「重新尝试触摸区域」 |
| 触摸 / 步进 | 步进 > 0 | 触摸在涨但步进一直是 0：灵敏度太低，或环太窄 |
| 手势 发送/完成/拒 | 完成 > 0 | 拒 = `dispatchGesture` 被系统拒绝 |
| 节点 成功/失败 | — | 只在「滚动节点 / 自动」模式有意义 |

排查用的开关和按钮：

- **常显表圈**：让环一直淡淡显示，确认悬浮层到底有没有出现、在哪。
- **本应用内显示悬浮层**：在本应用里也能看到并触摸表圈，方便边调边试。
- **测试注入一次滑动**：不经过触摸，直接让服务注入一次长滑动。能滚动 → 问题在触摸/角度；不能滚动 → 问题在注入被系统拦。
- **边缘留白 8 / 16 / 24 / 32**：点一下立即生效。如果 8 dp 时「步进」一直是 0，说明边缘触摸被系统的返回手势吃掉了，改回 16–24 dp。

---

## 实现结构

```
app/src/main/java/com/cuberchi/virtualbezel/
├── MainActivity.kt                     // 单 Activity，Compose 入口，onResume 刷新服务状态
├── data/
│   ├── BezelSettings.kt                // 不可变设置模型 + 灵敏度→角度换算
│   └── SettingsStore.kt                // SharedPreferences + StateFlow 单例
├── bezel/
│   ├── BezelAccessibilityService.kt    // 无障碍服务：装配、前后台/锁屏/息屏联动
│   ├── BezelOverlayController.kt       // 悬浮窗增删、可见性决策、触摸区域失效兜底
│   ├── BezelOverlayView.kt             // 全屏 View：touchableRegion + 角度跟踪 + 光弧绘制
│   ├── BezelGeometry.kt                // 圆环几何、角度、Region 近似（160 个扇形楔块）
│   ├── RotationTracker.kt              // 纯 Kotlin 角度累加器（处理 ±180° 回绕）
│   ├── ScrollInjector.kt               // 滚动注入：节点 action / dispatchGesture，串行队列
│   ├── Haptics.kt                      // 震动封装（API 31 用 VibratorManager）
│   └── ServiceStatus.kt                // 判断服务是否已开启
└── ui/
    ├── BezelApp.kt                     // 路由：主页 / 设置 / 数值编辑 / 滚动方式
    ├── HomeScreen.kt                   // 中心数值 + 状态胶囊 + 设置入口
    ├── InteractiveBezel.kt             // 应用内实时预览（与悬浮层同一套几何/算法）
    ├── SettingsScreen.kt               // 设置列表
    ├── NumberEditorScreen.kt           // 大号 −/+ 数值编辑
    ├── ScrollModeScreen.kt             // 滚动方式选择
    ├── NumberKey.kt                    // 数值项元数据与读写
    ├── Components.kt                   // 自绘按钮/开关/图标
    └── Theme.kt                        // 调色板与 MaterialTheme
```

### 关键代码

**把窗口限制成圆环**（`BezelOverlayView.kt`）：

```kotlin
private val insetsListener = ViewTreeObserver.OnComputeInternalInsetsListener { info ->
    val region = touchRegion ?: return@OnComputeInternalInsetsListener
    info.setTouchableInsets(ViewTreeObserver.InternalInsetsInfo.TOUCHABLE_INSETS_REGION)
    info.touchableRegion.set(region)
}
```

Region 用 160 个扇形外接矩形求并集近似圆环（`BezelGeometry.buildTouchRegion`），环外和圆心都完全穿透。

**角度 → 步进**（`RotationTracker.kt`）：

```kotlin
var delta = angleDegrees - lastAngle
if (delta > 180f) delta -= 360f
if (delta < -180f) delta += 360f
residualDegrees += delta
val steps = (residualDegrees / degreesPerStep).toInt()
if (steps != 0) residualDegrees -= steps * degreesPerStep
return steps
```

**注入滚动**（`ScrollInjector.kt`）：手势只允许一个在飞，多出来的步进进 `pending` 队列（上限 ±3），避免快速旋转时把目标应用刷爆。

---

## 兼容性与已知限制

- **最低 Wear OS 3 / Android 11（API 30）**；`compileSdk 36`、`targetSdk 35`。Wear OS 3.5 / 4 / 5 都可用。
- 只支持**圆形表圈路径**；方形表盘上圆环内切，四角不感应。
- 滚动量是无级的（按转动角度比例），但**注入只能发生在松手之后**：手指按着时注入会取消你正在进行的触摸。想在转动过程中实时滚，只能用「滚动节点 / 自动」的档位式滚动。
- 没有 `INJECT_EVENTS` / root 权限，无法注入连续的 `MotionEvent` 轴事件，所以不是真正的 rotary input。
- 部分应用（自绘滚动、横向 Pager、地图、游戏）对手势/节点 action 响应不一致，切换「滚动方式」通常能解决。
- 系统边缘返回手势优先级可能高于悬浮层，用「边缘留白」规避。
- 无障碍服务被系统杀掉后会随系统重新绑定；不需要常驻前台服务。
- 悬浮层不读取、不截图、不上传任何屏幕内容；节点遍历只用于寻找可滚动容器。

---

## 构建

要求：JDK 17、Android SDK Platform 36、Gradle 8.14.3、AGP 8.13.2、Kotlin 2.2.21、Compose BOM 2025.08.00、Wear Compose 1.6.1。

```bash
# 调试包
gradle :app:assembleDebug
# 签名正式包（需要下面四个环境变量）
KEYSTORE_PATH=release.p12 \
KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=... \
gradle :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

或者用 Android Studio 直接打开根目录（Gradle 选本地 8.14.3 发行版，或先跑一次 `gradle wrapper` 生成 `./gradlew`），运行 `app` 配置。

**签名**：release keystore（PKCS12）不入库，只存在仓库的 Actions Secrets 里：

| Secret | 内容 |
| --- | --- |
| `KEYSTORE_B64` | keystore 的 base64 |
| `KEYSTORE_PASSWORD` | store 密码 |
| `KEY_ALIAS` | 密钥别名 |
| `KEY_PASSWORD` | 密钥密码 |

CI 在构建前把 `KEYSTORE_B64` 解码成 `app/release.p12`，`assembleRelease` 读取 `KEYSTORE_PATH` 等环境变量完成签名，然后用 `apksigner verify` 校验，最后把 APK 发到 Release。

CI 在 `.github/workflows/android.yml`：push 到 `main` 或手动 `workflow_dispatch` 时，用 Ubuntu runner 上的 JDK 17 + Gradle 8.14.3 构建签名 APK 并上传 artifact。以后每次升级只要用同一把 key 签名，就能覆盖安装。

---

## 备注

- 项目与三星电子无关，「Samsung」「Galaxy Watch」仅为描述兼容目标的商标。
- 代码以个人使用/学习为目的提供，按现状分发，不提供任何担保。
- 如果你只想在自己的表上试一下：装 APK → 开无障碍 → 沿着边缘转一圈。
