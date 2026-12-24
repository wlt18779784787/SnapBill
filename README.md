# 秒记（SnapBill）

个人安卓记账 App：输入一句话或拍/选一张账单图片，由模型解析出金额、分类、时间并保存到本机 SQLite。界面采用 Apple 风格的全量 Soft Focus 设计，以暖纸色为底、`#176BFF` 为通用主题蓝，底部导航使用严格的 `#1E75E8` 专用强调色与中性白/灰 Liquid Glass 材质。

当前版本：**v1.0.22**（`versionCode 23`，`minSdk 24`，`targetSdk 35`，包名 `org.snapbill.app`）。

## 下载

- **GitHub Release（推荐）**：https://github.com/wlt18779784787/SnapBill/releases/download/v1.0.22/miaojii-v1.0.22.apk
- **raw 镜像（国内备用）**：https://raw.githubusercontent.com/wlt18779784787/SnapBill/update-channel/miaojii-v1.0.22.apk
- **GitHub Pages 镜像**：https://wlt18779784787.github.io/SnapBill/miaojii-v1.0.22.apk
- **更新清单**：https://raw.githubusercontent.com/wlt18779784787/SnapBill/update-channel/latest.json

Debug 与 Release 使用同一签名，后续版本可直接覆盖升级。安装包只包含 Android 原生实现，不依赖外部服务即可完成本地记账。

## 全量界面覆盖（30 / 30）

设计定稿位于 `design/redesign-ios-2026/`。下面的 30 个关键画面不是静态示意，均已映射到 Android 原生 Fragment、BottomSheet、空态、加载态、错误态或完成态：

| 分组 | 设计画面 | 原生实现 |
|---|---|---|
| 核心账本 | 账单 · 月视图 | `BillListFragment` + `BillAdapter` + `LiquidGlassDockView` |
| 核心账本 | 洞察 · 支出 | `InsightsFragment` + `InsightsDonutView` + `InsightWeeklyBarsView` |
| 核心账本 | 账单 · 深色 | 同一页面 + `values-night` / `drawable-night` 主题资源 |
| 核心账本 | 空白账本 | `BillListFragment` 的空状态与下一步操作 |
| 记账确认 | 记一笔 · 半屏面板 | `QuickAddSheet`（金额、分类、备注、保存、说一句、扫小票） |
| 记账确认 | 说一句 · 输入 | `AddBillFragment` 文本输入态、示例与模型提示 |
| 记账确认 | 说一句 · 识别中 | `AddBillFragment` 扫描态、阶段进度与阶段说明 |
| 记账确认 | 说一句 · 确认结果 | `AddBillFragment` 结果态 + AI 草稿编辑 |
| 记账确认 | 扫小票 · 预览 | `ImageSourceSheet` + `AddBillFragment` 图片预览态 |
| 记账确认 | 扫小票 · 读取中 | `AddBillFragment` 图片扫描态、扫描线与阶段进度 |
| 记账确认 | 识别失败 | `AddBillFragment` 错误态、保留内容、重试、更换模型、手动记录 |
| 记账确认 | 账单详情 | `BillEditFragment`（金额、类型、分类、子分类、时间、备注、删除） |
| 记账确认 | 分类选择 | `CategorySheet` + `SubcategorySheet` 的 11 类图标网格 |
| 记账确认 | 删除确认 | `ConfirmAction` + `BillDeletion` 确认与 Snackbar 撤销 |
| 记账确认 | 待确认账单 | `PendingBillsFragment` 列表、确认、忽略、撤销与详情入口 |
| 记账确认 | 待确认已清空 | `PendingBillsFragment` 完成空状态 |
| 设置识别 | 设置 · 浅色 | `SettingsFragment` 状态面板与全部功能入口 |
| 设置识别 | 设置 · 深色 | 同一页面 + 主题持久化与深色资源 |
| 设置识别 | 模型与识别 | `ModelSettingsFragment` 当前模型卡、模型切换、手动记账与连接测试 |
| 设置识别 | 添加模型 | `ModelAddSheet` 服务商选择与能力说明 |
| 设置识别 | 服务商配置 | `ProviderConfigFragment` 表单、密钥显隐、高级配置、内联测试状态 |
| 设置识别 | 智能记账 | `SmartBookkeepingFragment` 来源开关、权限状态与隐私边界 |
| 设置识别 | 识别平台 | `PlatformAccessibilityFragment` 8 个平台双列卡片与状态 |
| 数据系统 | 时间范围 | `PeriodPickerSheet` 快捷范围与第二层月历 |
| 数据系统 | 预算设置 | `BudgetSheet` 实时预览、快捷金额、保存与清除 |
| 数据系统 | 商户规则 | `MerchantRulesFragment` 搜索、列表与空状态 |
| 数据系统 | 新增 / 编辑商户规则 | `MerchantRuleSheet` 商户关键词、分类选择与删除确认 |
| 数据系统 | 导出账单 | `ExportFragment` 范围、数量、空范围和失败态 |
| 数据系统 | 导出完成 | `ExportFragment` 文件身份、打开与分享 |
| 数据系统 | 分类账单 | `SubcategoryBillsFragment` 账单行、删除撤销与编辑 |

