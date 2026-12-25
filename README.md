# FeiPlay TV

面向 Android TV / 电视盒子的媒体播放器，基于 [Koreplay](https://github.com/ingriddaleusag-dotcom/Koreplay) 二次开发，兼容 TVBox 配置。

- 包名：`com.feiplay.tv`，arm64-v8a，Android 8.0+
- 内置界面与播放内核，无需安装插件；不内置任何影视源，接口由用户自行添加
- 遥控器焦点优化、白框焦点、奇异果/腾讯/Emby 首页布局、直播、短剧、追剧、弹幕

## 开源协议

本项目采用 **GNU Affero General Public License v3.0（AGPL-3.0）**，全文见 [LICENSE](LICENSE)。
上游 Koreplay 版权归 劈卡 所有，TVBoxOS、Media3、FFmpeg 等第三方组件遵循各自许可，
详见 [NOTICE](NOTICE)。分发修改版须保留版权与署名、标注修改、提供完整对应源码并以相同协议授权。

## 免责声明

FeiPlay 仅为本地播放客户端，不制作、不托管、不索引、不分发任何音视频内容，
不包含破解、去除 DRM 或绕过付费墙的功能。播放内容全部来自用户自行添加的第三方接口，
用户应确保其合法性并自行承担责任。软件按现状提供，不作任何担保。首次启动须同意免责声明后方可使用。

## 构建

需要 JDK 21、Android SDK/NDK 与 Gradle。预编译原生库（libnode、FFmpeg 等二进制）
不在本仓库内，来源与许可见 NOTICE，须按上游说明放入对应 jniLibs 目录后构建：

```bash
./gradlew :app-mobile:assembleUniversalDebug -PfeiplayKeystore=/path/to/your.keystore
```

签名钥匙不入库；不提供 `-PfeiplayKeystore` 时使用默认 debug 签名。
