# 虚拟MFA

安卓离线虚拟 MFA（TOTP / HOTP）验证器，兼容 Google Authenticator、Microsoft Authenticator 标准算法。
纯本地运行，**不申请网络权限**，密钥经 Android Keystore 加密存储。

<p>
<img src="docs/screenshots/01-main.png" width="30%" alt="账户列表" />
<img src="docs/screenshots/02-add.png" width="30%" alt="手动添加" />
<img src="docs/screenshots/03-settings.png" width="30%" alt="设置" />
</p>

## 功能

- **TOTP / HOTP**：RFC 6238 / RFC 4226 标准实现，支持 SHA1 / SHA256 / SHA512，6 位或 8 位验证码，自定义周期
- **添加账户**：摄像头扫码（CameraX + ZXing，支持手电筒），或手动输入 Base32 密钥 / 直接粘贴 `otpauth://` 链接自动识别
- **账户列表**：大号等宽验证码、平滑倒计时环（剩余 ≤5 秒变红）、点击复制（Android 13+ 标记为敏感内容，60 秒后自动清空剪贴板）、搜索、排序、编辑、删除
- **HOTP 支持**：计数器模式，一键生成下一个验证码
- **加密备份**：口令加密导出 / 导入（PBKDF2-HMAC-SHA256 12 万次迭代 + AES-256-GCM），通过系统文件选择器（SAF）保存，无需存储权限
- **安全存储**：账户密钥由 Android Keystore 派生的主密钥 AES-GCM 加密后落盘
- **界面**：Material 3 / Material You 动态取色、深色模式、edge-to-edge 全面屏适配、防截屏开关
- **兼容性**：Android 8.0（API 26）及以上；targetSdk 35，Android 15/16（含小米 HyperOS）已验证

## 安装

1. 下载或自行构建 `app-debug.apk`
2. 传到手机安装（首次需允许「安装未知应用」）
3. 打开「虚拟MFA」→ 右下角 `+` → 扫码 / 手动输入

## 构建

环境要求：JDK 17+、Android SDK Platform 35 与 Build-Tools 35.0.0（Gradle 8.7 + AGP 8.6.1，可直接用 Android Studio 打开）。

```bash
# 构建 debug APK
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 运行单元测试
./gradlew testDebugUnitTest
```

Windows 下使用 `gradlew.bat`。若 `services.gradle.org` 无法访问，可将
`gradle/wrapper/gradle-wrapper.properties` 中的 `distributionUrl` 换成可用镜像，例如：

```properties
distributionUrl=https\://mirrors.cloud.tencent.com/gradle/gradle-8.7-bin.zip
```

## 使用说明

### 添加账户

- **扫码**：点击 `+` → 扫码添加，对准服务商提供的 `otpauth://` 二维码。识别后确认账户信息即保存。
- **手动**：点击 `+` → 手动输入。填写发行方与账户名，粘贴 Base32 密钥；
  也可直接把完整的 `otpauth://totp/...?secret=...` 链接粘贴到密钥框，会自动解析全部参数（类型、算法、位数、周期）。
  非标准参数（SHA256、8 位、自定义周期、HOTP）在「高级选项」中设置。

### 日常使用

| 操作 | 说明 |
| --- | --- |
| 点击账户卡片 | 复制当前验证码（同时触感反馈） |
| 长按账户卡片 | 编辑 / 删除 |
| HOTP 卡片「→」 | 生成下一个验证码（计数器 +1 并持久化） |
| 右上角搜索 | 按发行方 / 账户名筛选 |
| 右上角菜单 | 排序、导出备份、导入备份、设置 |

### 备份与迁移

- **导出**：菜单 → 导出备份 → 设置口令（至少 6 位）→ 选择保存位置，得到 `.mfabak` 文件
- **导入**：菜单 → 导入备份 → 选择文件 → 输入口令 → 选择「合并」（跳过重复）或「覆盖」
- 备份文件为口令加密，口令丢失无法恢复；导出时请妥善保管

### 设置

- **主题**：跟随系统 / 浅色 / 深色（Android 12+ 自动套用壁纸动态取色）
- **防截屏**：默认开启，禁止在验证码页面截屏 / 录屏
- **自动清空剪贴板**：默认开启，复制验证码 60 秒后自动清除

## 安全设计

| 项 | 实现 |
| --- | --- |
| 网络 | 无 `INTERNET` 权限，代码中不含任何网络调用，数据不出本机 |
| 静态存储 | 账户 JSON 由 Android Keystore 主密钥（AES-256-GCM）加密后写入内部存储 |
| 备份 | PBKDF2-HMAC-SHA256（120,000 次）+ 随机盐 + AES-256-GCM |
| 剪贴板 | Android 13+ 写入 `EXTRA_IS_SENSITIVE` 标记，60 秒后自动清空 |
| 截屏 | `FLAG_SECURE`（可在设置中关闭） |
| 系统备份 | `android:allowBackup="false"`，禁止云备份带走密文 |

> 验证码基于手机系统时间计算，与服务器时间偏差过大会导致验证失败，请保持系统时间自动同步。

## 项目结构

```
app/src/main/java/com/tools/virtualmfa/
├── otp/          Base32 编解码、HOTP/TOTP 算法、otpauth URI 解析
├── crypto/       Keystore 主密钥加解密、备份口令加密
├── data/         账户模型、JSON 序列化、加密仓库、偏好设置
└── ui/           主列表、扫码、手动添加、编辑、设置、倒计时环、取景框
app/src/test/     RFC 4226/6238 官方向量、Base32、URI、加密、序列化单元测试
```

## 测试

共 28 个单元测试，覆盖：

- RFC 4226 附录 D HOTP 测试向量（10 组）
- RFC 6238 附录 B TOTP 测试向量（SHA1/SHA256/SHA512 × 6 时间点）
- RFC 4648 Base32 编解码向量、容错（小写 / 空格 / 连字符）
- `otpauth://` URI 解析、编码、往返一致性
- 备份加密往返、错误口令、篡改检测
- 账户 JSON 序列化往返

```bash
./gradlew testDebugUnitTest
```

`app/src/test/java/com/tools/virtualmfa/ScreenshotTest.kt` 用 Robolectric 原生渲染真实布局，
生成 README 中的界面截图（输出到 `app/build/screenshots/`，首次运行会下载约 190 MB 的
Android 运行时 jar）。复制该目录下的 PNG 到 `docs/screenshots/` 即可更新文档配图。

## 常见问题

**Q：导入备份提示「备份文件无效或口令错误」？**
口令错误与文件损坏都会抛出同一提示，请先确认口令；文件需为本应用导出的 `.mfabak`。

**Q：验证码与服务器不一致？**
请检查手机「日期与时间」是否开启自动同步，系统时间偏差超过一个周期（默认 30 秒）即会校验失败。

**Q：换机后账户没了？**
密钥由设备级 Keystore 加密，不随系统备份迁移。请提前导出备份，在新设备导入；导入后密钥会以新设备主密钥重新加密。

**Q：可以在电脑上运行吗？**
本项目是原生 Android 应用，需要 Android 8.0+ 设备或模拟器。

## 许可证

仅供学习与个人使用。如用于商业分发请自行评估合规性并补充许可证文件。