额外原生实现：`DateTimePickerSheet` 日期时间选择、`AboutFragment` 关于与隐私说明、检查更新下载与安装流程。

## 设计规范

- **通用主题蓝**：`#176BFF`，用于页面主要操作、选中状态和开关开启态。
- **Dock 专用蓝**：`#1E75E8`，仅用于选中导航项的图标 / 文字、加号图标与加号按下时的极淡辉光。
- **中性 Liquid Glass**：Dock 主胶囊与独立加号只使用中性白 / 灰半透明渐变、白色镜面边框与中性投影，不包含任何蓝色渐变。
- **Dock 结构**：左侧三槽胶囊（账单 / 洞察 / 设置）+ 右侧独立 `64dp` 圆形加号；选中白玻璃胶囊支持弹簧滑动、拖动擦选、最大 `1.18` 倍横向拉伸和松手吸附。
- **内容穿透**：三张根页面列表底部预留安全空间并设置 `clipToPadding=false`，内容可滚动到玻璃 Dock 下方。
- **动效与反馈**：主要按钮按压缩放回弹，分段控件滑动过渡，快捷分类采用一枚滑动玻璃胶囊连续着色，账单行左滑 1:1 跟手并在越界时提供橡胶阻力；Dock 玻璃静态材质预渲染、静止后停止逐帧刷新，页面标题、卡片与列表从上方 18dp 处依次淡入、缩放并弹性归位，Sheet 统一从底部滑入并贴合安全区。
- **圆角层次**：设置卡片、分组行、图标容器与所有子设置页统一采用圆角轮廓，按压反馈不会穿透父卡片圆角。
- **自动更新提示**：启动后在后台检查 `update-channel` 清单；发现新版本会从底部唤起液态玻璃更新面板，展示版本、发布说明与安装包大小，支持进度下载、SHA-256 与签名校验、未知来源权限返回后续接安装。静默检查失败不会打扰用户，设置页仍可手动检查。
- **深浅主题**：暖纸底 `#F3F1EB`、深墨总览卡与语义色（薄荷绿 / 珊瑚红 / 金色）在深色模式下同步适配。

## 功能

