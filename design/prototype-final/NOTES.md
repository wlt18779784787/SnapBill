# 秒记 · 最终版原型说明（极简苹果风 · 单主题色 · Android 原生可实现）

打开 `index.html` 查看全部 21 个 390×844 手机画面。文件**单文件自包含**：CSS 内联、图标为内联 SVG、无任何外部 CSS/字体/图片/脚本/图标库引用。

- 仅浅色模式；深色模式不做。
- 唯一主题色 `#007AFF`；唯一允许的语义色是删除/危险操作 `#FF3B30`；分类图标全部为单色线条（默认 `#8E8E93`，选中 `#007AFF`），**没有彩色分类图标**。
- 金额一律黑色文字，用 `+` / `−` 区分收支，不用红绿。
- **零渐变、零毛玻璃、零多层阴影**（全文无 `gradient`、无 `blur`、无 `backdrop-filter`）。

## 1. 设计 Tokens

| Token | 值 | 用途 |
|---|---|---|
| 主题色 | `#007AFF` | 主按钮、选中态、输入框聚焦、链接、进度条 |
| 危险色 | `#FF3B30` | 仅删除/危险操作与错误图标 |
| 页面底色 | `#F2F2F7` | 手机页面背景 |
| 卡片/导航栏 | `#FFFFFF` | 卡片、分组列表、底部导航栏、弹窗 |
| 主文字 | `#1C1C1E` | 标题、正文、金额 |
| 次文字 | `#8E8E93` | 说明、时间、未选中图标 |
| 占位/弱化 | `#C7C7CC` | 输入框占位、禁用文字、chevron |
| 分割线 | `#E5E5EA` | 1px 细分割线、卡片描边 |
| 浅填充 | `#E9E9EE` | 分段控件底槽、禁用按钮、提示条底、图片占位 |
| 输入框描边 | `#D1D1D6` | TextInputLayout 未聚焦描边 |

**字号阶梯**：34（页面大标题）/ 22（当前模型名）/ 17（导航标题、弹窗标题）/ 16（列表标题、按钮、输入）/ 15（次级数值、结果行）/ 13（说明、分段、标签）/ 12（辅助）/ 11（Tab 文字）。
**字重**：大标题与关键数字 700，标题/按钮 600，列表标题 500，正文 400。
**圆角**：卡片/分组 16px；按钮/输入框/分段/提示条 12px；弹窗 18px；BottomSheet 顶部 20px；图标底块 10px。
**间距**：4 的倍数；页面左右边距 20px；卡片内边距 16px；列表行上下 11px、左右 16px，最小行高 54px；分组间距 12px；区块标题上 18px / 下 8px；按钮高 50px（小号 40px）。
**字体**：`-apple-system, "SF Pro Text", "PingFang SC", "Noto Sans SC", "Microsoft YaHei", sans-serif`。
安卓端**不打包任何字体文件**，直接用系统默认字体（Roboto + Noto Sans CJK，系统自动回退中文），省安装包体积。
**图标**：设计稿用内联 SVG；安卓端用 Vector Drawable / Material Symbols（Apache 2.0），通过 `tint` 切换 `#8E8E93` / `#007AFF`。

## 2. 画面清单（21 帧）与 Android 组件对应

