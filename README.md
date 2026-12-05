# 星夜 · 观星条件

移动端优先的观星天气页面，使用 React、TypeScript、Vite、Astronomy Engine、Leaflet 与 Open-Meteo。

## 启动

```bash
npm install
npm run dev
```

打开终端给出的本地地址。生产构建：`npm run build`。

## 数据与限制

- 天气请求 ECMWF IFS 和 DWD ICON 全球模型；空气质量请求 Open-Meteo Air Quality。网络失败时使用演示数据并在页面底部标注。部分模型或日期可能缺少变量，应用会使用估算默认值。15 日末尾及 ICON 的有效时效以接口实际返回为准。
- 波特尔等级由用户手动校准，默认 5 级，不是实测光污染。观星指数、霞光、视宁度、透明度和云底高度均为经验估算，不是专业预报。
- 地图网格通过周边实时气象样本计算；无法获取数据时不显示网格。地图底图需要网络。
- 气候图使用上一完整自然年的日平均云量，柱高为 100% 减平均云量，不等于历史实测晴夜率。
- 星图为有限亮星表及四颗行星的地平坐标投影，不是真实相机图像识别。摄像头和设备方向权限受浏览器、HTTPS 与设备支持限制。
- 月球使用程序化纹理和近似明暗遮罩，不是高精度真实月面纹理。应用目前按浏览器本地时区显示日期和时刻；跨时区观测点需要自行留意时差。
- 可选的 OpenAI 兼容接口配置保存在浏览器本地存储；未配置或请求失败时使用本地规则分析。配置服务需允许浏览器跨域请求。

## Android 应用

原生 Android 应用源码及构建说明见 [android-app](android-app/README.md)。

## 许可证

本项目以 [GNU GPL v3.0](LICENSE) 发布。第三方组件保留其各自许可证，包括 [Astronomy Engine](android-app/ASTRONOMY-LICENSE.txt) 和 [DM Sans](android-app/DM-SANS-LICENSE.txt)。
