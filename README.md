# 闪星 · BSWeather

一个极简、毛玻璃质感的 Android 天气 App：模糊搜索地点，查看当地实时天气与未来七天预报。

- 体积：Debug APK 约 3 MB，Release 约 2 MB（远小于 100 MB 目标）
- 支持：Android 7.0（API 24）及以上
- 架构：项目不含任何 native 库，单个 APK 同时适配 **arm64-v8a / armeabi-v7a / x86 / x86_64**（主流 arm64 设备优先）
- 老设备：无 Compose、无 RenderScript、无 RenderEffect、无 Play Services，纯原生 View + 极轻量自绘模糊背景，低内存占用

---

## 一、如何运行

1. 解压本压缩包，得到 `ClearPaneWeather` 目录。
2. Android Studio → `File > Open`，选择 `ClearPaneWeather` 目录（不是 `app` 目录）。
3. 首次打开等待 Gradle Sync 自动完成（会自动下载 AGP 8.1.4 / Gradle 8.2.1 等依赖，需联网）。
4. 点击运行按钮，直接安装到模拟器或真机。

命令行构建（可选）：

```bash
cd ClearPaneWeather
./gradlew assembleDebug          # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease        # 未签名，需自行配置签名
```

环境要求：
- JDK 17（Android Studio 2022.3 及以上自带 JBR 17）
- Android Studio Flamingo / Hedgehog / Iguana / Jellyfish / Koala / Ladybug 等均可用（AGP 8.1.4）
- 编译SDK 34，最低运行 Android 7.0

> 如果本机 Gradle 版本更新，Android Studio 可能提示升级 AGP，按提示点 `Upgrade` 即可；也可以直接保持默认不升级。

---

## 二、功能

| 功能 | 说明 |
| --- | --- |
| 模糊搜索 | 输入「杭州」「西湖」「hangzhou」均可，返回多个候选地区供选择（来自 Open-Meteo Geocoding） |
| 当前天气 | 气温、天气状况、体感温度、云量、湿度、风向风速、降水概率、气压、日出日落 |
| 七日预报 | 今天/明天 + 星期，逐日天气图标、天气状况、降水概率、最低/最高温 |
| 一键定位 | 使用系统定位（GPS/网络），无需 Google Play 服务；定位失败可直接搜索 |
| 下拉刷新 | 手动刷新最新数据 |
| 离线缓存 | 记住上次城市与最近一次成功数据，断网时仍可查看（标注「离线缓存」） |
| 数据源 | [Open-Meteo](https://open-meteo.com)，完全免费、无需 API Key，无任何隐私上报 |

---

## 三、UI 设计说明

- 深色渐变底 + 天气色光斑，按天气状态（晴/多云/雨/雪/雷/雾、白天/夜间）自动切换配色；
- 背景由 `BackdropView` 在 44×80 的小位图上绘制渐变与光斑，再做 3 次盒式模糊后拉伸铺满屏幕——这是真正的「实时计算模糊」，但开销远低于 RenderScript/RenderEffect，在 Android 7 老机器上同样是流畅的；
- 所有卡片为 12% 白色半透明 + 1dp 亮边（`bg_glass.xml`），叠加在模糊背景上形成毛玻璃观感；
- 状态栏、导航栏颜色跟随当前天气配色联动。

---

## 四、目录结构

``
BSWeather/
├─ settings.gradle / build.gradle / gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/…         # 已内置 wrapper，可命令行构建
└─ app/
   ├─ build.gradle
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ java/com/marvis/simpleweather/
      │  ├─ MainActivity.kt                          # 交互、渲染、定位、搜索
      │  ├─ data/OpenMeteoApi.kt                     # 接口封装 + JSON 解析
      │  ├─ data/Prefs.kt                            # 城市记忆 + 离线缓存
      │  ├─ model/Models.kt                          # 数据模型
      │  ├─ ui/BackdropView.kt                       # 自绘毛玻璃背景
      │  ├─ ui/Palettes.kt                           # 天气配色
      │  └─ util/WeatherInfo.kt                      # WMO 天气码对照、风向
      └─ res/                                        # 布局、主题、图标
```

---

## 五、常见问题

1. **Sync 报 “Unsupported Gradle JDK”**：`Settings > Build, Execution, Deployment > Build Tools > Gradle > Gradle JDK` 选择 17。
2. **搜索没结果**：Open-Meteo 地理编码对中文小地名覆盖一般，建议用「城市 + 区县/景点」组合，如「杭州 西湖」；也可用拼音。
3. **定位无反应**：需要在系统里开启「位置信息」，并授予本应用定位权限；若设备无网络定位能力，请直接手动搜索城市。
4. **想改默认城市**：修改 `MainActivity.kt` 中的 `DEFAULT_PLACE`。
5. **想换单位（华氏度）**：在 `OpenMeteoApi.fetchForecastJson` 增加 `&temperature_unit=fahrenheit`。

---

数据来源：Open-Meteo（CC BY 4.0）。本项目代码可自由修改使用。