| 功能 | 说明 |
|---|---|
| 快捷记账 | 底部加号打开贴底 Liquid Glass 面板，支持金额、常用分类、备注，以及扫小票 / 说一句入口 |
| 自动更新 | 每次冷启动先在后台查询最新清单，有新版本时自动弹出更新 Sheet；下载、校验与安装权限恢复串成一条流程 |
| 文字记账 | 输入一句话，调用当前配置的模型解析成分笔结果，确认后保存 |
| 图片记账 | 拍照或从系统相册选图，模型识别后进入可编辑结果，确认后保存（需要模型支持图片） |
| 账单列表 | 今日 / 本周 / 本月 / 今年 / 自定义范围；按日分组；左滑删除；点开可编辑金额、类型、分类、时间、备注 |
| 洞察统计 | 支出 / 收入切换、时间范围、上周 / 下期对比、环形占比、分类排行、周趋势与预算进度 |
| 待确认账单 | 自动识别结果先进入确认缓冲带；确认后入账，忽略后可撤销，确认前不计入账本和统计 |
| 模型配置 | DeepSeek / Kimi / 腾讯元宝 / 自定义 OpenAI 兼容接口；当前模型、配置表单、连接测试与手动记账切换 |
| 智能记账 | 通知使用权、无障碍权限、微信 / 支付宝来源开关、8 个页面识别平台选择与隐私说明 |
| 数据管理 | 商户规则搜索 / 新增 / 编辑 / 删除；按月 / 按年 / 自定义范围导出 Excel；检查更新与安装 |
| 本地存储 | SQLite（`SQLiteOpenHelper`）；API Key 存于 `SharedPreferences`，不写死、不进入导出文件 |

固定分类：餐饮、交通、购物、娱乐、医疗、教育、居住、通讯、工资、投资、其他。

## 模型配置

- 全局只有一个「当前模型」，文字记账和图片记账共用。
- 只填 API Key 即可，模型名和接口地址有默认值且可修改；自定义服务商需填写 OpenAI 兼容地址、模型名和 API Key。
- 未配置模型时文字记账和图片记账不可用，会提示去设置页配置。
- DeepSeek 的对话模型不支持图片：选 DeepSeek 为当前模型时图片记账会明确提示换支持看图的模型。
- API Key 只保存在本机 `SharedPreferences`，不写死在代码里。
- 网络请求使用系统 `HttpURLConnection` + `org.json`，协程在后台执行；失败时提示原因且不保存账单。

## 技术栈

- 语言：Kotlin
- 界面：Android 原生 XML 布局 + Material Components（不用 Compose / Flutter）
- 页面组织：单 `MainActivity` + 根页面与详情 Fragment；底部为自绘 `LiquidGlassDockView`
- 数据：SQLite + `SQLiteOpenHelper`
- 异步：Kotlin 协程
- 选图 / 拍照：系统 Photo Picker / 系统相机（`FileProvider`），不申请存储权限
- 主题：`AppCompatDelegate` + `values-night` / `drawable-night`
- 发布：GitHub Actions 构建 APK、创建 GitHub Release 并更新 `update-channel` 分支

## 构建与验证

### 本地完整验证

需要 JDK 17 与 Android SDK（platform 35、build-tools 35）：

```bash
cd android
gradle --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease
```

输出：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk
```

当前的自动验证结果：

- 单元测试：10 个测试类，共 **51** 项，failures / errors / skipped 均为 0
- Android Lint：**0 error**
- `assembleDebug`、`assembleRelease`：均成功
- 静态交互审计：30 个设计画面均有原生实现，未发现 `TODO / FIXME / NotImplemented` 业务桩
- 运行环境无真机或模拟器，因此未做真机视觉截图验收；真机安装与视觉检查需在设备上完成

### GitHub Actions

推送到 `master` / `main` / `android-native` 分支或推送 `v*` tag 时，`Build Android APK` workflow 会：

1. 构建 Debug APK 并上传 Actions Artifact；
2. 遇到 `v*` tag 时创建或更新 GitHub Release，并上传 `miaojii-v1.0.22.apk`；
3. 同步生成 `update-channel` 分支的 APK、`index.html` 与 `latest.json`。

## 设计稿

- 可交互原型：`design/redesign-ios-2026/index.html`（浏览器直接打开，无需构建）
- 视觉样式：`design/redesign-ios-2026/styles.css`
- 交互状态与 30 画面：`design/redesign-ios-2026/app.js`
- 设计约束：`design/redesign-ios-2026/NOTES.md`
