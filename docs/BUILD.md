# 构建指南

本文说明如何从源码构建极光漫画（Aurora Comic）。构建只需要 JDK、Android SDK 与网络访问，不依赖任何私有产物或预编译文件。

## 环境要求

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | 用于 Gradle 与 Kotlin 编译 |
| Android SDK Platform | 37 | `compileSdk` 为 37 |
| Android Build-Tools | 37.0.0 | `app` 模块显式指定该版本 |
| Gradle | 9.4.1 | 由 Wrapper 自动下载，无需手动安装 |
| Android Gradle Plugin | 9.2.1 | 由版本目录统一管理 |
| Kotlin | 2.4 | 由版本目录统一管理 |

工程默认为 Gradle 分配 4GB 堆内存；若构建环境内存紧张，可下调 `gradle.properties` 中 `org.gradle.jvmargs` 的 `-Xmx`，并保证磁盘有数 GB 可用空间（依赖缓存与构建产物）。

## 构建步骤

### 1. 获取源码

```bash
git clone https://github.com/3511440694huang-oss/aurora-comic.git
cd aurora-comic
```

### 2. 确认 JDK

```bash
java -version
./gradlew -version
```

`./gradlew -version` 输出中的 JVM 版本应为 21。若系统存在多个 JDK，可通过 `JAVA_HOME` 指定，或在 `gradle.properties` 中设置 `org.gradle.java.home`。使用 Android Studio 时，可在「Settings → Build, Execution, Deployment → Build Tools → Gradle」中把 Gradle JDK 设为 21。

### 3. 准备 Android SDK

通过 Android Studio 的 SDK Manager 安装 Android SDK Platform 37 与 Build-Tools 37.0.0，或使用命令行工具：

```bash
sdkmanager "platform-tools" "platforms;android-37" "build-tools;37.0.0"
```

不同版本的命令行工具对带次要版本的平台包命名可能不同，若提示找不到 `platforms;android-37`，先执行 `sdkmanager --list` 确认实际包名（例如 `platforms;android-37.0`）。

随后让 Gradle 找到 SDK，二选一：

- 设置环境变量 `ANDROID_HOME` 指向 SDK 根目录；
- 在仓库根目录创建 `local.properties`，写入 `sdk.dir=/path/to/android-sdk`，并替换为实际路径。

`local.properties` 属于本地配置，已被 `.gitignore` 排除，不要提交。

### 4. 构建 Debug 包

```bash
./gradlew :app:assembleDebug
```

产物为 `app/build/outputs/apk/debug/app-debug.apk`，可直接安装到设备：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Windows 环境将 `./gradlew` 换成 `gradlew.bat`。

### 5. 运行测试与静态检查

```bash
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug
```

`core` 的测试覆盖协议、令牌、响应解密、映射与分页等纯逻辑；`app` 的单元测试基于 Robolectric。测试不会读取真实账号，真实环境验证所需的凭据只从环境变量或本地忽略文件读取。

### 6. 构建 Release 包

Release 构建启用 R8 代码收缩、资源压缩与签名校验，需要自备签名证书。

生成证书（仅首次需要，`keytool` 会交互式询问密码）：

```bash
mkdir -p signing
keytool -genkeypair -v \
  -keystore signing/release.keystore \
  -alias aurora \
  -keyalg RSA -keysize 2048 -validity 10000
```

通过四个环境变量提供签名信息，变量名固定，不可改名：

```bash
export AURORA_RELEASE_KEYSTORE_FILE="$PWD/signing/release.keystore"
export AURORA_RELEASE_STORE_PASSWORD="<store-password>"
export AURORA_RELEASE_KEY_ALIAS="aurora"
export AURORA_RELEASE_KEY_PASSWORD="<key-password>"
./gradlew :app:assembleRelease
```

说明：

- 四个变量缺一不可，缺失时 `preReleaseBuild` 会直接失败并给出变量名，不会静默产出未签名安装包。
- `AURORA_RELEASE_KEYSTORE_FILE` 建议使用绝对路径；若使用相对路径，Gradle 会以 `app` 模块目录为基准解析。
- 证书与密码不得提交到仓库。`.gitignore` 已排除 `signing/`、`*.keystore` 与 `*.jks`。

产物为 `app/build/outputs/apk/release/app-release.apk`。构建完成后建议做两项检查：

```bash
"$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk
"$ANDROID_HOME/build-tools/37.0.0/aapt2" dump badging app/build/outputs/apk/release/app-release.apk | grep application-debuggable
```

第一条应输出 `Verifies`；第二条应无输出，表示正式包未携带 `application-debuggable` 标记。

## 安装说明

- 安装包为 APK，需要侧载安装；安装前请在系统设置中允许对应来源安装未知应用。
- 最低支持 Android 13（API 33）。
- 若设备上已安装同包名但签名不同的版本，覆盖安装会报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`。请先卸载旧版本再安装，卸载会清除应用内本地数据。

## 常见问题

**提示 `SDK location not found`**

未找到 Android SDK。设置 `ANDROID_HOME`，或在仓库根目录创建 `local.properties` 并写入 `sdk.dir`。

**提示找不到 `android-37` 平台**

确认已在 SDK Manager 中安装 API 37 的平台包。若命令行工具提供的是带次要版本的目录（如 `android-37.0`），以 `sdkmanager --list` 的包名为准；部分工具链仍按 `android-37` 查找，此时可在 SDK 的 `platforms/` 目录下为该平台建立同名的目录链接。

**提示 `Android Gradle plugin requires Java 21` 或 `Unsupported class file major version`**

Gradle 使用了较低版本的 JDK。执行 `./gradlew -version` 确认 JVM 为 21，并检查 `JAVA_HOME` 与 Android Studio 的 Gradle JDK 设置。

**提示 `Release signing is not configured`**

四个签名环境变量未全部提供，或 `AURORA_RELEASE_KEYSTORE_FILE` 指向的文件不存在。确认变量名与路径后重新执行；若在 Android Studio 中构建，需要在运行配置里同样注入这些变量。

**安装时报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`**

设备上的旧包与当前安装包签名不同。先卸载旧包再安装；卸载会清除本地书架、阅读进度等数据。

**Debug 包上动画卡顿**

Debug 构建未启用 R8，且安装期几乎不做 AOT 编译，Compose 动画表现不能代表正式包。性能问题请用 Release 包复现和验证，不要在 Debug 包上采样帧率。

**执行 `./gradlew` 提示 `Permission denied`**

拷贝或解压过程丢失了执行位，执行 `chmod +x gradlew` 后重试。

**依赖下载缓慢或超时**

工程已配置 Google、Maven Central 与阿里云镜像源。若仍无法访问，请检查网络代理设置；Gradle 守护进程不会自动继承 shell 的 `http_proxy`，需要在 `gradle.properties` 中配置 `systemProp.https.proxyHost` 与 `systemProp.https.proxyPort`，或在 Android Studio 的代理设置中配置。

**构建过程被系统终止**

通常是内存不足。可适当降低 `gradle.properties` 中 `org.gradle.jvmargs` 的 `-Xmx` 值，并关闭并行构建后重试。
