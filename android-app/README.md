# 星夜 Android

原生 Kotlin / Jetpack Compose 客户端，与上层目录的 Web 项目共用产品和算法基准。最低 Android 8.0（API 26），无需 Google Play Services。

## 构建与安装

在安装了 JDK 17、Android SDK 35 和 Gradle 8.9 的环境中，从本目录执行：

```sh
gradle :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions 在 `main` 推送和手动触发时构建，APK 位于 `starry-night-debug-apk` 构建产物。debug APK 使用 Android 默认调试签名，不是发布签名。


## 数据与限制

- 使用 Open-Meteo 的 ECMWF IFS025、DWD ICON Global 和空气质量接口；请求失败使用与 Web 一致的演示数据，并在页面底部标注。历史气候不可用时不会伪造历史数据。
- 天文计算使用与 Web 锁定版本一致的 Astronomy Engine 2.1.19 Kotlin 源码，许可见 `ASTRONOMY-LICENSE.txt`。显示时间使用设备本地时区，跨时区观测点需留意时差。农历使用 Android ICU。
- 波特尔等级手动校准，天气指数、霞光、视宁度、透明度和云底均为估算。地图网格为周边天气估算；底图使用无需密钥的 OpenFreeMap / OpenStreetMap，并需要网络。
- 星空为有限亮星与行星位置的数学投影，不是相机图像识别。AR 按钮可在获得相机权限后叠加实时预览；未授权或设备缺少旋转矢量传感器时可通过手势控制。
- 自定义 OpenAI 兼容服务配置保存在应用私有偏好中；不配置或请求失败时使用本地规则。自定义服务使用 SSE 流式响应，文本按接收顺序即时显示；连接中断时保留已收到的内容。
- 不同屏幕密度、字体、帧率和传感器表现仍需在更多真机上进行视觉回归和性能验证。
