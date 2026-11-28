# 极光漫画（Aurora Comic）

> 面向 Android 的第三方漫画阅读客户端，在 JMComicX 的基础上重做界面层，并系统性修复稳定性与性能问题。

## 简介

极光漫画（Aurora Comic）是一款使用 Kotlin 2.4 与 Jetpack Compose 构建的 Android 第三方漫画阅读客户端，界面组件基于 Miuix 0.9.4。项目由开源项目 [JMComicX](https://github.com/Sakura-TWT/JMComicX) 二次开发而来，沿用其协议层、网络层、图片处理与阅读能力，并保留上游署名与 GPL-3.0 许可。

1.0.0 版本重做了部分前端表现：悬浮胶囊底栏、以色调分层为基础的扁平界面、随滚动收起的顶栏、材料化页面转场与主题切换过渡。与此同时，修复了首次请求失败、配置变更导致页面重建、返回栈异常，以及转场与滚动路径上逐帧重组等一批问题。

本项目不运营内容源、不在服务器侧存储或分发任何漫画内容；应用内展示的数据来自用户主动访问的第三方服务，离线缓存与导出文件都由用户在本机主动触发、只落在本机。

## 特性

### 阅读

- 连续滚动阅读，可在章节目录中快速切换章节。
- 音量键翻页与沉浸阅读；离线阅读的进度保存在本地并可定位。
- 双击按触点缩放、双指调整倍率，缩放后可继续纵向跨页滚动。
- 按固定预算预取当前页前后若干页（上下各有一个上限），单页加载失败可独立重试，不影响已加载内容。

### 书架

- 书架条目管理，支持分组与自定义分组顺序。
- 排序方式包括名称、更新时间、最近阅读与最近添加，并支持倒序。
- 书架更新扫描与提醒，可逐本确认或批量确认新增章节。
- 观看历史的浏览与按条删除。

### 下载

- 按章节离线下载，支持暂停、继续、重试与删除。
- 已下载章节可完全离线阅读。
- 已完整下载的章节可导出为原图 ZIP 或阅读版 PDF，多章导出时自动打包。

### 发现

- 分类首页，支持下拉刷新与分页加载。
- 搜索支持标题、作者、标签、简繁体与作品编号，保留本地搜索历史。
- 「每周必看」与排行榜，排行榜提供日榜、周榜、月榜与总榜及分类筛选。

### 账号

- 账号登录、用户资料、漫画收藏与观看历史。
- 每日签到，可开启自动签到。
- 会话过期后自动恢复；无可恢复凭据时提示重新登录，并在登录成功后刷新原页面。

### 界面改造

- **悬浮胶囊底栏**：底栏离屏幕边缘悬浮，选中项为强调色胶囊，指示器跟手位移并在松手后吸附；按压缩小到 0.98，符合扁平交互语言。
- **扁平分层**：以画布、表面、色调三级表面色区分层级，1dp 发丝线代替边框，投影只保留给悬浮元素，不依赖 Material 的 elevation 体系。
- **滚动收起顶栏**：首页与书架的顶栏随下滑收起、上滑立即展开；收起过程只改变顶栏自身的绘制位移，不逐帧改动列表内衬。
- **材料化转场**：二级页面采用位移转场，详情页使用封面共享元素转场；转场期间只保留离散状态，动画进度在绘制阶段读取。
- **主题切换过渡**：深浅色切换以 280ms 的淡入遮罩完成，切换过程不重建整棵界面树。
- **关于页视觉**：低饱和流光背景配合前景模糊标题，随滚动产生位移与缩放。

## 下载

最新版本发布于 [Releases](https://github.com/3511440694huang-oss/aurora-comic/releases) 页面。

- 安装包以 APK 形式提供，需要通过侧载（sideload）安装。安装前请在系统设置中允许对应来源安装未知应用。
- 最低支持 Android 13（API 33）。
- 应用 ID 为 `com.aurora.comic`，与上游 JMComicX（`dev.jmx.client`）不同，因此两者可以同时安装，互不覆盖。
- 如曾安装过本项目的早期测试包，请先卸载再安装：签名变更会导致覆盖安装失败（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`），卸载同时会清除应用内本地数据。
- 应用内「检测更新」从本仓库的 Releases 读取版本信息。

## 构建

构建需要 JDK 21 与 Android SDK 37。Gradle 由 Wrapper 提供，无需单独安装。

| 依赖 | 版本 |
| --- | --- |
| JDK | 21 |
| Android SDK Platform | 37 |
| Android Build-Tools | 37.0.0 |
| minSdk / targetSdk | 33 / 37 |
| Gradle | 9.4.1（Wrapper） |
| Android Gradle Plugin | 9.2.1 |
| Kotlin | 2.4 |

检出源码后执行：

```bash
git clone https://github.com/3511440694huang-oss/aurora-comic.git
cd aurora-comic
./gradlew :app:assembleDebug
```

Debug 包输出到 `app/build/outputs/apk/debug/app-debug.apk`。Windows 环境使用 `gradlew.bat`。

正式包需要自备签名证书，构建脚本从以下四个环境变量读取签名信息：

```bash
export AURORA_RELEASE_KEYSTORE_FILE="$PWD/signing/release.keystore"
export AURORA_RELEASE_STORE_PASSWORD="<store-password>"
export AURORA_RELEASE_KEY_ALIAS="<key-alias>"
export AURORA_RELEASE_KEY_PASSWORD="<key-password>"
./gradlew :app:assembleRelease
```

四个变量缺一不可，缺失时 `preReleaseBuild` 会直接失败，不会静默产出未签名安装包。Release 构建启用 R8 代码收缩与资源压缩，产物位于 `app/build/outputs/apk/release/app-release.apk`。签名文件不应提交到仓库，`.gitignore` 已排除 `*.keystore`、`*.jks` 与 `signing/` 目录。

完整的环境准备、sdkmanager 安装命令与常见问题见 [docs/BUILD.md](docs/BUILD.md)。Android 构建工具的通用说明可参考 [Android 开发者文档](https://developer.android.com/studio/build)。

## 项目结构

```text
aurora-comic/
├── app/                         Android 应用：Compose 页面、导航、阅读器与设置
│   └── src/main/kotlin/…
│       ├── gemini/              Gemini 设计系统：色板、字级、胶囊底栏
│       └── effect/              动效层：模糊栏、标签指示器、背景与阻尼动画
├── core/                        协议、网络、加解密、线路、图片还原与诊断
├── docs/                        构建与发布文档
├── gradle/libs.versions.toml    依赖版本目录
├── version.properties           统一版本号
└── README.md
```

- `:app` 负责 Android 与界面相关能力：Compose 页面、Miuix 组件、导航与转场、阅读器状态、下载管理与本地设置。页面不直接拼接接口凭据，也不自行处理响应解密。
- `:core` 是不依赖 Android UI 的 Kotlin 模块：API 路由、请求与响应模型、令牌与协议常量、动态线路与测速、Cookie 与会话、AES 响应解密、章节模板解析与图片还原。
- `effect` 层集中实现动效与背景：悬浮栏、标签指示器、流光背景、液态玻璃组件与临界阻尼拖拽动画。
- `gemini` 设计系统集中定义本次改造的色板、圆角、间距、字级与缓动，并实现胶囊底栏。

模块依赖方向固定为 `:app -> :core`。

## 设计与实现说明

- **以色调分层替代边框**：界面不使用 Material 的 `Card` 与 elevation，而是通过画布色、表面色与色调表面色区分层级，配合 1dp 发丝线划定边界，投影只用于真正悬浮的元素。这样在深浅色下都能保持干净的层次，也不需要依赖系统版本的光影能力。
- **只读状态用 `derivedStateOf` 折叠**：动画进度不参与组合判断，而是折叠成「是否停稳」「覆盖度分档」这类离散状态，只有离散值真正变化时才触发重组，避免整棵界面树随动画逐帧重组。
- **动画值只在 `graphicsLayer` 中读取**：位移、缩放与透明度统一放在绘制阶段读取，列表内衬、内容边距等布局参数保持常量，避免滚动与动画期间反复触发测量与重新组合。

## 上游与致谢

本项目基于 [Sakura-TWT/JMComicX](https://github.com/Sakura-TWT/JMComicX)（GPL-3.0）二次开发，感谢上游作者及所有贡献者。协议行为与移动端实现亦参考了上游文档中列出的开源项目。

本次界面改造、稳定性修复与性能排查的完整记录见 [GEMINI-CHANGES.md](GEMINI-CHANGES.md)，按版本汇总的用户侧变更见 [CHANGELOG.md](CHANGELOG.md)。

第三方依赖的名称、许可协议与项目地址，可在应用内「关于」→「第三方开源库」中查看。

## 许可

本项目以 GNU General Public License v3.0 发布，完整条款见 [LICENSE](LICENSE)，协议全文亦可在 [GNU 官网](https://www.gnu.org/licenses/gpl-3.0.html) 查阅。

任何分发本项目或其衍生作品的行为，均须同样以 GPL-3.0 协议开放完整对应源码，并保留上游版权声明与署名信息。

## 免责声明

本项目为第三方客户端，与任何内容提供方均无隶属、合作、授权或官方认可关系。应用内展示的内容均来自用户主动访问的第三方服务；本项目不运营内容源、不提供内容检索服务、不在服务器侧存储或分发任何内容。离线缓存、历史记录与导出文件均为用户在本机主动产生，仅保存在本机。

作品、图片、文字、评论及相关内容的版权归原作者与权利方所有。本项目仅供学习、研究与技术交流使用，不提供任何商业化服务，也不对第三方服务的可用性、完整性与准确性作出保证。

使用者应自行确认并遵守所在地法律法规、平台规则与服务条款，并对账号登录、内容访问、下载缓存等行为自行承担责任。若权利方认为本项目存在不当引用，请通过仓库的 Issues 功能联系维护者处理。
