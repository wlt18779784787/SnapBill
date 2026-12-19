# 秒记（SnapBill）

个人安卓记账 App：输入一句话或拍/选一张账单图片，由模型解析出金额、分类、时间并自动保存到本机 SQLite。界面为苹果风极简设计，只使用一个主题色（`#007AFF`），只做浅色模式。

## 目录

```
SnapBill/
├── android/            # 新版原生安卓工程（Kotlin + 原生 XML + Material Components）
├── design/             # HTML+CSS 界面原型（prototype-final 为定稿）
├── account_book/       # 旧版 Python + Kivy 实现（仅留作参考，不再构建）
└── .github/workflows/  # GitHub Actions：自动构建安卓调试 APK
```

## 功能

| 功能 | 说明 |
|---|---|
| 文字记账 | 输入一句话，调用当前配置的模型解析成账单并直接保存 |
| 图片记账 | 拍照或从系统相册选图，模型识别后自动保存（需要模型支持图片） |
| 账单列表 | 今日 / 本周 / 本月 / 本年分段筛选；点开可编辑金额、类型、分类、时间、备注，可删除 |
| 统计分析 | 本月收入 / 支出 / 结余 + 分类明细与占比条 |
| 设置 | 模型配置（DeepSeek / Kimi / 腾讯元宝 / 自定义 OpenAI 兼容接口）、测试连接、关于 |
| 本地存储 | 安卓自带 SQLite（`SQLiteOpenHelper`），数据只保存在本机 |

固定分类：餐饮、交通、购物、娱乐、医疗、教育、居住、通讯、工资、投资、其他。

## 模型配置

- 全局只有一个「当前模型」，文字记账和图片记账共用。
- 只填 API Key 即可，模型名和接口地址有默认值且可修改；自定义服务商需填写 OpenAI 兼容地址、模型名和 API Key。
- 未配置模型时文字记账和图片记账不可用，会提示去设置页配置。
- DeepSeek 的对话模型不支持图片：选 DeepSeek 为当前模型时图片记账会明确提示换支持看图的模型。
- API Key 只保存在本机 `SharedPreferences`，不写死在代码里。
- 网络请求使用系统 `HttpURLConnection` + `org.json`，协程在后台执行，失败时会提示原因且不保存账单。

## 技术栈

- 语言：Kotlin
- 界面：Android 原生 XML 布局 + Material Components（不用 Compose / Flutter）
- 页面组织：单 `MainActivity` + 5 个 Fragment + `BottomNavigationView`
- 数据：SQLite + `SQLiteOpenHelper`
- 异步：Kotlin 协程
- 选图/拍照：系统 Photo Picker / 系统相机（`FileProvider`），不申请存储权限
- 版本：`minSdk 24`、`targetSdk 35`、包名 `org.snapbill.app`

## 构建

### GitHub Actions（推荐）

推送到 `master` / `main` / `android-native` 分支或手动触发 `Build Android APK` workflow：

1. 打开仓库 Actions → 最新一次 `Build Android APK`；
2. 在 Artifacts 里下载 `miaojii-debug-apk`；
3. 传到安卓手机安装即可。

### 本地构建

需要 JDK 17 与 Android SDK（platform 35、build-tools 35）：

```bash
cd android
gradle assembleDebug
# 输出：app/build/outputs/apk/debug/app-debug.apk
```

## 界面原型

最终定稿原型：`design/prototype-final/index.html`（单文件，浏览器直接打开），设计规范与安卓组件对应表见 `design/prototype-final/NOTES.md`。