| # | 画面 | Android 实现组件 |
|---|---|---|
| 01 | 首页 | 大标题 TextView / MaterialToolbar 大标题样式 · `MaterialCardView`（概览卡、最近账单）· `RecyclerView` · `BottomNavigationView` |
| 02 | 账单列表（本月） | `MaterialButtonToggleGroup`（singleSelection，今日/本周/本月/本年）· `RecyclerView` + `LinearLayoutManager` · `BottomNavigationView` |
| 03 | 账单空态 | `RecyclerView` 空数据时切换显示空状态布局 · `MaterialButton` |
| 04 | 账单编辑 | `TextInputLayout` + `TextInputEditText`（outlined，12dp 圆角）· `MaterialButtonToggleGroup`（支出/收入）· 点击行分别弹分类 BottomSheet、系统日期/时间选择器 · `MaterialButton`（保存 / 删除） |
| 05 | 分类选择 BottomSheet | `BottomSheetDialogFragment` + `RecyclerView`（`GridLayoutManager` 4 列，11 个固定分类）· 选中项改 tint 为 `#007AFF` |
| 06 | 日期选择弹窗 | `MaterialDatePicker.Builder.datePicker()` + `MaterialTimePicker`（时间分钟精度），**系统弹窗，不自绘**；结果格式 `YYYY-MM-DD HH:mm` |
| 07 | 删除确认弹窗 | `MaterialAlertDialogBuilder`（标题 + 正文 + 取消 + 删除） |
| 08 | 统计（本月） | `MaterialCardView` · `LinearProgressIndicator` 做分类占比条（不自绘饼图/柱状图）· `RecyclerView` · `BottomNavigationView` |
| 09 | 设置 | 分组列表（`RecyclerView` / `MaterialCardView`）· `BottomNavigationView` |
| 10 | 模型配置页 | `RecyclerView` 服务商列表 · `MaterialButton`「测试连接」· 内联提示布局或 `Snackbar` |
| 11 | 服务商配置页（DeepSeek） | `TextInputLayout`（`app:endIconMode="password_toggle"`）· `TextInputEditText` · `MaterialButton` |
| 12 | 当前模型选择 BottomSheet | `BottomSheetDialogFragment` + 单选列表（`RecyclerView`，右侧对勾 / `RadioButton`） |
| 13 | 文字记账 · 默认 | `TextInputLayout`（`multiline`）· `MaterialButton` |
| 14 | 文字记账 · 未配置模型 | 提示条布局 · `MaterialButton` 禁用态 · 跳转设置 |
| 15 | 文字记账 · 识别中 | `MaterialButton` 内嵌 `CircularProgressIndicator`（或 `ProgressBar` 小号）· 协程 `Dispatchers.IO` 请求 |
| 16 | 文字记账 · 成功 | `MaterialCardView` 结果卡 · `Snackbar.make(...).setText("已保存")` · 清空输入框 |
| 17 | 文字记账 · 失败 | 内联错误 TextView（红色 icon）或 `Snackbar` 错误提示；**不写库** |
| 18 | 图片记账 · 选择来源 ActionSheet | `BottomSheetDialogFragment`（拍一张 / 从相册选 / 取消）· 相册：`ActivityResultContracts.PickVisualMedia`（系统 Photo Picker）· 相机：`ActivityResultContracts.TakePicture` + `FileProvider` |
| 19 | 图片记账 · 识别中 | 系统返回的图片 Uri（`ImageView` 显示缩略图）· `CircularProgressIndicator` |
| 20 | 图片记账 · 成功 | `MaterialCardView` 结果卡 · `Snackbar`「已保存」 |
| 21 | 图片记账 · 错误 | 内联错误提示 + `MaterialButton`「去设置」；**不写库** |

### 其它技术约定
- **相册与拍照**：完全使用系统界面（Photo Picker / 系统相机），App 不画自定义相册、不做自定义相机；**不申请存储权限**，只需为相机输出配置 `FileProvider`。图片 Uri 直接用 `ContentResolver` / `HttpURLConnection` 上传，无需额外图片加载库。
- **网络**：`HttpURLConnection` + `org.json`，统一走 OpenAI 兼容的 `/chat/completions`；图片消息用 base64 `image_url`（data URL）。后台线程用 Kotlin 协程，避免主线程网络请求。
- **模型配置**：预置 DeepSeek（`https://api.deepseek.com/v1`，默认 `deepseek-chat`，不支持图片）、Kimi（`https://api.moonshot.cn/v1`，默认 `kimi-latest`，支持图片）、腾讯元宝（OpenAI 兼容地址，默认视觉模型）、自定义（接口地址 + 模型名 + API Key）。API Key 只存本机 `SharedPreferences`（建议 `EncryptedSharedPreferences`），不写死、不进代码库。
- **全局唯一「当前模型」**：文字和图片共用；若当前模型不支持图片（如 DeepSeek），图片记账提示换支持视觉的模型；未配置模型时文字/图片记账不可用并引导去设置。
- **识别成功后直接保存**（不二次确认），留在当前页显示结果卡 + Snackbar，可继续记下一笔；模型调用失败时提示原因且不保存。
- **固定 11 个分类**：餐饮、交通、购物、娱乐、医疗、教育、居住、通讯、工资、投资、其他；模型 Prompt 强制从中选择，非法值回退为「其他」。
- **数据库**：安卓自带 `SQLiteOpenHelper`，表结构与旧版一致（`bills` 表，`bill_time` 为 `YYYY-MM-DD HH:mm`）。
- **数据一致性（示例）**：本月支出 ¥1,238.50 = 居住 980.00 + 其他 125.00 + 餐饮 86.00 + 购物 62.50 + 交通 43.00；本月收入 ¥5,000.00；结余 ¥3,761.50。

## 3. 明确不做的效果

- ❌ 渐变（线性/径向）——所有色块都是纯色
- ❌ 毛玻璃 / 背景模糊（`RenderEffect` 也不做）
- ❌ 多层弥散阴影、装饰性光晕、玻璃拟态
- ❌ 自绘图表（饼图、柱状图、折线图）——只用 `LinearProgressIndicator` 表示占比
- ❌ 自定义相册 / 自定义相机 / 自定义日历——全部用系统组件
- ❌ 彩色分类图标、彩色徽章、多主题色
- ❌ 炫技动效（共享元素、视差、弹跳等）——只用 Material 默认反馈与简单 loading
- ❌ 深色模式（先只做浅色）
- ❌ 打包中文字体文件（用系统字体，控制安装包体积）

## 4. 文件

- `index.html`：单文件自包含画廊（21 个 390×844 手机框，含仿状态栏与 Home 指示条，每帧标注 Android 组件）。
- `NOTES.md`：本说明。
