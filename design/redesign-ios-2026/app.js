const ICONS = {
  receipt: '<path d="M6.5 3.5h11v17l-2.75-1.75L12 20.5l-2.75-1.75L6.5 20.5z"/><path d="M9.3 8h5.4M9.3 12h5.4"/>',
  chart: '<path d="M4 19V9M10 19V5M16 19v-8M22 19H2"/>',
  sliders: '<path d="M4 7h5m4 0h7M4 17h9m4 0h3"/><circle cx="11" cy="7" r="2"/><circle cx="15" cy="17" r="2"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  x: '<path d="m6 6 12 12M18 6 6 18"/>',
  check: '<path d="m5 12 4.2 4.2L19 6.5"/>',
  chevronRight: '<path d="m9 5 7 7-7 7"/>',
  chevronLeft: '<path d="m15 5-7 7 7 7"/>',
  chevronDown: '<path d="m6 9 6 6 6-6"/>',
  arrowLeft: '<path d="M19 12H5m6-6-6 6 6 6"/>',
  arrowUp: '<path d="M12 19V5m-6 6 6-6 6 6"/>',
  calendar: '<rect x="3.5" y="5" width="17" height="15.5" rx="4"/><path d="M8 3v4M16 3v4M3.5 10h17"/><path d="M8 14h.01M12 14h.01M16 14h.01M8 17.3h.01M12 17.3h.01"/>',
  sparkles: '<path d="m12 3 1.25 3.75L17 8l-3.75 1.25L12 13l-1.25-3.75L7 8l3.75-1.25z"/><path d="m18.5 13 .8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8zM5 14l.7 1.8L7.5 16.5l-1.8.7L5 19l-.7-1.8-1.8-.7 1.8-.7z"/>',
  scan: '<path d="M8 3H5a2 2 0 0 0-2 2v3M16 3h3a2 2 0 0 1 2 2v3M8 21H5a2 2 0 0 1-2-2v-3M16 21h3a2 2 0 0 0 2-2v-3M4 12h16"/>',
  message: '<path d="M4 5.5h16v11H9l-5 4z"/><path d="M8 9.5h8M8 12.8h5"/>',
  pencil: '<path d="m4 20 4.4-1 10.9-10.9a2.15 2.15 0 0 0-3.04-3.04L5.36 15.96z"/><path d="m14.8 6.5 3 3"/>',
  bell: '<path d="M18 9a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/>',
  shield: '<path d="M12 3 4.5 6v5.5c0 4.6 2.7 7.8 7.5 9.5 4.8-1.7 7.5-4.9 7.5-9.5V6z"/><path d="m8.7 12 2.2 2.2 4.5-4.5"/>',
  download: '<path d="M12 3v12m-4.5-4.5L12 15l4.5-4.5M4 20h16"/>',
  upload: '<path d="M12 16V4m-4.5 4.5L12 4l4.5 4.5M4 20h16"/>',
  refresh: '<path d="M20 7v5h-5M4 17v-5h5"/><path d="M6.1 8.2A7.5 7.5 0 0 1 19 9.5M17.9 15.8A7.5 7.5 0 0 1 5 14.5"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5h.01"/>',
  cpu: '<rect x="7" y="7" width="10" height="10" rx="2"/><path d="M9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3"/><path d="M10 10h4v4h-4z"/>',
  lock: '<rect x="4.5" y="10" width="15" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3M12 14v3"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m16.5 16.5 4 4"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M7 7l1 14h8l1-14M10 11v6M14 11v6"/>',
  share: '<path d="M12 16V3m-4 4 4-4 4 4"/><path d="M5 11v9h14v-9"/>',
  image: '<rect x="3" y="4" width="18" height="16" rx="4"/><circle cx="8.5" cy="9.5" r="1.5"/><path d="m4 17 5-4 4 3 2.5-2 4.5 4"/>',
  mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M9 21h6"/>',
  coffee: '<path d="M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h1.5a2.5 2.5 0 0 1 0 5H17M7 3v2M11 2.5v2.5M15 3v2"/>',
  car: '<path d="m5 16-1-5 2-5h12l2 5-1 5z"/><path d="M4 11h16M7 16v3M17 16v3"/><circle cx="7.5" cy="14" r="1"/><circle cx="16.5" cy="14" r="1"/>',
  bag: '<path d="M5 8h14l1 12H4z"/><path d="M8.5 9V6.5a3.5 3.5 0 0 1 7 0V9"/>',
  film: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="m10 9 5 3-5 3zM7 5v14M17 5v14"/>',
  heart: '<path d="M20.8 5.9a5 5 0 0 0-7.1 0L12 7.6l-1.7-1.7a5 5 0 0 0-7.1 7.1L12 21l8.8-8a5 5 0 0 0 0-7.1Z"/>',
  book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16H6.5A2.5 2.5 0 0 0 4 21.5z"/><path d="M4 5.5v16M8 7h8M8 11h6"/>',
  house: '<path d="m3 11 9-8 9 8"/><path d="M5.5 9.5V21h13V9.5M9.5 21v-6h5v6"/>',
  phone: '<rect x="6.5" y="2.5" width="11" height="19" rx="3"/><path d="M10 5h4M11 18.5h2"/>',
  gift: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M5 12v9h14v-9M12 8v13"/><path d="M12 8C9 8 6 7.2 6 5a2 2 0 0 1 4-.5C10.5 5.5 12 8 12 8Zm0 0c3 0 6-.8 6-3a2 2 0 0 0-4-.5C13.5 5.5 12 8 12 8Z"/>',
  trend: '<path d="m3 17 6-6 4 4 8-9"/><path d="M15 6h6v6"/>',
  more: '<circle cx="5" cy="12" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/>',
  eye: '<path d="M2.5 12s3.5-6 9.5-6 9.5 6 9.5 6-3.5 6-9.5 6-9.5-6-9.5-6Z"/><circle cx="12" cy="12" r="2.5"/>',
  external: '<path d="M14 4h6v6M20 4l-9 9"/><path d="M18 13v7H4V6h7"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.2 2"/>',
  key: '<circle cx="8" cy="15" r="4"/><path d="m11 12 9-9M16 7l2 2M13.5 9.5l2 2"/>',
  link: '<path d="M10 13a5 5 0 0 0 7.1 0l2-2a5 5 0 0 0-7.1-7.1l-1.1 1.1"/><path d="M14 11a5 5 0 0 0-7.1 0l-2 2A5 5 0 0 0 12 20.1l1.1-1.1"/>',
  filter: '<path d="M4 6h16M7 12h10M10 18h4"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  moon: '<path d="M20.5 14.1A8.5 8.5 0 0 1 9.9 3.5 8.5 8.5 0 1 0 20.5 14.1Z"/>',
  wallet: '<path d="M4 6.5h14a2 2 0 0 1 2 2V19H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h12"/><path d="M15 11h5v4h-5a2 2 0 0 1 0-4Z"/>',
  alert: '<path d="M12 3 2.7 20h18.6z"/><path d="M12 9v5M12 17h.01"/>',
  undo: '<path d="M9 7 4 12l5 5"/><path d="M4 12h9a7 7 0 0 1 7 7"/>',
  wifiOff: '<path d="m3 3 18 18M8.5 8.7A11.8 11.8 0 0 1 21 9M5 12.2a9 9 0 0 1 1.6-1.2M8.7 15.3a5 5 0 0 1 6.7 0M12 19h.01M1.5 8.7A16.8 16.8 0 0 1 5.3 6.2"/>',
  layers: '<path d="m12 3 9 5-9 5-9-5z"/><path d="m3 12 9 5 9-5M3 16l9 5 9-5"/>',
  grid: '<rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/>',
  checkCircle: '<circle cx="12" cy="12" r="9"/><path d="m8 12 2.5 2.5L16 9"/>',
  file: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4M9 12h6M9 16h6"/>',
  tag: '<path d="M3.5 12.5V4h8.5l8.5 8.5-8.5 8.5z"/><circle cx="8" cy="8" r="1.2"/>',
  users: '<path d="M16 20v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 20v-2a4 4 0 0 0-3-3.8M17 3.2a4 4 0 0 1 0 7.6"/>',
  bolt: '<path d="m13 2-8 12h7l-1 8 8-12h-7z"/>',
  document: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4M9 11h6M9 15h6M9 19h4"/>'
};

function ico(name, className = "") {
  return `<svg viewBox="0 0 24 24" aria-hidden="true" class="${className}">${ICONS[name] || ICONS.info}</svg>`;
}

const CATEGORIES = {
  food: { name: "餐饮", icon: "coffee", color: "food" },
  transport: { name: "交通", icon: "car", color: "transport" },
  shopping: { name: "购物", icon: "bag", color: "shopping" },
  entertainment: { name: "娱乐", icon: "film", color: "shopping" },
  medical: { name: "医疗", icon: "heart", color: "food" },
  education: { name: "教育", icon: "book", color: "transport" },
  housing: { name: "居住", icon: "house", color: "housing" },
  communication: { name: "通讯", icon: "phone", color: "gold" },
  salary: { name: "工资", icon: "wallet", color: "salary" },
  investment: { name: "投资", icon: "trend", color: "salary" },
  other: { name: "其他", icon: "gift", color: "gray" }
};

const CATEGORY_ORDER = [
  "food",
  "transport",
  "shopping",
  "entertainment",
  "medical",
  "education",
  "housing",
  "communication",
  "salary",
  "investment",
  "other"
];

const MODELS = [
  { id: "deepseek", name: "DeepSeek", model: "deepseek-chat", mark: "D", markClass: "", vision: false },
  { id: "kimi", name: "Kimi", model: "kimi-latest", mark: "K", markClass: "kimi", vision: true },
  { id: "yuanbao", name: "腾讯元宝", model: "hunyuan-vision", mark: "元", markClass: "yuanbao", vision: true },
  { id: "custom", name: "自定义", model: "OpenAI 兼容", mark: "自", markClass: "custom", vision: true }
];

const PLATFORMS = [
  { id: "wechat", name: "微信", logo: "微", className: "wechat" },
  { id: "alipay", name: "支付宝", logo: "支", className: "alipay" },
  { id: "union", name: "云闪付", logo: "云", className: "union" },
  { id: "meituan", name: "美团", logo: "美", className: "meituan" },
  { id: "jd", name: "京东", logo: "京", className: "jd" },
  { id: "douyin", name: "抖音", logo: "抖", className: "douyin" },
  { id: "pdd", name: "拼多多", logo: "拼", className: "pdd" },
  { id: "taobao", name: "淘宝", logo: "淘", className: "taobao" }
];

function createInitialState() {
  return {
    screen: "bills",
    theme: "light",
    period: "month",
    sheet: null,
    sheetBillId: null,
    sheetProvider: "kimi",
    selectedBill: "lunch",
    selectedCategory: "food",
    quickCategory: "food",
    insightType: "expense",
    currentModel: "deepseek",
    testStatus: "idle",
    models: MODELS.map((model) => ({ ...model })),
    captureMode: "text",
    captureStep: "input",
    prompt: "",
    smartOn: true,
    sources: { wechat: true, alipay: true },
    platforms: {
      wechat: true,
      alipay: true,
      union: false,
      meituan: true,
      jd: false,
      douyin: false,
      pdd: false,
      taobao: false
    },
    rules: [
      { id: "r1", merchant: "美团", category: "food", note: "外卖与到店餐饮" },
      { id: "r2", merchant: "滴滴出行", category: "transport", note: "打车与网约车" },
      { id: "r3", merchant: "盒马", category: "shopping", note: "生鲜与日用品" },
      { id: "r4", merchant: "中国移动", category: "communication", note: "话费与流量" }
    ],
    exportPeriod: "month",
    exportStatus: "idle",
    budgetValue: "4800",
    toast: null,
    bills: [
      {
        id: "lunch",
        title: "午饭",
        note: "餐饮 · 公司附近",
        category: "food",
        amount: -28,
        time: "12:35",
        group: "今天",
        date: "12月23日",
        source: "文字识别"
      },
      {
        id: "taxi",
        title: "打车",
        note: "交通 · 高德",
        category: "transport",
        amount: -43,
        time: "09:12",
        group: "今天",
        date: "12月23日",
        source: "支付通知"
      },
      {
        id: "coffee",
        title: "咖啡豆",
        note: "餐饮 · 独立咖啡馆",
        category: "food",
        amount: -62.5,
        time: "18:20",
        group: "昨天",
        date: "12月22日",
        source: "图片识别"
      },
      {
        id: "daily",
        title: "日用品",
        note: "购物 · 盒马",
        category: "shopping",
        amount: -125,
        time: "14:08",
        group: "昨天",
        date: "12月22日",
        source: "手工填写"
      },
      {
        id: "salary",
        title: "工资到账",
        note: "工资 · 月度",
        category: "salary",
        amount: 5000,
        time: "09:00",
        group: "12月10日",
        date: "12月10日",
        source: "手工填写"
      },
      {
        id: "rent",
        title: "房租",
        note: "居住 · 房租",
        category: "housing",
        amount: -980,
        time: "10:00",
        group: "12月01日",
        date: "12月01日",
        source: "文字识别"
      }
    ],
    pending: [
      {
        id: "p1",
        merchant: "瑞幸咖啡",
        amount: 18,
        source: "微信支付",
        sourceType: "wechat",
        category: "food",
        time: "刚刚",
        confidence: "高"
      },
      {
        id: "p2",
        merchant: "滴滴出行",
        amount: 32.6,
        source: "支付宝",
        sourceType: "alipay",
        category: "transport",
        time: "12 分钟前",
        confidence: "高"
      },
      {
        id: "p3",
        merchant: "美团外卖",
        amount: 56,
        source: "页面识别",
        sourceType: "meituan",
        category: "food",
        time: "1 小时前",
        confidence: "中"
      }
    ]
  };
}

let state = createInitialState();
let toastTimer = null;
let analyzeTimer = null;
let gestureResetTimer = null;

const moneyFormatter = new Intl.NumberFormat("zh-CN", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2
});

function money(amount, options = {}) {
  const { sign = true, currency = true } = options;
  const absolute = Math.abs(Number(amount || 0));
  const prefix = currency ? "¥" : "";
  const signText = !sign ? "" : amount < 0 ? "−" : amount > 0 ? "+" : "";
  return `${signText}${prefix}${moneyFormatter.format(absolute)}`;
}

function plainMoney(amount) {
  return `¥${moneyFormatter.format(Math.abs(Number(amount || 0)))}`;
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

function feedback(pattern = 8) {
  if (typeof navigator !== "undefined" && typeof navigator.vibrate === "function") {
    navigator.vibrate(pattern);
  }
}

function categoryInfo(key) {
  return CATEGORIES[key] || CATEGORIES.other;
}

function modelInfo(ctx, id) {
  return ctx.models.find((model) => model.id === id) || ctx.models[0];
}

function categoryIcon(categoryKey, extraClass = "") {
  const category = categoryInfo(categoryKey);
  return `<span class="cat-icon ${category.color} ${extraClass}">${ico(category.icon)}</span>`;
}

const PERIOD_LABELS = {
  today: "今天",
  week: "本周",
  month: "本月",
  year: "今年",
  empty: "本月"
};

const PERIOD_BILL_IDS = {
  today: ["lunch", "taxi"],
  week: ["lunch", "taxi", "coffee", "daily", "salary"],
  month: ["lunch", "taxi", "coffee", "daily", "salary", "rent"],
  year: ["lunch", "taxi", "coffee", "daily", "salary", "rent"],
  empty: []
};

function statusBarHtml() {
  return `
    <div class="statusbar" aria-hidden="true">
      <span class="status-time">9:41</span>
      <span class="status-icons">
        <svg viewBox="0 0 18 14"><path d="M1 11.5h2V13H1zM5 8.5h2V13H5zM9 5.5h2V13H9zM13 2.5h2V13h-2z" fill="currentColor" stroke="none"/></svg>
        <svg viewBox="0 0 18 14"><path d="M1.5 4.8a11 11 0 0 1 15 0M4.2 7.6a7.1 7.1 0 0 1 9.6 0M7 10.4a3.2 3.2 0 0 1 4 0M9 13h.01"/></svg>
        <svg viewBox="0 0 25 14"><rect x="1" y="2" width="20" height="10" rx="3"/><path d="M22.5 5.2v3.6" stroke-width="2.5"/><rect x="3.2" y="4.2" width="15.4" height="5.6" rx="1.3" fill="currentColor" stroke="none"/></svg>
      </span>
    </div>
    <div class="dynamic-island" aria-hidden="true"></div>
  `;
}

function dockHtml(ctx) {
  const tabs = [
    { id: "bills", label: "账单", icon: "receipt" },
    { id: "insights", label: "洞察", icon: "chart" },
    { id: "settings", label: "设置", icon: "sliders" }
  ];
  const active = tabs.findIndex((tab) => tab.id === ctx.screen);
  const index = active < 0 ? 0 : active;
  return `
    <nav class="dock" aria-label="主导航">
      <div class="dock-main" role="tablist" aria-label="账本主导航" style="--lg-index:${index}">
        <span class="dock-thumb" aria-hidden="true"></span>
        ${tabs
          .map(
            (tab, tabIndex) => `
          <button type="button" role="tab" aria-selected="${tabIndex === index}" class="dock-item ${tabIndex === index ? "is-active" : ""}" data-tab="${tab.id}">
            ${ico(tab.icon)}<span>${tab.label}</span>
          </button>
        `
          )
          .join("")}
      </div>
      <button type="button" class="dock-add" aria-label="快速记账" onclick="app.openSheet('add')">
        ${ico("plus")}
      </button>
    </nav>
  `;
}

function toastHtml(toast) {
  if (!toast) return "";
  return `
    <div class="toast" role="status">
      ${ico("checkCircle")}
      <span>${escapeHtml(toast.message)}</span>
      ${toast.action ? `<button type="button" onclick="app.toastAction()">${escapeHtml(toast.action)}</button>` : ""}
    </div>
  `;
}

function deviceInner(ctx) {
  const showDock = ["bills", "insights", "settings"].includes(ctx.screen);
  return `
    ${statusBarHtml()}
    ${renderScreen(ctx)}
    ${showDock ? dockHtml(ctx) : ""}
    ${ctx.sheet ? renderSheet(ctx) : ""}
    ${toastHtml(ctx.toast)}
    <div class="home-indicator" aria-hidden="true"></div>
  `;
}

function renderScreen(ctx) {
  switch (ctx.screen) {
    case "bills":
      return renderBills(ctx);
    case "insights":
      return renderInsights(ctx);
    case "capture":
      return renderCapture(ctx);
    case "detail":
      return renderDetail(ctx);
    case "pending":
      return renderPending(ctx);
    case "settings":
      return renderSettings(ctx);
    case "models":
      return renderModels(ctx);
    case "provider":
      return renderProvider(ctx);
    case "smart":
      return renderSmart(ctx);
    case "platforms":
      return renderPlatforms(ctx);
    case "rules":
      return renderRules(ctx);
    case "export":
      return renderExport(ctx);
    case "subcategory":
      return renderSubcategory(ctx);
    default:
      return renderBills(ctx);
  }
}

function renderBills(ctx) {
  const rawPeriodIndex = ["today", "week", "month", "year"].indexOf(ctx.period);
  const periodIndex = rawPeriodIndex < 0 ? 2 : rawPeriodIndex;
  const bills = billsForPeriod(ctx);
  const grouped = bills.reduce((groups, bill) => {
    if (!groups.has(bill.group)) groups.set(bill.group, []);
    groups.get(bill.group).push(bill);
    return groups;
  }, new Map());
  const budget = Math.max(1, Number(ctx.budgetValue) || 4800);
  const spent = 1238.5;
  const budgetPct = Math.min(100, (spent / budget) * 100);
  const budgetLeft = Math.max(0, budget - spent);
  const pendingCount = ctx.pending.length;
  const empty = bills.length === 0;

  const groupsHtml = Array.from(grouped.entries())
    .map(([groupName, items]) => {
      const first = items[0];
      const total = items.reduce((sum, item) => sum + item.amount, 0);
      return `
        <section class="day-group">
          <div class="day-head">
            <b>${escapeHtml(groupName)} · ${escapeHtml(first.date)}</b>
            <span>${items.length} 笔 · ${money(total)}</span>
          </div>
          <div class="bill-card">
            ${items.map((bill) => renderBillRow(bill)).join("")}
          </div>
        </section>
      `;
    })
    .join("");

  return `
    <div class="scroll">
      <header class="page-head">
        <div>
          <div class="eyebrow">2026 年 12 月 · 周三</div>
          <h1 class="large-title">账单</h1>
        </div>
        <button type="button" class="icon-btn glass" aria-label="选择时间范围" onclick="app.openSheet('period')">
          ${ico("calendar")}
        </button>
      </header>

      <section class="hero" aria-label="本月财务概览">
        <div class="hero-top">
          <span class="hero-label">本月结余</span>
          <button type="button" class="hero-chip" onclick="app.openSheet('budget')">
            ${ico("wallet")} 预算 ${plainMoney(budget)}
          </button>
        </div>
        <div class="hero-amount"><span class="currency">¥</span>3,761<span class="fraction">.50</span></div>
        <div class="hero-progress-wrap">
          <div class="hero-progress-labels">
            <span>预算还剩 <b>${plainMoney(budgetLeft)}</b></span>
            <b>${budgetPct.toFixed(1)}%</b>
          </div>
          <div class="hero-progress"><i style="width:${budgetPct.toFixed(1)}%"></i></div>
        </div>
        <div class="hero-metrics">
          <div class="hero-metric">
            <small>本月支出</small>
            <b>${money(-spent)}</b>
          </div>
          <div class="hero-metric income">
            <small>本月收入</small>
            <b>${money(5000)}</b>
          </div>
          <div class="hero-metric">
            <small>已经过</small>
            <b>23 / 31 天</b>
          </div>
        </div>
      </section>

      ${
        pendingCount > 0
          ? `
        <button type="button" class="pending-bar" onclick="app.go('pending')">
          <span class="pending-icon">${ico("bell")}</span>
          <span class="pending-copy">
            <b>${pendingCount} 笔支付等待确认</b>
            <small>确认前不会计入账本和统计</small>
          </span>
          ${ico("chevronRight")}
        </button>
      `
          : ""
      }

      <div class="segmented period-segment" style="--count:4;--index:${periodIndex}">
        <span class="segmented-thumb"></span>
        ${["today", "week", "month", "year"]
          .map(
            (key) =>
              `<button type="button" class="${ctx.period === key ? "is-active" : ""}" onclick="app.setPeriod('${key}')">${PERIOD_LABELS[key]}</button>`
          )
          .join("")}
      </div>

      ${
        empty
          ? `
        <div class="empty-state">
          <div class="empty-orbit">${ico("receipt")}</div>
          <h3>这个时间段还没有账单</h3>
          <p>记下第一笔后，金额、分类和趋势会自动出现在这里。</p>
        </div>
        <div class="home-empty-actions">
          <button type="button" class="btn-primary" onclick="app.openSheet('add')">${ico("plus")} 记一笔</button>
          <button type="button" class="btn-secondary" onclick="app.setPeriod('month')">看本月</button>
        </div>
      `
          : `
        <div class="section-row">
          <h2 class="section-title">${PERIOD_LABELS[ctx.period]}记录</h2>
          <button type="button" class="link-btn" onclick="app.openSheet('period')">按日分组</button>
        </div>
        ${groupsHtml}
      `
      }
    </div>
  `;
}

function billsForPeriod(ctx) {
  if (ctx.period === "empty") return [];
  const ids = PERIOD_BILL_IDS[ctx.period] || PERIOD_BILL_IDS.month;
  const base = ids.map((id) => ctx.bills.find((bill) => bill.id === id)).filter(Boolean);
  const added = ctx.bills.filter((bill) => String(bill.id).startsWith("new-"));
  return [...added, ...base.filter((bill) => !added.some((item) => item.id === bill.id))];
}

function renderBillRow(bill) {
  const category = categoryInfo(bill.category);
  const incomeClass = bill.amount > 0 ? "income" : "";
  return `
    <div class="swipe-row" data-bill-id="${bill.id}">
      <div class="swipe-actions">
        <button type="button" aria-label="编辑 ${escapeHtml(bill.title)}" onclick="app.openDetail('${bill.id}')">
          ${ico("pencil")}<span>编辑</span>
        </button>
        <button type="button" aria-label="删除 ${escapeHtml(bill.title)}" onclick="app.openDelete('${bill.id}')">
          ${ico("trash")}<span>删除</span>
        </button>
      </div>
      <button type="button" class="swipe-track" data-open-bill="${bill.id}">
        ${categoryIcon(bill.category)}
        <span class="bill-copy">
          <b>${escapeHtml(bill.title)}</b>
          <small>${escapeHtml(category.name)} · ${escapeHtml(bill.group === "今天" ? `今天 ${bill.time}` : `${bill.date} ${bill.time}`)}</small>
        </span>
        <span class="bill-amount ${incomeClass}">${money(bill.amount)}</span>
        ${ico("chevronRight", "swipe-chevron")}
      </button>
    </div>
  `;
}

function renderInsights(ctx) {
  const isIncome = ctx.insightType === "income";
  const total = isIncome ? 5000 : 1238.5;
  const comparison = isIncome ? "本月 1 笔收入" : "比上月少 ¥214.00";
  const compareLabel = isIncome ? "平均每笔" : "日均支出";
  const compareValue = isIncome ? "¥5,000.00" : "¥53.85";
  const heights = isIncome
    ? [8, 8, 82, 8, 8, 8, 8]
    : [23, 17, 34, 27, 19, 43, 56];
  const bars = ["一", "二", "三", "四", "五", "六", "日"];
  const categories = isIncome
    ? [{ key: "salary", amount: 5000, pct: 100, color: "var(--mint)" }]
    : [
        { key: "housing", amount: 980, pct: 79.1, color: "var(--teal)" },
        { key: "shopping", amount: 125, pct: 10.1, color: "var(--violet)" },
        { key: "food", amount: 90.5, pct: 7.3, color: "var(--coral)" },
        { key: "transport", amount: 43, pct: 3.5, color: "var(--blue)" }
      ];
  const donutBackground = isIncome
    ? "conic-gradient(var(--mint) 0 100%)"
    : "conic-gradient(var(--teal) 0 79.14%, var(--violet) 79.14% 89.24%, var(--coral) 89.24% 96.55%, var(--blue) 96.55% 100%)";

  return `
    <div class="scroll">
      <header class="page-head">
        <div>
          <div class="eyebrow">2026 年 12 月</div>
          <h1 class="large-title">洞察</h1>
        </div>
        <button type="button" class="icon-btn glass" aria-label="选择时间范围" onclick="app.openSheet('period')">
          ${ico("filter")}
        </button>
      </header>

      <div class="segmented insights-segment" style="--count:2;--index:${isIncome ? 1 : 0}">
        <span class="segmented-thumb"></span>
        <button type="button" class="${!isIncome ? "is-active" : ""}" onclick="app.setInsightType('expense')">支出</button>
        <button type="button" class="${isIncome ? "is-active" : ""}" onclick="app.setInsightType('income')">收入</button>
      </div>

      <section class="insight-hero">
        <div class="insight-hero-top">
          <small>本月${isIncome ? "收入" : "支出"}</small>
          <span class="status-pill ${isIncome ? "mint" : "mint"}">${ico(isIncome ? "wallet" : "trend")} ${uniqueComparison(comparison)}</span>
        </div>
        <strong>${plainMoney(total)}</strong>
        <div class="insight-compare">
          <span>${compareLabel}</span>
          <b>${compareValue}</b>
        </div>
      </section>

      <section class="chart-card">
        <div class="chart-head">
          <div>
            <b>一周节奏</b>
            <small>${isIncome ? "12 月第 4 周收入分布" : "每一天的支出，今天是周三"}</small>
          </div>
          <span class="chart-legend"><i></i>${isIncome ? "收入" : "超过日均"}</span>
        </div>
        <div class="bar-chart" aria-label="${isIncome ? "收入" : "支出"}柱状图">
          ${heights
            .map(
              (height, index) => `
                <div class="bar-col ${index === 2 ? "is-today" : ""} ${!isIncome && index === 6 ? "is-peak" : ""}">
                  <i style="height:${height}%"></i>
                  <span>${bars[index]}</span>
                </div>
              `
            )
            .join("")}
        </div>
      </section>

      <section class="breakdown-card">
        <div class="breakdown-top">
          <div class="donut" style="background:${donutBackground}">
            <div class="donut-center">
              <b>${isIncome ? "1" : "4"}</b>
              <small>${isIncome ? "个来源" : "个分类"}</small>
            </div>
          </div>
          <div class="breakdown-summary">
            <b>${isIncome ? "收入来自工资" : "居住是本月最大支出"}</b>
            <p>${isIncome ? "固定收入占全部收入的 100%。" : "房租占 79.1%，餐饮与出行保持稳定。"}</p>
          </div>
        </div>
        <div class="category-bars">
          ${categories
            .map((item) => {
              const info = categoryInfo(item.key);
              return `
                <button type="button" class="category-bar-row" onclick="app.openSubcategory('${item.key}')">
                  ${categoryIcon(item.key, "mini-cat")}
                  <span class="category-bar-meta">
                    <div><b>${info.name}</b><span>${item.pct.toFixed(item.pct === 100 ? 0 : 1)}%</span></div>
                    <span class="category-track"><i style="width:${Math.max(5, item.pct)}%;background:${item.color}"></i></span>
                  </span>
                  <strong>${plainMoney(item.amount)}</strong>
                </button>
              `;
            })
            .join("")}
        </div>
      </section>

      <button type="button" class="budget-mini-card" onclick="app.openSheet('budget')">
        <span class="budget-ring"><b>25.8%</b></span>
        <span class="budget-mini-copy">
          <b>本月预算 ¥4,800.00</b>
          <small>还剩 ¥3,561.50 · 按当前节奏月底足够</small>
        </span>
        ${ico("chevronRight")}
      </button>
    </div>
  `;
}

function uniqueComparison(text) {
  return escapeHtml(text);
}

function getParsedResult(ctx) {
  const prompt = (ctx.prompt || "").trim();
  let result = {
    title: "午饭",
    category: "food",
    amount: -28,
    time: "今天 12:35",
    note: "公司附近",
    confidence: "高"
  };
  if (/打车|出租车|滴滴/.test(prompt)) {
    result = {
      title: "打车",
      category: "transport",
      amount: -43,
      time: "今天 09:12",
      note: "高德 · 快车",
      confidence: "高"
    };
  } else if (/工资|薪水|奖金/.test(prompt)) {
    result = {
      title: "工资到账",
      category: "salary",
      amount: 5000,
      time: "今天 09:00",
      note: "月度工资",
      confidence: "高"
    };
  } else if (ctx.captureMode === "image") {
    result = {
      title: "拿铁咖啡",
      category: "food",
      amount: -32,
      time: "今天 10:24",
      note: "小票识别 · 独立咖啡馆",
      confidence: "高"
    };
  }
  if (ctx.screen === "capture" && ctx.selectedCategory) {
    result.category = ctx.selectedCategory;
  }
  return result;
}

function receiptPaperHtml() {
  return `
    <div class="receipt-paper">
      <div class="receipt-brand">
        <span>M</span>
        <div><b>MORI COFFEE</b><small>No. 0186 · 2026-12-23</small></div>
      </div>
      <div class="receipt-lines">
        <div class="receipt-line"><span>拿铁 × 1</span><span>¥28.00</span></div>
        <div class="receipt-line"><span>燕麦奶</span><span>¥4.00</span></div>
        <div class="receipt-line"><span>优惠</span><span>-¥0.00</span></div>
      </div>
      <div class="receipt-total"><span>合计</span><strong>¥32.00</strong></div>
    </div>
  `;
}

function renderCapture(ctx) {
  const closeButton = `
    <button type="button" class="icon-btn glass" aria-label="关闭" onclick="app.go('bills')">
      ${ico("x")}
    </button>
  `;
  const stepNumber = ctx.captureStep === "input" || ctx.captureStep === "preview" ? 1 : ctx.captureStep === "scanning" ? 2 : 3;
  const stepBar = `
    <div class="capture-step" aria-label="识别进度">
      <i class="${stepNumber >= 1 ? "on" : ""}"></i>
      <i class="${stepNumber >= 2 ? "on" : ""}"></i>
      <i class="${stepNumber >= 3 ? "on" : ""}"></i>
    </div>
  `;
  const top = `
    <div class="capture-top">
      ${closeButton}
      ${stepBar}
      <span style="width:42px"></span>
    </div>
  `;

  if (ctx.captureMode === "image" && ctx.captureStep === "preview") {
    return `
      <div class="scroll with-cta">
        ${top}
        <div class="capture-hero">
          <h1 class="large-title">小票已经对准了</h1>
          <p>尽量保留商户名、金额和交易时间。文字太小的地方，可以改用「说一句」。</p>
        </div>
        <div class="receipt-stage">
          ${receiptPaperHtml()}
          <span class="scan-badge"><i></i>画面清晰，可识别</span>
        </div>
        <div class="image-source-note">
          ${ico("shield")}
          <span>图片只用于本次识别，账单保存在本机；上传前会去掉无关的个人信息。</span>
        </div>
      </div>
      <div class="bottom-cta">
        <button type="button" class="btn-secondary" onclick="app.openCapture('text')">${ico("message")} 改说一句</button>
        <button type="button" class="btn-primary" onclick="app.analyze()">${ico("sparkles")} 开始识别</button>
      </div>
    `;
  }

  if (ctx.captureStep === "input") {
    return `
      <div class="scroll with-cta">
        ${top}
        <div class="capture-hero">
          <h1 class="large-title">说一句，<br>就记下了。</h1>
          <p>像告诉朋友一样说清楚金额和用途。识别完成会先让你确认，不会直接入账。</p>
        </div>
        <div class="prompt-card">
          <textarea id="capturePrompt" aria-label="描述这笔账单" placeholder="例如：午饭 28，微信支付" oninput="app.setPrompt(this.value)">${escapeHtml(ctx.prompt)}</textarea>
          <div class="prompt-foot">
            <span id="promptHint">${ctx.prompt.trim() ? "可以继续补充备注" : "金额和用途最重要"}</span>
            <button type="button" class="mic-button" onclick="app.showToast('语音输入将在系统听写中打开')">${ico("mic")} 语音</button>
          </div>
        </div>
        <div class="suggestions" aria-label="示例短句">
          <button type="button" class="suggestion-chip" onclick="app.useSuggestion('午饭 28，公司附近')">午饭 28</button>
          <button type="button" class="suggestion-chip" onclick="app.useSuggestion('打车 43，高德快车')">打车 43</button>
          <button type="button" class="suggestion-chip" onclick="app.useSuggestion('工资到账 5000')">工资 5000</button>
        </div>
        <div class="capture-tip">
          <span>${ico("sparkles")}</span>
          <div>
            <b>说得随意一点也可以</b>
            <small>“昨天和朋友吃火锅花了人均八十八”会被整理成金额、分类和时间。</small>
          </div>
        </div>
      </div>
      <div class="bottom-cta">
        <button id="analyzeButton" type="button" class="btn-primary" ${ctx.prompt.trim() ? "" : "disabled"} onclick="app.analyze()">
          ${ico("sparkles")} 识别并整理
        </button>
      </div>
    `;
  }

  if (ctx.captureStep === "scanning") {
    return `
      <div class="scroll no-dock">
        ${top}
        ${
          ctx.captureMode === "image"
            ? `
          <div class="receipt-stage">
            ${receiptPaperHtml()}
            <span class="scan-line"></span>
            <span class="scan-badge"><i></i>正在读取小票</span>
          </div>
        `
            : ""
        }
        <div class="analyzing-card" style="${ctx.captureMode === "image" ? "margin-top:11px" : "margin-top:42px"}">
          <div class="analyzing-orb">${ico("sparkles")}</div>
          <h3>正在把这句话变成账单</h3>
          <p>${ctx.captureMode === "image" ? "正在读金额与商户名，并补全分类和时间。" : `“${escapeHtml(ctx.prompt || "午饭 28")}”`}</p>
          <div class="analysis-stages">
            <div class="analysis-stage done"><i>${ico("check")}</i>读取金额</div>
            <div class="analysis-stage active"><i></i>匹配分类与商户</div>
            <div class="analysis-stage"><i></i>补全时间与备注</div>
          </div>
        </div>
        <div class="image-source-note">
          ${ico("shield")}
          <span>识别通常需要 2–4 秒。这里只发送完成这次识别所需的内容。</span>
        </div>
      </div>
    `;
  }

  if (ctx.captureStep === "error") {
    return `
      <div class="scroll with-cta">
        ${top}
        <div class="capture-hero">
          <h1 class="large-title">这次没有认出来</h1>
          <p>内容还在，不需要重新输入。可以重试，或者换一个支持看图的模型。</p>
        </div>
        <div class="error-card">
          <span class="error-icon">${ico("wifiOff")}</span>
          <h3>连接超时</h3>
          <p>请求已经发出，但模型在限定时间内没有返回。你的原始内容和金额没有丢失。</p>
          <span class="status-pill coral">${ico("alert")} 未保存任何账单</span>
        </div>
        <div class="capture-tip">
          <span>${ico("info")}</span>
          <div>
            <b>还可以这样继续</b>
            <small>重试一次；如果当前模型只支持文字，可以换成 Kimi 或腾讯元宝来识别图片。</small>
          </div>
        </div>
      </div>
      <div class="bottom-cta">
        <button type="button" class="btn-secondary" onclick="app.go('models')">换模型</button>
        <button type="button" class="btn-primary" onclick="app.analyze()">${ico("refresh")} 再试一次</button>
      </div>
    `;
  }

  const result = getParsedResult(ctx);
  const category = categoryInfo(result.category);
  return `
    <div class="scroll with-cta">
      ${top}
      <div class="capture-hero">
        <h1 class="large-title">对一下，<br>再入账。</h1>
        <p>AI 已经整理好了。金额、分类和时间都可以点开修改。</p>
      </div>
      <div class="result-banner">
        <span>${ico("check")}</span>
        <div>
          <b>识别完成</b>
          <small>${ctx.captureMode === "image" ? "已读取小票 4 项信息" : "已从一句话中整理出 5 项信息"}</small>
        </div>
      </div>
      <div class="result-card">
        <div class="result-amount">
          <small>${result.amount > 0 ? "收入金额" : "支出金额"}</small>
          <strong style="${result.amount > 0 ? "color:var(--mint)" : ""}">${plainMoney(result.amount)}</strong>
          <span>${ico("shield")} 识别置信度 ${result.confidence}</span>
        </div>
        <div class="result-list">
          <button type="button" class="result-row" onclick="app.showToast('金额编辑将在输入框中打开')">
            <span>金额</span><b>${plainMoney(result.amount)}</b>${ico("chevronRight")}
          </button>
          <button type="button" class="result-row" onclick="app.openSheet('category')">
            <span>分类</span><b>${category.name}${result.title ? ` · ${escapeHtml(result.title)}` : ""}</b>${ico("chevronRight")}
          </button>
          <button type="button" class="result-row" onclick="app.showToast('时间选择器将在系统面板中打开')">
            <span>时间</span><b>${escapeHtml(result.time)}</b>${ico("chevronRight")}
          </button>
          <button type="button" class="result-row" onclick="app.showToast('备注编辑将在输入框中打开')">
            <span>备注</span><b>${escapeHtml(result.note || "无备注")}</b>${ico("chevronRight")}
          </button>
        </div>
      </div>
      <div class="image-source-note">
        ${ico("info")}
        <span>确认后才会写入账本；如果识别有误，可以点任意一行修改。</span>
      </div>
    </div>
    <div class="bottom-cta">
      <button type="button" class="btn-secondary" onclick="app.openCapture('${ctx.captureMode}')">继续记</button>
      <button type="button" class="btn-primary" onclick="app.saveResult()">${ico("check")} 确认入账</button>
    </div>
  `;
}

function renderDetail(ctx) {
  const bill = ctx.bills.find((item) => item.id === ctx.selectedBill) || ctx.bills[0];
  const category = categoryInfo(bill.category);
  const income = bill.amount > 0;
  return `
    <div class="scroll with-cta">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回" onclick="app.go('bills')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">账单详情</h1>
        <button type="button" class="icon-btn plain-icon blue" aria-label="保存" onclick="app.saveDetail()">${ico("check")}</button>
      </div>
      <section class="detail-hero">
        <span class="detail-cat-icon ${category.color}">${ico(category.icon)}</span>
        <strong class="${income ? "income" : ""}">${money(bill.amount)}</strong>
        <span>${escapeHtml(category.name)} · ${escapeHtml(bill.group === "今天" ? `今天 ${bill.time}` : `${bill.date} ${bill.time}`)}</span>
      </section>
      <div class="detail-fields">
        <button type="button" class="detail-field" onclick="app.showToast('标题编辑将在输入框中打开')">
          <span>名称</span><b>${escapeHtml(bill.title)}</b>${ico("chevronRight")}
        </button>
        <button type="button" class="detail-field" onclick="app.openSheet('category')">
          <span>分类</span><b>${escapeHtml(category.name)}</b>${ico("chevronRight")}
        </button>
        <button type="button" class="detail-field" onclick="app.showToast('日期与时间选择器将打开')">
          <span>时间</span><b>${escapeHtml(bill.group === "今天" ? `今天 ${bill.time}` : `${bill.date} ${bill.time}`)}</b>${ico("chevronRight")}
        </button>
        <button type="button" class="detail-field" onclick="app.showToast('备注编辑将在输入框中打开')">
          <span>备注</span><b>${escapeHtml(bill.note || "添加备注")}</b>${ico("chevronRight")}
        </button>
      </div>
      <div class="detail-source">
        <span>${ico("sparkles")}</span>
        <div><b>这笔来自${escapeHtml(bill.source)}</b><br>原始内容已脱敏，只保留完成记账所需的信息。</div>
      </div>
      <button type="button" class="delete-row" onclick="app.openDelete('${bill.id}')">
        ${ico("trash")} 删除这笔账单
      </button>
    </div>
    <div class="bottom-cta">
      <button type="button" class="btn-primary" onclick="app.saveDetail()">${ico("check")} 保存修改</button>
    </div>
  `;
}

function renderPending(ctx) {
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回" onclick="app.go('bills')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">待确认账单</h1>
        <span class="nav-spacer"></span>
      </div>
      ${
        ctx.pending.length === 0
          ? `
        <div class="empty-state">
          <div class="empty-orbit">${ico("checkCircle")}</div>
          <h3>都确认完了</h3>
          <p>新的支付通知或页面识别结果会出现在这里，确认前不会进入账本和统计。</p>
          <button type="button" class="btn-primary" onclick="app.go('bills')">回到账单</button>
        </div>
      `
          : `
        <div class="notice-card">
          <span>${ico("bell")}</span>
          <div>
            <b>${ctx.pending.length} 笔来自支付通知或页面识别</b>
            <small>系统已经去掉密码、卡号等无关信息。确认金额与分类后再入账。</small>
          </div>
        </div>
        <div class="pending-list">
          ${ctx.pending.map((item) => renderPendingCard(item)).join("")}
        </div>
      `
      }
    </div>
  `;
}

function renderPendingCard(item) {
  const category = categoryInfo(item.category);
  return `
    <article class="pending-card">
      <div class="pending-card-head">
        <span class="source-brand ${escapeHtml(item.sourceType)}">${escapeHtml(item.source.slice(0, 1))}</span>
        <div class="pending-card-copy">
          <b>${escapeHtml(item.merchant)}</b>
          <small>${escapeHtml(item.source)} · ${escapeHtml(item.time)}</small>
        </div>
        <span class="pending-card-amount">${plainMoney(item.amount)}</span>
      </div>
      <div class="pending-meta">
        <span class="status-pill blue">${escapeHtml(category.name)}</span>
        <span class="status-pill mint">识别置信度${escapeHtml(item.confidence)}</span>
        <span class="status-pill gray">尚未入账</span>
      </div>
      <div class="pending-actions">
        <button type="button" class="ignore" onclick="app.ignorePending('${item.id}')">忽略</button>
        <button type="button" class="confirm" onclick="app.confirmPending('${item.id}')">确认入账</button>
      </div>
    </article>
  `;
}

function settingsRowHtml({ icon, color, title, subtitle = "", value = "", onClick, toggle = false, toggleOn = false }) {
  return `
    <button type="button" class="settings-row" onclick="${onClick}">
      <span class="icon-tile ${color}">${ico(icon)}</span>
      <span class="settings-row-copy">
        <b>${escapeHtml(title)}</b>
        ${subtitle ? `<small>${escapeHtml(subtitle)}</small>` : ""}
      </span>
      ${
        toggle
          ? `<span class="toggle mint ${toggleOn ? "on" : ""}" aria-hidden="true"><i></i></span>`
          : `<span class="settings-row-value">${escapeHtml(value)}</span>${ico("chevronRight")}`
      }
    </button>
  `;
}

function renderSettings(ctx) {
  const currentModel = modelInfo(ctx, ctx.currentModel);
  const activeSources = Object.values(ctx.sources).filter(Boolean).length;
  const selectedPlatforms = Object.values(ctx.platforms).filter(Boolean).length;
  return `
    <div class="scroll">
      <header class="page-head">
        <div>
          <div class="eyebrow">秒记 · 个人账本</div>
          <h1 class="large-title">设置</h1>
        </div>
        <button type="button" class="icon-btn glass" aria-label="切换明暗主题" onclick="app.toggleTheme()">
          ${ico(ctx.theme === "dark" ? "sun" : "moon")}
        </button>
      </header>

      <section class="privacy-hero">
        <span class="privacy-hero-icon">${ico("shield")}</span>
        <div class="privacy-hero-copy">
          <b>只属于你的一本账</b>
          <small>账单默认留在本机。只有识别时，才发送完成这次识别所需的内容。</small>
        </div>
        <span class="status-pill mint">本机</span>
      </section>

      <section class="settings-group">
        <div class="settings-label">记账与识别</div>
        <div class="settings-card">
          ${settingsRowHtml({
            icon: "cpu",
            color: "blue",
            title: "模型与识别",
            subtitle: `${currentModel.name} · ${currentModel.model}`,
            value: currentModel.vision ? "可看图" : "仅文字",
            onClick: "app.go('models')"
          })}
          ${settingsRowHtml({
            icon: "sparkles",
            color: "mint",
            title: "智能记账",
            subtitle: ctx.smartOn ? `${activeSources} 个来源正在监听` : "已暂停自动识别",
            value: ctx.smartOn ? "已开启" : "已关闭",
            onClick: "app.go('smart')"
          })}
        </div>
      </section>

      <section class="settings-group">
        <div class="settings-label">账本管理</div>
        <div class="settings-card">
          ${settingsRowHtml({
            icon: "bell",
            color: "gold",
            title: "待确认账单",
            subtitle: "确认前不会计入统计",
            value: `${ctx.pending.length} 笔`,
            onClick: "app.go('pending')"
          })}
          ${settingsRowHtml({
            icon: "sliders",
            color: "coral",
            title: "商户规则",
            subtitle: "记住商户，下次自动分类",
            value: `${ctx.rules.length} 条`,
            onClick: "app.go('rules')"
          })}
          ${settingsRowHtml({
            icon: "download",
            color: "teal",
            title: "导出账单",
            subtitle: "按月或按年导出 Excel",
            value: "Excel",
            onClick: "app.go('export')"
          })}
        </div>
      </section>

      <section class="settings-group">
        <div class="settings-label">识别平台</div>
        <div class="settings-card">
          ${settingsRowHtml({
            icon: "grid",
            color: "violet",
            title: "支付页面识别",
            subtitle: "仅限已勾选应用的结果页",
            value: `${selectedPlatforms} 个`,
            onClick: "app.go('platforms')"
          })}
        </div>
      </section>

      <section class="settings-group">
        <div class="settings-label">应用</div>
        <div class="settings-card">
          ${settingsRowHtml({
            icon: "refresh",
            color: "gray",
            title: "检查更新",
            subtitle: "当前已是最新版本",
            value: "1.0.15",
            onClick: "app.showToast('已是最新版本 1.0.15')"
          })}
          ${settingsRowHtml({
            icon: "info",
            color: "gray",
            title: "关于秒记",
            subtitle: "隐私说明与开放源代码许可",
            value: "",
            onClick: "app.showToast('秒记 1.0.15 · 数据默认仅存本机')"
          })}
        </div>
      </section>

      <div class="version-footer">
        <b>秒记 SnapBill</b>
        <span>版本 1.0.15 · 为每天几秒钟的记录而设计</span>
      </div>
    </div>
  `;
}

function connectionCardHtml(status, model) {
  if (status === "testing") {
    return `
      <div class="connection-card testing">
        <span class="connection-icon">${ico("refresh")}</span>
        <div class="connection-copy"><b>正在测试连接…</b><small>验证接口地址、模型名与 API Key。</small></div>
      </div>
    `;
  }
  if (status === "ok") {
    return `
      <div class="connection-card ok">
        <span class="connection-icon">${ico("checkCircle")}</span>
        <div class="connection-copy"><b>连接正常</b><small>${escapeHtml(model.name)} · ${escapeHtml(model.model)} · 428 ms</small></div>
      </div>
    `;
  }
  if (status === "error") {
    return `
      <div class="connection-card error">
        <span class="connection-icon">${ico("alert")}</span>
        <div class="connection-copy"><b>连接失败</b><small>API Key 无效或已过期，请检查后重试。</small></div>
      </div>
    `;
  }
  return "";
}

function renderModels(ctx) {
  const current = modelInfo(ctx, ctx.currentModel);
  const others = ctx.models.filter((model) => model.id !== current.id);
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回设置" onclick="app.go('settings')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">模型与识别</h1>
        <button type="button" class="icon-btn glass" aria-label="添加模型" onclick="app.openSheet('addModel')">${ico("plus")}</button>
      </div>

      <div class="capture-hero">
        <h2 class="subpage-title">当前模型</h2>
        <p>文字和图片共用同一个当前模型。切换只影响之后的识别。</p>
      </div>

      <section class="model-current">
        <div class="model-current-top">
          <span class="provider-mark ${current.markClass}">${escapeHtml(current.mark)}</span>
          <div class="model-current-copy">
            <b>${escapeHtml(current.name)}</b>
            <small>${escapeHtml(current.model)}</small>
          </div>
          <span class="status-pill">使用中</span>
        </div>
        <div class="model-current-meta">
          <span>${ico(current.vision ? "image" : "message")} ${current.vision ? "支持文字与图片" : "仅支持文字"}</span>
          <span>${ico("shield")} API Key 仅存本机</span>
        </div>
        <div class="model-current-actions">
          <button type="button" onclick="app.testModel()">${ico("bolt")} 测试连接</button>
          <button type="button" onclick="app.go('provider')">${ico("sliders")} 配置</button>
        </div>
      </section>
      ${connectionCardHtml(ctx.testStatus, current)}

      <div class="section-row">
        <h2 class="section-title">其他模型</h2>
        <span class="section-note">同一时间只启用一个</span>
      </div>
      <div class="model-list">
        ${others
          .map(
            (model) => `
          <button type="button" class="model-row" onclick="app.selectModel('${model.id}')">
            <span class="provider-mark ${model.markClass}">${escapeHtml(model.mark)}</span>
            <span class="model-row-copy">
              <b>${escapeHtml(model.name)}</b>
              <small>${escapeHtml(model.model)} · ${model.vision ? "支持图片" : "仅文字"}</small>
            </span>
            <span class="status-pill ${model.vision ? "mint" : "gray"}">${model.vision ? "可看图" : "文字"}</span>
            <span class="radio-dot"></span>
          </button>
        `
          )
          .join("")}
      </div>

      <div class="privacy-explainer">
        <b>${ico("shield")} 密钥怎么保存</b>
        <p>API Key 只保存在本机私有存储中，不写进代码仓库，也不会出现在导出的账单里。随时可以删除或替换。</p>
      </div>
    </div>
  `;
}

function renderProvider(ctx) {
  const current = modelInfo(ctx, ctx.currentModel);
  return `
    <div class="scroll with-cta">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回模型" onclick="app.go('models')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">${escapeHtml(current.name)} 配置</h1>
        <span class="nav-spacer"></span>
      </div>

      <div class="capture-hero">
        <h2 class="subpage-title">连接你的模型</h2>
        <p>预置服务只需填写 API Key；自定义服务使用 OpenAI 兼容接口。</p>
      </div>

      <div class="form-stack">
        <label class="field-group">
          <span class="field-label">接口地址</span>
          <span class="field-box">
            ${ico("link")}
            <input type="text" value="${current.id === "deepseek" ? "https://api.deepseek.com/v1" : current.id === "kimi" ? "https://api.moonshot.cn/v1" : "https://api.example.com/v1"}" aria-label="接口地址">
          </span>
        </label>
        <label class="field-group">
          <span class="field-label">模型名</span>
          <span class="field-box">
            ${ico("cpu")}
            <input type="text" value="${escapeHtml(current.model)}" aria-label="模型名">
          </span>
        </label>
        <label class="field-group">
          <span class="field-label">API Key <b>仅存本机</b></span>
          <span class="field-box">
            ${ico("key")}
            <input type="password" value="sk-demo-••••••••••••" aria-label="API Key">
            <button type="button" class="field-action" aria-label="显示或隐藏 API Key" onclick="app.showToast('预览稿不显示真实密钥')">${ico("eye")}</button>
          </span>
        </label>
      </div>

      <div class="section-row compact">
        <span class="section-note">连接测试会发送一条最小请求，不会使用任何账单数据。</span>
      </div>
      ${connectionCardHtml(ctx.testStatus, current)}
      <div class="form-note">
        ${ico("shield")}
        <span>API Key 使用系统私有存储保存。截图、导出文件和日志中都不会包含密钥。</span>
      </div>
    </div>
    <div class="bottom-cta">
      <button type="button" class="btn-secondary" onclick="app.testModel()">${ico("bolt")} 测试</button>
      <button type="button" class="btn-primary" onclick="app.saveProvider()">${ico("check")} 保存配置</button>
    </div>
  `;
}

function renderSmart(ctx) {
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回设置" onclick="app.go('settings')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">智能记账</h1>
        <span class="nav-spacer"></span>
      </div>

      <section class="smart-hero">
        <span class="smart-orb">${ico("sparkles")}</span>
        <div class="smart-hero-copy">
          <b>智能记账</b>
          <small>${ctx.smartOn ? "正在等待支付结果，识别后先进入待确认。" : "已暂停自动识别，手动记账不受影响。"}</small>
        </div>
        <button type="button" class="toggle mint ${ctx.smartOn ? "on" : ""}" aria-label="开关智能记账" aria-pressed="${ctx.smartOn}" onclick="app.toggleSmart()"><i></i></button>
      </section>

      <div class="${ctx.smartOn ? "" : "smart-off-state"}">
        <div class="section-row">
          <h2 class="section-title">通知来源</h2>
          <span class="section-note">只读支付结果</span>
        </div>
        <div class="source-card">
          <span class="source-brand wechat">微</span>
          <span class="source-copy"><b>微信支付</b><small>${ctx.sources.wechat ? "正在监听支付成功通知" : "已暂停"}</small></span>
          <button type="button" class="toggle ${ctx.sources.wechat ? "on" : ""}" aria-label="微信支付通知" onclick="app.toggleSource('wechat')"><i></i></button>
        </div>
        <div class="source-card">
          <span class="source-brand alipay">支</span>
          <span class="source-copy"><b>支付宝</b><small>${ctx.sources.alipay ? "正在监听支付成功通知" : "已暂停"}</small></span>
          <button type="button" class="toggle ${ctx.sources.alipay ? "on" : ""}" aria-label="支付宝通知" onclick="app.toggleSource('alipay')"><i></i></button>
        </div>

        <div class="section-row">
          <h2 class="section-title">读取权限</h2>
          <span class="section-note">状态一眼可见</span>
        </div>
        <button type="button" class="permission-card" onclick="app.showToast('预览稿：将前往系统通知使用权设置')">
          <span class="icon-tile blue">${ico("bell")}</span>
          <span class="permission-copy"><b>通知使用权</b><small>读取已选应用的支付结果通知</small></span>
          <span class="status-pill mint">已授权</span>${ico("chevronRight")}
        </button>
        <button type="button" class="permission-card" onclick="app.go('platforms')">
          <span class="icon-tile teal">${ico("grid")}</span>
          <span class="permission-copy"><b>支付页面识别</b><small>只在已勾选应用的结果页读取金额、商户和交易号</small></span>
          <span class="status-pill ${Object.values(ctx.platforms).some(Boolean) ? "mint" : "gray"}">${Object.values(ctx.platforms).filter(Boolean).length} 个平台</span>${ico("chevronRight")}
        </button>
        <button type="button" class="permission-card" onclick="app.showToast('预览稿：将前往系统无障碍设置')">
          <span class="icon-tile violet">${ico("layers")}</span>
          <span class="permission-copy"><b>无障碍服务</b><small>仅用于读取已选应用的支付结果页，不点击、不输入、不自动付款</small></span>
          <span class="status-pill gold">需授权</span>${ico("chevronRight")}
        </button>
      </div>

      <div class="privacy-explainer">
        <b>${ico("shield")} 不会读取什么</b>
        <p>不会读取密码、银行卡号、聊天内容或输入框；不会点击页面；也不会替你做付款决定。识别结果一律进入待确认。</p>
      </div>
    </div>
  `;
}

function renderPlatforms(ctx) {
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回智能记账" onclick="app.go('smart')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">识别平台</h1>
        <span class="nav-spacer"></span>
      </div>
      <div class="capture-hero">
        <h2 class="subpage-title">只识别你勾选的应用</h2>
        <p>只读取支付结果页里的金额、商户和交易号；不会进入聊天、密码或输入框。</p>
      </div>
      <div class="notice-card">
        <span>${ico("shield")}</span>
        <div>
          <b>${Object.values(ctx.platforms).filter(Boolean).length} 个平台已允许</b>
          <small>每次识别结果只用于生成本地待确认账单，保存的页面内容会在提取后立即丢弃。</small>
        </div>
      </div>
      <div class="platform-grid">
        ${PLATFORMS.map(
          (platform) => `
            <button type="button" class="platform-card ${ctx.platforms[platform.id] ? "is-on" : ""}" aria-pressed="${Boolean(ctx.platforms[platform.id])}" onclick="app.togglePlatform('${platform.id}')">
              <span class="platform-logo ${platform.className}">${platform.logo}</span>
              <b>${platform.name}</b>
              <span class="platform-check">${ico("check")}</span>
            </button>
          `
        ).join("")}
      </div>
      <div class="privacy-explainer">
        <b>${ico("info")} 什么时候读取</b>
        <p>只有对应应用出现支付成功或付款结果页面时才会读取。进入聊天、输入密码或浏览普通页面时不会触发。</p>
      </div>
    </div>
  `;
}

function renderRules(ctx) {
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回设置" onclick="app.go('settings')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">商户规则</h1>
        <button type="button" class="icon-btn glass" aria-label="新增规则" onclick="app.openSheet('addRule')">${ico("plus")}</button>
      </div>
      <div class="capture-hero">
        <h2 class="subpage-title">记住一次，下次自动分类</h2>
        <p>商户规则只在这台手机上生效，优先于模型的默认分类结果。</p>
      </div>
      <label class="search-box">
        ${ico("search")}
        <input type="search" placeholder="搜索商户或分类" aria-label="搜索商户规则" oninput="app.filterRules(this.value)">
      </label>
      <div id="rulesList" class="rules-list">
        ${renderRuleCards(ctx.rules)}
        <div id="rulesEmpty" class="empty-state" style="display:none;margin-top:18px">
          <div class="empty-orbit">${ico("search")}</div>
          <h3>没有找到这条规则</h3>
          <p>换个商户名试试，或直接新增一条规则。</p>
        </div>
      </div>
      <div class="privacy-explainer">
        <b>${ico("sparkles")} 规则怎么生效</b>
        <p>“${escapeHtml(ctx.rules[0]?.merchant || "美团")}”出现时，模型会先参考这里的结果；识别仍有疑问时会保留提示，不会强行套用。</p>
      </div>
    </div>
  `;
}

function renderRuleCards(rules) {
  if (!rules.length) {
    return `
      <div class="empty-state" style="margin-top:18px">
        <div class="empty-orbit">${ico("search")}</div>
        <h3>没有找到这条规则</h3>
        <p>换个商户名试试，或直接新增一条规则。</p>
      </div>
    `;
  }
  return rules
    .map((rule) => {
      const category = categoryInfo(rule.category);
      return `
        <article class="rule-card" data-rule-search="${escapeHtml(`${rule.merchant} ${category.name} ${rule.note}`.toLowerCase())}">
          ${categoryIcon(rule.category)}
          <div class="rule-copy">
            <b>${escapeHtml(rule.merchant)}</b>
            <small>${category.name} · ${escapeHtml(rule.note)}</small>
          </div>
          <span class="status-pill blue">${category.name}</span>
          <button type="button" class="more-btn" aria-label="编辑 ${escapeHtml(rule.merchant)}" onclick="app.showToast('可在这里编辑或删除规则')">${ico("pencil")}</button>
        </article>
      `;
    })
    .join("");
}

function renderExport(ctx) {
  const done = ctx.exportStatus === "done";
  const working = ctx.exportStatus === "working";
  const choice = [
    { id: "month", title: "本月", subtitle: "2026 年 12 月 · 推荐" },
    { id: "year", title: "今年", subtitle: "2026 年 1 月 1 日至今" },
    { id: "custom", title: "自定义范围", subtitle: "选择起止日期和包含的分类" }
  ];
  return `
    <div class="scroll with-cta">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回设置" onclick="app.go('settings')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">导出账单</h1>
        <span class="nav-spacer"></span>
      </div>
      <div class="capture-hero">
        <h2 class="subpage-title">把账本带走</h2>
        <p>导出为 Excel，列顺序适合继续整理和报销，不会包含 API Key 或识别原文。</p>
      </div>

      <div class="settings-label" style="margin-left:4px">导出范围</div>
      ${choice
        .map(
          (item) => `
        <button type="button" class="choice-card ${ctx.exportPeriod === item.id ? "is-selected" : ""}" onclick="app.setExportPeriod('${item.id}')">
          <span class="icon-tile ${item.id === "month" ? "blue" : item.id === "year" ? "mint" : "gray"}">${ico(item.id === "custom" ? "calendar" : "file")}</span>
          <span class="choice-card-copy"><b>${item.title}</b><small>${item.subtitle}</small></span>
          <span class="radio-dot"></span>
        </button>
      `
        )
        .join("")}

      <div class="export-summary">
        <div class="export-summary-grid">
          <div class="export-stat"><small>账单</small><b>${ctx.exportPeriod === "year" ? "86 笔" : "24 笔"}</b></div>
          <div class="export-stat"><small>支出</small><b>${ctx.exportPeriod === "year" ? "¥16,240" : "¥1,238.50"}</b></div>
          <div class="export-stat"><small>格式</small><b>.xlsx</b></div>
        </div>
      </div>

      ${
        done
          ? `
        <div class="export-ready">
          <span>${ico("check")}</span>
          <div><b>账单已生成</b><small>秒记账单_2026-12.xlsx · 18.4 KB</small></div>
        </div>
      `
          : ""
      }
      <div class="form-note">
        ${ico("shield")}
        <span>文件只保存在你选择的位置。秒记不会上传或保留一份云端副本。</span>
      </div>
    </div>
    <div class="bottom-cta">
      ${
        done
          ? `
        <button type="button" class="btn-secondary" onclick="app.showToast('文件已保存在「下载」中')">打开文件</button>
        <button type="button" class="btn-primary" onclick="app.shareExport()">${ico("share")} 分享文件</button>
      `
          : `
        <button type="button" class="btn-primary" ${working ? "disabled" : ""} onclick="app.exportData()">
          ${ico(working ? "refresh" : "download")} ${working ? "正在生成…" : "导出 Excel"}
        </button>
      `
      }
    </div>
  `;
}

function renderSubcategory(ctx) {
  const categoryKey = ctx.selectedCategory || "food";
  const category = categoryInfo(categoryKey);
  const items = ctx.bills.filter((bill) => bill.category === categoryKey);
  const total = items.reduce((sum, bill) => sum + bill.amount, 0);
  return `
    <div class="scroll no-dock">
      <div class="nav-row">
        <button type="button" class="icon-btn plain-icon blue" aria-label="返回洞察" onclick="app.go('insights')">${ico("arrowLeft")}</button>
        <h1 class="nav-title">${category.name}账单</h1>
        <span class="nav-spacer"></span>
      </div>
      <section class="subcategory-hero">
        ${categoryIcon(categoryKey)}
        <div class="subcategory-total">
          <small>本月${category.name}</small>
          <b>${money(total)}</b>
        </div>
        <span class="subcategory-count">${items.length} 笔</span>
      </section>
      ${
        items.length
          ? `<div class="bill-card">${items.map((bill) => renderBillRow(bill)).join("")}</div>`
          : `
            <div class="empty-state">
              <div class="empty-orbit">${ico(category.icon)}</div>
              <h3>还没有${category.name}账单</h3>
              <p>记下一笔后，这里会自动按分类汇总。</p>
              <button type="button" class="btn-primary" onclick="app.openSheet('add')">记一笔</button>
            </div>
          `
      }
    </div>
  `;
}

function sheetShell(content, extraClass = "") {
  return `
    <div class="sheet-layer">
      <button type="button" class="scrim" aria-label="关闭面板" onclick="app.closeSheet()"></button>
      <section class="sheet ${extraClass}" role="dialog" aria-modal="true">
        <div class="sheet-handle-wrap" aria-hidden="true"><span class="sheet-handle"></span></div>
        ${content}
      </section>
    </div>
  `;
}

function renderSheet(ctx) {
  switch (ctx.sheet) {
    case "add":
      return sheetShell(
        `
        <div class="sheet-close-row">
          <div>
            <div class="sheet-kicker">快速记账</div>
            <h2 class="sheet-title">记一笔</h2>
          </div>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <div class="quick-add-amount">
          <span>¥</span>
          <input id="quickAmount" type="text" inputmode="decimal" autocomplete="off" placeholder="0.00" aria-label="金额">
          <small>CNY</small>
        </div>
        <div class="quick-categories" role="group" aria-label="分类">
          ${[
            ["food", "餐饮", "coffee"],
            ["transport", "交通", "car"],
            ["shopping", "购物", "bag"],
            ["other", "其他", "gift"]
          ]
            .map(
              ([key, label, icon]) => `
                <button type="button" class="quick-cat ${ctx.quickCategory === key ? "is-selected" : ""}" data-quick-category="${key}" aria-pressed="${ctx.quickCategory === key}" onclick="app.setQuickCategory('${key}')">
                  ${ico(icon)}<span>${label}</span>
                </button>
              `
            )
            .join("")}
        </div>
        <label class="quick-note">
          <span>${ico("pencil")}</span>
          <input id="quickNote" type="text" autocomplete="off" placeholder="备注，例如：午饭、打车">
        </label>
        <div class="quick-add-methods">
          <button type="button" onclick="app.openCapture('image')">${ico("scan")}<span>扫小票</span></button>
          <button type="button" onclick="app.openCapture('text')">${ico("message")}<span>说一句</span></button>
        </div>
        <div class="quick-add-footer">
          <p>确认后立即入账，可随时修改</p>
          <button type="button" class="quick-save" onclick="app.saveQuickAdd()">保存</button>
        </div>
      `,
        "add-sheet"
      );

    case "budget": {
      const budget = Math.max(1, Number(ctx.budgetValue) || 4800);
      const left = Math.max(0, budget - 1238.5);
      const pct = Math.min(999, (1238.5 / budget) * 100);
      return sheetShell(`
        <div class="sheet-close-row">
          <h2 class="sheet-title">设置本月预算</h2>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <p class="sheet-sub">只影响预算提醒，不会限制你继续记账。</p>
        <div class="budget-amount-box">
          <span>¥</span>
          <input id="budgetInput" type="number" min="0" inputmode="decimal" value="${escapeHtml(ctx.budgetValue)}" aria-label="预算金额" oninput="app.updateBudgetPreview(this.value)">
        </div>
        <div class="quick-amounts">
          ${[4000, 4800, 6000, 8000]
            .map(
              (value) =>
                `<button type="button" class="${Number(ctx.budgetValue) === value ? "is-active" : ""}" onclick="app.setBudgetValue(${value})">¥${value.toLocaleString("zh-CN")}</button>`
            )
            .join("")}
        </div>
        <div class="budget-preview">
          <div><small>预算还剩</small><b id="budgetPreviewLeft">${plainMoney(left)}</b></div>
          <div><small>当前已用</small><b id="budgetPreviewPct">${pct.toFixed(1)}%</b></div>
        </div>
        <div class="form-note">
          ${ico("bell")}
          <span>用到 80% 和 100% 时会各提醒一次；提醒不足时不重复打扰。</span>
        </div>
        <div class="sheet-actions">
          <button type="button" class="btn-secondary" onclick="app.closeSheet()">取消</button>
          <button type="button" class="btn-primary" onclick="app.saveBudget()">保存预算</button>
        </div>
      `);
    }

    case "period":
      return sheetShell(`
        <div class="sheet-close-row">
          <h2 class="sheet-title">选择时间范围</h2>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <p class="sheet-sub">账单与洞察会一起切换，不必重复选择。</p>
        <div class="period-quick" style="grid-template-columns:repeat(4,1fr)">
          ${["today", "week", "month", "year"]
            .map(
              (key) =>
                `<button type="button" class="${ctx.period === key ? "is-active" : ""}" onclick="app.setPeriodAndClose('${key}')">${PERIOD_LABELS[key]}</button>`
            )
            .join("")}
        </div>
        <div class="mini-calendar">
          <div class="calendar-head">
            <b>2026 年 12 月</b>
            <span>
              <button type="button" aria-label="上个月" onclick="app.showToast('已切换到 2026 年 11 月')">${ico("chevronLeft")}</button>
              <button type="button" aria-label="下个月" onclick="app.showToast('已切换到 2027 年 1 月')">${ico("chevronRight")}</button>
            </span>
          </div>
          <div class="calendar-week"><span>一</span><span>二</span><span>三</span><span>四</span><span>五</span><span>六</span><span>日</span></div>
          <div class="calendar-days">
            ${Array.from({ length: 35 }, (_, index) => {
              const day = index - 1;
              if (day < 1 || day > 31) return `<span class="${index === 2 ? "other today" : "other"}">${day < 1 ? 30 + day : day - 31}</span>`;
              return `<span class="${day === 23 ? "today" : day < 23 ? "range" : ""}">${day}</span>`;
            }).join("")}
          </div>
        </div>
        <div class="sheet-actions">
          <button type="button" class="btn-secondary" onclick="app.setPeriodAndClose('today')">今天</button>
          <button type="button" class="btn-primary" onclick="app.closeSheet()">完成</button>
        </div>
      `);

    case "category": {
      let selected = ctx.selectedCategory || "food";
      if (ctx.screen === "detail") {
        const bill = ctx.bills.find((item) => item.id === ctx.selectedBill);
        selected = bill?.category || selected;
      }
      return sheetShell(`
        <div class="sheet-close-row">
          <h2 class="sheet-title">选择分类</h2>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <p class="sheet-sub">分类决定统计归属，备注留给更具体的信息。</p>
        <div class="category-sheet-grid">
          ${CATEGORY_ORDER.map((key) => {
            const category = categoryInfo(key);
            return `
              <button type="button" class="category-option ${selected === key ? "is-selected" : ""}" onclick="app.pickCategory('${key}')">
                ${categoryIcon(key)}
                <span>${category.name}</span>
              </button>
            `;
          }).join("")}
        </div>
      `);
    }

    case "delete": {
      const bill = ctx.bills.find((item) => item.id === ctx.sheetBillId) || ctx.bills.find((item) => item.id === ctx.selectedBill) || ctx.bills[0];
      return sheetShell(`
        <div class="confirmation-icon">${ico("trash")}</div>
        <div class="confirmation-copy">
          <h3>删除「${escapeHtml(bill.title)}」？</h3>
          <p>${plainMoney(bill.amount)} · ${escapeHtml(categoryInfo(bill.category).name)}<br>删除后会立即从账本和统计中移除，你还可以在提示条里撤销。</p>
        </div>
        <div class="sheet-actions">
          <button type="button" class="btn-secondary" onclick="app.closeSheet()">取消</button>
          <button type="button" class="btn-danger" onclick="app.deleteBill()">删除账单</button>
        </div>
      `);
    }

    case "addModel": {
      const provider = MODELS.find((model) => model.id === ctx.sheetProvider) || MODELS[1];
      const exists = ctx.models.some((model) => model.id === provider.id);
      return sheetShell(`
        <div class="sheet-close-row">
          <h2 class="sheet-title">添加模型</h2>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <p class="sheet-sub">选一个服务商，填入 API Key 后即可在文字或图片识别中使用。</p>
        <div class="provider-tabs">
          ${MODELS.map(
            (model) => `
              <button type="button" class="provider-tab ${model.id === provider.id ? "is-active" : ""}" onclick="app.selectSheetProvider('${model.id}')">
                <span class="provider-mark ${model.markClass}">${escapeHtml(model.mark)}</span>
                <span>${escapeHtml(model.name)}</span>
              </button>
            `
          ).join("")}
        </div>
        <div class="model-row is-selected" style="width:100%;margin-bottom:10px">
          <span class="provider-mark ${provider.markClass}">${escapeHtml(provider.mark)}</span>
          <span class="model-row-copy"><b>${escapeHtml(provider.name)}</b><small>${escapeHtml(provider.model)} · ${provider.vision ? "支持图片识别" : "仅支持文字"}</small></span>
          <span class="status-pill ${provider.vision ? "mint" : "gray"}">${provider.vision ? "可看图" : "文字"}</span>
        </div>
        <div class="form-note">
          ${ico("key")}
          <span>下一步只需填写 API Key。密钥保存在本机私有存储，不会进入导出文件。</span>
        </div>
        <div class="sheet-actions">
          <button type="button" class="btn-secondary" onclick="app.closeSheet()">取消</button>
          <button type="button" class="btn-primary" onclick="app.addModelFromSheet()">${exists ? "切换为当前" : "添加模型"}</button>
        </div>
      `);
    }

    case "addRule": {
      const chosen = ctx.ruleDraftCategory || "food";
      return sheetShell(`
        <div class="sheet-close-row">
          <h2 class="sheet-title">新增商户规则</h2>
          <button type="button" class="icon-btn plain-icon" aria-label="关闭" onclick="app.closeSheet()">${ico("x")}</button>
        </div>
        <p class="sheet-sub">商户名包含这段文字时，优先归到选择的分类。</p>
        <div class="form-stack">
          <label class="field-group">
            <span class="field-label">商户名或关键词</span>
            <span class="field-box">
              ${ico("search")}
              <input id="ruleMerchantInput" type="text" placeholder="例如：星巴克" value="${escapeHtml(ctx.ruleDraftMerchant || "")}" oninput="app.ruleDraftMerchant=this.value">
            </span>
          </label>
        </div>
        <div class="section-row compact"><span class="section-note">归类到</span></div>
        <div class="category-sheet-grid" style="grid-template-columns:repeat(4,1fr)">
          ${["food", "transport", "shopping", "entertainment", "housing", "communication", "medical", "other"]
            .map(
              (key) => `
                <button type="button" class="category-option ${chosen === key ? "is-selected" : ""}" style="min-height:75px" onclick="app.setRuleCategory('${key}')">
                  ${categoryIcon(key)}<span>${categoryInfo(key).name}</span>
                </button>
              `
            )
            .join("")}
        </div>
        <div class="sheet-actions">
          <button type="button" class="btn-secondary" onclick="app.closeSheet()">取消</button>
          <button type="button" class="btn-primary" onclick="app.addRule()">保存规则</button>
        </div>
      `);
    }

    default:
      return "";
  }
}

const app = {
  lastDeleted: null,
  ruleDraftMerchant: "",
  ruleDraftCategory: "food",
  dockDrag: null,
  dockCommitTimer: null,
  dockCommitToken: 0,

  go(screen) {
    if (state.screen === screen && !state.sheet) return;
    if (screen !== "capture") {
      clearTimeout(analyzeTimer);
      analyzeTimer = null;
    }
    state.screen = screen;
    state.sheet = null;
    state.toast = null;
    renderPhone();
  },

  activateDockTab(screen) {
    if (!["bills", "insights", "settings"].includes(screen)) return;
    const main = document.querySelector("#phone .dock-main");
    if (!main) {
      this.go(screen);
      return;
    }
    if (state.screen === screen && !state.sheet) {
      paintDockTarget(main, screen);
      main.querySelector(`.dock-item[data-tab="${screen}"]`)?.focus({ preventScroll: true });
      return;
    }
    paintDockTarget(main, screen);
    this.commitDockTab(screen, 280);
  },

  commitDockTab(screen, delay = 280) {
    window.clearTimeout(this.dockCommitTimer);
    const token = ++this.dockCommitToken;
    const finish = () => {
      if (token !== this.dockCommitToken) return;
      state.screen = screen;
      state.sheet = null;
      state.toast = null;
      renderPhone();
      document.querySelector(`#phone .dock-item[data-tab="${screen}"]`)?.focus({ preventScroll: true });
      const scroller = document.querySelector("#phone .scroll");
      if (scroller) scroller.scrollTop = 0;
      feedback(6);
    };
    const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    if (reduced || delay <= 0) {
      finish();
      return;
    }
    this.dockCommitTimer = window.setTimeout(finish, delay);
  },

  cancelDockCommit() {
    window.clearTimeout(this.dockCommitTimer);
    this.dockCommitToken += 1;
  },

  openSheet(kind, billId = null) {
    state.sheet = kind;
    if (billId) state.sheetBillId = billId;
    if (kind === "delete") state.sheetBillId = billId || state.selectedBill;
    if (kind === "category") {
      if (state.screen === "detail") {
        const bill = state.bills.find((item) => item.id === state.selectedBill);
        state.selectedCategory = bill?.category || state.selectedCategory;
      } else if (state.screen === "capture") {
        state.selectedCategory = getParsedResult(state).category;
      }
    }
    if (kind === "addModel") {
      state.sheetProvider = state.currentModel === "deepseek" ? "kimi" : state.currentModel;
    }
    if (kind === "addRule") {
      this.ruleDraftMerchant = "";
      this.ruleDraftCategory = "food";
      state.ruleDraftMerchant = "";
      state.ruleDraftCategory = "food";
    }
    renderPhone();
  },

  closeSheet() {
    state.sheet = null;
    renderPhone();
  },

  setPeriod(period) {
    state.period = period;
    state.toast = null;
    renderPhone();
    feedback(6);
  },

  setPeriodAndClose(period) {
    state.period = period;
    state.sheet = null;
    state.toast = null;
    renderPhone();
    feedback(6);
  },

  setInsightType(type) {
    state.insightType = type;
    renderPhone();
    feedback(6);
  },

  openSubcategory(category) {
    state.selectedCategory = category;
    state.screen = "subcategory";
    state.sheet = null;
    state.toast = null;
    renderPhone();
  },

  openDetail(id) {
    state.selectedBill = id;
    state.screen = "detail";
    state.sheet = null;
    state.toast = null;
    renderPhone();
  },

  saveDetail() {
    const bill = state.bills.find((item) => item.id === state.selectedBill);
    this.showToast(`已保存「${bill?.title || "账单"}」的修改`);
    feedback(10);
  },

  openDelete(id) {
    state.sheetBillId = id;
    state.selectedBill = id;
    state.sheet = "delete";
    renderPhone();
  },

  deleteBill() {
    const id = state.sheetBillId || state.selectedBill;
    const index = state.bills.findIndex((bill) => bill.id === id);
    if (index >= 0) {
      this.lastDeleted = { index, bill: state.bills[index] };
      state.bills.splice(index, 1);
    }
    state.sheet = null;
    state.screen = "bills";
    this.setToast("已删除账单", "撤销", "undoDelete");
    renderPhone();
    feedback([8, 35, 8]);
  },

  toastAction() {
    if (state.toast?.actionType === "undoDelete" && this.lastDeleted) {
      state.bills.splice(this.lastDeleted.index, 0, this.lastDeleted.bill);
      state.selectedBill = this.lastDeleted.bill.id;
      this.lastDeleted = null;
      this.setToast("已恢复账单");
      renderPhone();
      feedback(8);
    }
  },

  openCapture(mode) {
    clearTimeout(analyzeTimer);
    analyzeTimer = null;
    state.captureMode = mode;
    state.captureStep = mode === "image" ? "preview" : "input";
    state.prompt = "";
    state.selectedCategory = null;
    state.screen = "capture";
    state.sheet = null;
    state.toast = null;
    renderPhone();
    if (mode === "text") {
      requestAnimationFrame(() => document.getElementById("capturePrompt")?.focus());
    }
  },

  setPrompt(value) {
    state.prompt = value;
    const button = document.getElementById("analyzeButton");
    const hint = document.getElementById("promptHint");
    if (button) button.disabled = !value.trim();
    if (hint) hint.textContent = value.trim() ? "可以继续补充备注" : "金额和用途最重要";
  },

  useSuggestion(text) {
    state.prompt = text;
    renderPhone();
    requestAnimationFrame(() => {
      const input = document.getElementById("capturePrompt");
      if (input) {
        input.focus();
        input.setSelectionRange(input.value.length, input.value.length);
      }
    });
  },

  analyze() {
    clearTimeout(analyzeTimer);
    state.screen = "capture";
    state.captureStep = "scanning";
    state.sheet = null;
    state.toast = null;
    renderPhone();
    analyzeTimer = setTimeout(() => {
      state.captureStep = "result";
      renderPhone();
      feedback(12);
    }, 1800);
  },

  saveResult() {
    const result = getParsedResult(state);
    const id = `new-${Date.now()}`;
    state.bills.unshift({
      id,
      title: result.title,
      note: `${categoryInfo(result.category).name} · ${result.note}`,
      category: result.category,
      amount: result.amount,
      time: "刚刚",
      group: "今天",
      date: "12月23日",
      source: state.captureMode === "image" ? "图片识别" : "文字识别"
    });
    state.selectedBill = id;
    state.screen = "bills";
    state.period = "month";
    state.sheet = null;
    this.setToast(`已入账 ${money(result.amount)}`);
    renderPhone();
    feedback(12);
  },

  setQuickCategory(category) {
    if (!["food", "transport", "shopping", "other"].includes(category)) return;
    state.quickCategory = category;
    document.querySelectorAll("#phone .quick-cat").forEach((button) => {
      const selected = button.dataset.quickCategory === category;
      button.classList.toggle("is-selected", selected);
      button.setAttribute("aria-pressed", String(selected));
    });
    feedback(4);
  },

  saveQuickAdd() {
    const scope = document.querySelector("#phone");
    const amountInput = scope?.querySelector("#quickAmount");
    const noteInput = scope?.querySelector("#quickNote");
    const amount = Number(String(amountInput?.value || "").trim().replace(",", "."));
    if (!Number.isFinite(amount) || amount <= 0) {
      amountInput?.classList.add("is-invalid");
      amountInput?.focus();
      this.showToast("先填写这笔金额");
      feedback([6, 28, 6]);
      return;
    }
    const category = state.quickCategory || "food";
    const note = (noteInput?.value || "").trim();
    const bill = {
      id: `quick-${Date.now()}`,
      title: note || `${categoryInfo(category).name}支出`,
      note: `${categoryInfo(category).name} · 快捷记账`,
      category,
      amount: -amount,
      time: "刚刚",
      group: "今天",
      date: "12月23日",
      source: "快捷记账"
    };
    state.bills.unshift(bill);
    state.selectedBill = bill.id;
    state.period = "month";
    state.screen = "bills";
    state.sheet = null;
    this.setToast(`已记一笔 ${money(bill.amount)}`);
    renderPhone();
    feedback(10);
  },

  selectModel(id) {
    state.currentModel = id;
    state.testStatus = "idle";
    const model = state.models.find((item) => item.id === id);
    this.showToast(`已切换到 ${model?.name || "模型"}`);
    feedback(8);
  },

  testModel() {
    clearTimeout(this._testTimer);
    state.testStatus = "testing";
    renderPhone();
    this._testTimer = setTimeout(() => {
      state.testStatus = "ok";
      renderPhone();
      feedback(10);
    }, 900);
  },

  saveProvider() {
    state.screen = "models";
    state.testStatus = "ok";
    this.setToast("配置已保存在本机");
    renderPhone();
    feedback(10);
  },

  toggleSmart() {
    state.smartOn = !state.smartOn;
    renderPhone();
    feedback(8);
  },

  toggleSource(key) {
    state.sources[key] = !state.sources[key];
    renderPhone();
    feedback(8);
  },

  togglePlatform(id) {
    state.platforms[id] = !state.platforms[id];
    renderPhone();
    feedback(6);
  },

  toggleTheme() {
    state.theme = state.theme === "light" ? "dark" : "light";
    renderPhone();
    feedback(6);
  },

  setExportPeriod(period) {
    state.exportPeriod = period;
    state.exportStatus = "idle";
    renderPhone();
    feedback(6);
  },

  exportData() {
    if (state.exportStatus === "working") return;
    state.exportStatus = "working";
    renderPhone();
    clearTimeout(this._exportTimer);
    this._exportTimer = setTimeout(() => {
      state.exportStatus = "done";
      renderPhone();
      feedback(12);
    }, 1050);
  },

  shareExport() {
    this.showToast("已打开系统分享面板");
  },

  swipeHint() {
    state.period = "month";
    state.screen = "bills";
    state.sheet = null;
    this.showToast("向左拖动任意账单行试试");
  },

  updateBudgetPreview(value) {
    state.budgetValue = value;
    const budget = Math.max(1, Number(value) || 0);
    const left = Math.max(0, budget - 1238.5);
    const pct = Math.min(999, (1238.5 / budget) * 100);
    const leftNode = document.getElementById("budgetPreviewLeft");
    const pctNode = document.getElementById("budgetPreviewPct");
    if (leftNode) leftNode.textContent = plainMoney(left);
    if (pctNode) pctNode.textContent = `${pct.toFixed(1)}%`;
    document.querySelectorAll(".quick-amounts button").forEach((button) => {
      button.classList.toggle("is-active", Number(button.textContent.replace(/[^\d]/g, "")) === Number(value));
    });
  },

  setBudgetValue(value) {
    state.budgetValue = String(value);
    renderPhone();
    feedback(6);
  },

  saveBudget() {
    const budget = Math.max(0, Number(state.budgetValue) || 0);
    state.budgetValue = String(budget);
    state.sheet = null;
    this.setToast(`本月预算已改为 ${plainMoney(budget)}`);
    renderPhone();
    feedback(10);
  },

  pickCategory(category) {
    state.selectedCategory = category;
    if (state.screen === "detail") {
      const bill = state.bills.find((item) => item.id === state.selectedBill);
      if (bill) bill.category = category;
    }
    state.sheet = null;
    renderPhone();
    feedback(8);
  },

  selectSheetProvider(id) {
    state.sheetProvider = id;
    renderPhone();
  },

  addModelFromSheet() {
    const provider = MODELS.find((item) => item.id === state.sheetProvider);
    if (!provider) return;
    if (!state.models.some((item) => item.id === provider.id)) {
      state.models.push({ ...provider });
    }
    state.currentModel = provider.id;
    state.sheet = null;
    state.screen = "models";
    state.testStatus = "idle";
    this.setToast(`${provider.name} 已设为当前模型`);
    renderPhone();
    feedback(10);
  },

  setRuleCategory(category) {
    this.ruleDraftCategory = category;
    state.ruleDraftCategory = category;
    state.ruleDraftMerchant = this.ruleDraftMerchant;
    renderPhone();
  },

  addRule() {
    const input = document.getElementById("ruleMerchantInput");
    const merchant = (input?.value || this.ruleDraftMerchant || "").trim();
    if (!merchant) {
      this.showToast("先填写商户名或关键词");
      return;
    }
    const category = this.ruleDraftCategory || "food";
    state.rules.unshift({
      id: `r-${Date.now()}`,
      merchant,
      category,
      note: `自动归为${categoryInfo(category).name}`
    });
    this.ruleDraftMerchant = "";
    this.ruleDraftCategory = "food";
    state.ruleDraftMerchant = "";
    state.ruleDraftCategory = "food";
    state.sheet = null;
    this.setToast(`已记住「${merchant}」`);
    renderPhone();
    feedback(10);
  },

  filterRules(query) {
    const needle = query.trim().toLowerCase();
    let visible = 0;
    document.querySelectorAll("#rulesList .rule-card").forEach((card) => {
      const show = !needle || card.dataset.ruleSearch.includes(needle);
      card.style.display = show ? "" : "none";
      if (show) visible += 1;
    });
    const empty = document.getElementById("rulesEmpty");
    if (empty) empty.style.display = visible ? "none" : "flex";
  },

  ignorePending(id) {
    state.pending = state.pending.filter((item) => item.id !== id);
    this.setToast("已忽略，不会进入账本");
    renderPhone();
    feedback(6);
  },

  confirmPending(id) {
    const item = state.pending.find((pending) => pending.id === id);
    if (!item) return;
    state.pending = state.pending.filter((pending) => pending.id !== id);
    state.bills.unshift({
      id: `new-${Date.now()}`,
      title: item.merchant,
      note: `${categoryInfo(item.category).name} · ${item.source}`,
      category: item.category,
      amount: -item.amount,
      time: "刚刚",
      group: "今天",
      date: "12月23日",
      source: item.source
    });
    this.setToast(`已入账 ${plainMoney(item.amount)}`);
    renderPhone();
    feedback(10);
  },

  setToast(message, action = null, actionType = null) {
    state.toast = { message, action, actionType };
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      state.toast = null;
      const toast = document.querySelector(".toast");
      if (toast) toast.remove();
    }, 2800);
  },

  showToast(message) {
    this.setToast(message);
    renderPhone();
  }
};

window.app = app;

function renderPhone() {
  const phone = document.getElementById("phone");
  if (!phone) return;
  phone.dataset.theme = state.theme;
  phone.innerHTML = deviceInner(state);
  updateDockMetrics();
  syncThemeToggle();
  bindGestures();
  updateFlowNav();
  updateInspector();
}

const DOCK_SCREENS = ["bills", "insights", "settings"];
const DOCK_INDEX = { bills: 0, insights: 1, settings: 2 };

function paintDockTarget(main, screen) {
  const target = DOCK_INDEX[screen];
  if (target === undefined) return;
  main.classList.remove("is-dragging");
  main.style.setProperty("--lg-index", String(target));
  main.style.setProperty("--lg-drag-x", "0px");
  const thumb = main.querySelector(".dock-thumb");
  if (thumb) {
    thumb.style.width = "";
    thumb.style.transform = "";
    thumb.style.transformOrigin = "";
  }
  main.querySelectorAll(".dock-item").forEach((tab, index) => {
    const active = index === target;
    tab.classList.toggle("is-active", active);
    tab.classList.remove("is-preview");
    tab.setAttribute("aria-selected", String(active));
  });
}

function updateDockMetrics() {
  requestAnimationFrame(() => {
    document.querySelectorAll(".dock").forEach((dock) => {
      const main = dock.querySelector(".dock-main");
      if (!main) return;
      const inner = Math.max(0, main.clientWidth - 12);
      dock.style.setProperty("--lg-slot", `${inner / 3}px`);
      if (!main.classList.contains("is-dragging")) {
        main.style.setProperty("--lg-drag-x", "0px");
      }
    });
  });
}

function syncThemeToggle() {
  const toggle = document.getElementById("themeToggle");
  if (!toggle) return;
  toggle.setAttribute("aria-pressed", String(state.theme === "dark"));
  const label = toggle.querySelector("span:last-child");
  if (label) label.textContent = state.theme === "dark" ? "日间预览" : "深色预览";
}

function rubberband(overshoot, dimension = 92, constant = 0.55) {
  return (overshoot * dimension * constant) / (dimension + constant * Math.abs(overshoot));
}

function bindGestures() {
  document.querySelectorAll("#phone .swipe-row").forEach((row) => {
    const track = row.querySelector(".swipe-track");
    if (!track) return;
    const max = 92;
    let startX = 0;
    let startY = 0;
    let base = 0;
    let lastX = 0;
    let lastTime = 0;
    let velocity = 0;
    let axis = null;
    let active = false;

    const settle = (target) => {
      track.style.transition = "transform 0.36s cubic-bezier(0.2, 0.9, 0.25, 1)";
      track.style.transform = `translateX(${target}px)`;
      row.dataset.open = target < 0 ? "1" : "0";
      setTimeout(() => {
        track.style.transition = "";
      }, 390);
    };

    track.addEventListener("click", (event) => {
      if (row.dataset.dragged === "1") {
        event.preventDefault();
        event.stopPropagation();
        return;
      }
      if (row.dataset.open === "1") {
        settle(0);
        return;
      }
      app.openDetail(row.dataset.billId);
    });

    row.addEventListener("pointerdown", (event) => {
      if (event.target.closest(".swipe-actions")) return;
      active = true;
      startX = event.clientX;
      startY = event.clientY;
      lastX = event.clientX;
      lastTime = performance.now();
      velocity = 0;
      axis = null;
      base = row.dataset.open === "1" ? -max : 0;
      row.dataset.dragged = "0";
      row.dataset.current = String(base);
    });

    row.addEventListener("pointermove", (event) => {
      if (!active) return;
      const dx = event.clientX - startX;
      const dy = event.clientY - startY;
      if (axis === null) {
        if (Math.abs(dx) < 7 && Math.abs(dy) < 7) return;
        axis = Math.abs(dx) > Math.abs(dy) + 2 ? "x" : "y";
        if (axis === "y") {
          active = false;
          return;
        }
        try {
          row.setPointerCapture(event.pointerId);
        } catch (_) {}
      }
      if (axis !== "x") return;
      event.preventDefault();
      const now = performance.now();
      const deltaTime = Math.max(1, now - lastTime);
      velocity = ((event.clientX - lastX) / deltaTime) * 1000;
      lastX = event.clientX;
      lastTime = now;

      let next = base + dx;
      if (next > 0) {
        next = rubberband(next);
      } else if (next < -max) {
        next = -max - rubberband(-max - next);
      }
      track.style.transition = "none";
      track.style.transform = `translateX(${next}px)`;
      row.dataset.current = String(next);
      row.dataset.dragged = "1";
    });

    const endDrag = () => {
      if (!active) return;
      active = false;
      if (axis !== "x") return;
      const current = Number(row.dataset.current || base);
      const projected = current + (velocity / 1000) * (0.998 / (1 - 0.998));
      const target = projected < -max / 2 ? -max : 0;
      settle(target);
      clearTimeout(gestureResetTimer);
      gestureResetTimer = setTimeout(() => {
        row.dataset.dragged = "0";
      }, 70);
    };

    row.addEventListener("pointerup", endDrag);
    row.addEventListener("pointercancel", endDrag);
  });

  bindDockGestures();

  const layer = document.querySelector("#phone .sheet-layer");
  const sheet = document.querySelector("#phone .sheet");
  const handle = document.querySelector("#phone .sheet-handle-wrap");
  if (!layer || !sheet || !handle) return;
  let dragging = false;
  let startY = 0;
  let lastY = 0;
  let lastTime = 0;
  let velocity = 0;
  let currentY = 0;

  handle.addEventListener("pointerdown", (event) => {
    dragging = true;
    startY = event.clientY;
    lastY = event.clientY;
    lastTime = performance.now();
    velocity = 0;
    currentY = 0;
    sheet.style.animation = "none";
    layer.classList.remove("settling");
    layer.classList.add("dragging");
    try {
      handle.setPointerCapture(event.pointerId);
    } catch (_) {}
  });

  handle.addEventListener("pointermove", (event) => {
    if (!dragging) return;
    const delta = event.clientY - startY;
    currentY = Math.max(0, delta);
    const now = performance.now();
    const deltaTime = Math.max(1, now - lastTime);
    velocity = ((event.clientY - lastY) / deltaTime) * 1000;
    lastY = event.clientY;
    lastTime = now;
    sheet.style.transform = `translateY(${currentY}px)`;
  });

  const endSheetDrag = () => {
    if (!dragging) return;
    dragging = false;
    layer.classList.remove("dragging");
    layer.classList.add("settling");
    if (currentY > 120 || velocity > 650) {
      sheet.style.transform = "translateY(110%)";
      setTimeout(() => app.closeSheet(), 150);
    } else {
      sheet.style.transform = "translateY(0px)";
      setTimeout(() => {
        layer.classList.remove("settling");
        sheet.style.transform = "";
        sheet.style.animation = "";
      }, 330);
    }
  };

  handle.addEventListener("pointerup", endSheetDrag);
  handle.addEventListener("pointercancel", endSheetDrag);
}

function bindDockGestures() {
  const dock = document.querySelector("#phone .dock");
  const main = dock?.querySelector(".dock-main");
  if (!dock || !main) return;
  const tabs = [...main.querySelectorAll(".dock-item")];
  let drag = null;
  let suppressClickUntil = 0;

  const clamp = (value, min, max) => Math.min(max, Math.max(min, value));
  const preview = (fraction) => {
    const checked = Math.round(clamp(fraction, 0, 2));
    tabs.forEach((tab, index) => {
      tab.classList.toggle("is-preview", index === checked);
    });
  };

  const settleDock = (screen, target, immediate = false) => {
    paintDockTarget(main, screen);
    const focusTarget = () => tabs[target]?.focus({ preventScroll: true });
    if (immediate) {
      if (target === DOCK_INDEX[state.screen] && screen === state.screen) {
        focusTarget();
      } else {
        app.commitDockTab(screen, 0);
      }
      return;
    }
    app.commitDockTab(screen, 290);
  };

  main.addEventListener("pointerdown", (event) => {
    if (event.button !== 0 && event.pointerType === "mouse") return;
    const tab = event.target.closest(".dock-item");
    if (!tab) return;
    app.cancelDockCommit();
    const rect = main.getBoundingClientRect();
    const inset = 6;
    const slot = Math.max(1, (rect.width - inset * 2) / 3);
    const startIndex = DOCK_INDEX[tab.dataset.tab] ?? 0;
    drag = {
      pointerId: event.pointerId,
      startX: event.clientX,
      startIndex,
      rect,
      inset,
      slot,
      lastX: event.clientX,
      lastTime: performance.now(),
      velocity: 0,
      dragging: false
    };
    try {
      main.setPointerCapture(event.pointerId);
    } catch (_) {}
    tab.classList.add("is-pressing");
  });

  main.addEventListener("pointermove", (event) => {
    if (!drag || event.pointerId !== drag.pointerId) return;
    const dx = event.clientX - drag.startX;
    const now = performance.now();
    const dt = Math.max(1, now - drag.lastTime);
    drag.velocity = ((event.clientX - drag.lastX) / dt) * 1000;
    drag.lastX = event.clientX;
    drag.lastTime = now;
    if (!drag.dragging && Math.abs(dx) < 8) return;
    drag.dragging = true;
    main.classList.add("is-dragging");
    tabs.forEach((tab) => tab.classList.remove("is-pressing"));
    if (event.cancelable) event.preventDefault();
    const rawDelta = clamp(dx / drag.slot, -drag.startIndex, 2 - drag.startIndex);
    const fraction = drag.startIndex + rawDelta;
    const dragX = (fraction - drag.startIndex) * drag.slot;
    main.style.setProperty("--lg-index", String(drag.startIndex));
    main.style.setProperty("--lg-drag-x", `${dragX}px`);
    const thumb = main.querySelector(".dock-thumb");
    if (thumb) {
      const stretch = 1 + Math.min(0.18, Math.abs(dragX) / Math.max(1, drag.slot * 5.5));
      thumb.style.width = `calc((100% - 12px) / 3)`;
      thumb.style.transform = `translateX(${drag.startIndex * drag.slot + dragX}px) scaleX(${stretch})`;
      thumb.style.transformOrigin = dragX >= 0 ? "center left" : "center right";
    }
    preview(fraction);
  });

  const finish = (event, cancelled = false) => {
    if (!drag || (event && event.pointerId !== drag.pointerId)) return;
    const current = drag;
    drag = null;
    tabs.forEach((tab) => tab.classList.remove("is-pressing"));
    main.classList.remove("is-dragging");
    if (current.dragging) suppressClickUntil = performance.now() + 260;
    const raw = Number((main.style.getPropertyValue("--lg-drag-x") || "0px").replace("px", "")) || 0;
    const slotVelocity = current.velocity / Math.max(1, current.slot);
    const projected = current.startIndex + raw / current.slot + slotVelocity * 0.16;
    const target = cancelled
      ? Math.max(0, Math.min(2, DOCK_INDEX[state.screen] ?? 0))
      : clamp(Math.round(projected), 0, 2);
    const screen = DOCK_SCREENS[target];
    if (!current.dragging && !cancelled) return;
    if (current.dragging) feedback(6);
    settleDock(screen, target, cancelled);
  };

  main.addEventListener("pointerup", (event) => finish(event, false));
  main.addEventListener("pointercancel", (event) => finish(event, true));
  main.addEventListener("lostpointercapture", (event) => finish(event, true));

  main.addEventListener(
    "click",
    (event) => {
      const tab = event.target.closest(".dock-item");
      if (!tab) return;
      event.preventDefault();
      event.stopPropagation();
      if (performance.now() < suppressClickUntil) return;
      app.activateDockTab(tab.dataset.tab);
    },
    true
  );

  const add = dock.querySelector(".dock-add");
  if (add) {
    add.addEventListener("pointerdown", () => {
      add.classList.add("is-pressing");
    });
    add.addEventListener("pointerup", () => add.classList.remove("is-pressing"));
    add.addEventListener("pointercancel", () => add.classList.remove("is-pressing"));
    add.addEventListener("pointerleave", () => add.classList.remove("is-pressing"));
  }
}

window.addEventListener("resize", () => {
  updateDockMetrics();
});

const FLOW_GROUPS = [
  {
    label: "核心",
    items: [
      { id: "bills", label: "账单总览", icon: "receipt", action: "app.go('bills')" },
      { id: "insights", label: "洞察与趋势", icon: "chart", action: "app.go('insights')" }
    ]
  },
  {
    label: "快速记账",
    items: [
      { id: "text", label: "说一句", icon: "message", action: "app.openCapture('text')" },
      { id: "image", label: "扫一张小票", icon: "scan", action: "app.openCapture('image')" },
      { id: "add", label: "记一笔", icon: "plus", action: "app.openSheet('add')" }
    ]
  },
  {
    label: "账本操作",
    items: [
      { id: "pending", label: "待确认账单", icon: "bell", action: "app.go('pending')" },
      { id: "detail", label: "账单详情", icon: "pencil", action: "app.openDetail('lunch')" },
      { id: "budget", label: "设置预算", icon: "wallet", action: "app.openSheet('budget')" }
    ]
  },
  {
    label: "设置与识别",
    items: [
      { id: "settings", label: "设置首页", icon: "sliders", action: "app.go('settings')" },
      { id: "models", label: "模型与识别", icon: "cpu", action: "app.go('models')" },
      { id: "smart", label: "智能记账", icon: "sparkles", action: "app.go('smart')" },
      { id: "platforms", label: "识别平台", icon: "grid", action: "app.go('platforms')" }
    ]
  },
  {
    label: "数据",
    items: [
      { id: "rules", label: "商户规则", icon: "tag", action: "app.go('rules')" },
      { id: "export", label: "导出账单", icon: "download", action: "app.go('export')" }
    ]
  }
];

function buildFlowNav() {
  const host = document.getElementById("flowNav");
  if (!host) return;
  host.innerHTML = FLOW_GROUPS.map(
    (group) => `
      <div class="flow-group">
        <span class="flow-group-label">${group.label}</span>
        ${group.items
          .map(
            (item) => `
              <button type="button" class="flow-link" data-flow="${item.id}" onclick="${item.action}">
                ${ico(item.icon)}<span>${item.label}</span>
              </button>
            `
          )
          .join("")}
      </div>
    `
  ).join("");
}

function activeFlow(ctx) {
  if (ctx.sheet === "add") return "add";
  if (ctx.sheet === "budget") return "budget";
  if (ctx.screen === "bills") return "bills";
  if (ctx.screen === "insights" || ctx.screen === "subcategory") return "insights";
  if (ctx.screen === "capture") return ctx.captureMode;
  if (ctx.screen === "pending") return "pending";
  if (ctx.screen === "detail") return "detail";
  if (ctx.screen === "settings") return "settings";
  if (ctx.screen === "models" || ctx.screen === "provider") return "models";
  if (ctx.screen === "smart") return "smart";
  if (ctx.screen === "platforms") return "platforms";
  if (ctx.screen === "rules") return "rules";
  if (ctx.screen === "export") return "export";
  return "";
}

function updateFlowNav() {
  const active = activeFlow(state);
  document.querySelectorAll(".flow-link").forEach((button) => {
    button.classList.toggle("is-active", button.dataset.flow === active);
  });
}

const INSPECTOR = {
  bills: {
    tag: "01 · 账本首页",
    title: "先回答“还剩多少”，再回答“刚刚发生了什么”。",
    desc: "首页不再从灰色列表开始，而是用一张深墨色总览卡建立财务锚点；待确认账单只占一条低打扰提醒。",
    tips: [
      "预算胶囊是直接入口，点开后是底部面板，不是新页面。",
      "时间分段只用一枚滑块移动，列表数字保持同屏，不闪白。",
      "账单左滑 1:1 跟手；删除前会确认，删除后还能撤销。",
      "悬浮 Dock 把“去哪里”和“记一笔”明确分开。"
    ]
  },
  insights: {
    tag: "02 · 洞察",
    title: "把统计从报表，改成能继续操作的发现。",
    desc: "先给一句结论，再给环形比例和可点击的分类条。用户看见的不是一张孤立图表，而是下一步可以打开的分类账单。",
    tips: [
      "支出 / 收入用同一个分段控件切换，布局不跳动。",
      "“居住是本月最大支出”是解释，不是装饰标题。",
      "分类条本身就是按钮，点击进入该分类的账单列表。",
      "预算卡与首页使用同一数字口径，避免两处说法不一致。"
    ]
  },
  add: {
    tag: "03 · 记一笔",
    title: "先把金额和分类记下，其他能力作为低干扰入口。",
    desc: "半屏中性玻璃面板让快速记账一步完成；扫小票和说一句保留为同一面板里的备选输入方式，不抢占主路径。",
    tips: [
      "金额是唯一视觉中心，默认选中常用分类。",
      "主体是中性白玻璃，只有保存按钮使用实色主题蓝。",
      "扫小票和说一句是次级入口，不改变面板高度。",
      "保存后直接回到账单并给出可读的成功反馈。"
    ]
  },
  "capture-input": {
    tag: "04 · 说一句",
    title: "输入像发消息，提交前不强迫用户选分类。",
    desc: "一句自然语言就够。示例短句降低第一次使用的门槛，按钮在文本为空时明确禁用；提交后先整理，再让用户确认。",
    tips: [
      "输入区像一张可触摸的纸卡，聚焦时有蓝边和柔和外环。",
      "语音按钮放在拇指可达的右下角，不抢主提交动作。",
      "“识别并整理”与“直接入账”语义分开，建立信任。",
      "每句示例都能一键填入，而不是只做说明文字。"
    ]
  },
  "capture-scanning": {
    tag: "05 · 识别中",
    title: "等待也解释系统正在做什么。",
    desc: "识别不是一整块无内容的转圈。三个阶段呈现进度，图片模式保留小票与扫描线，让反馈和对象保持空间一致。",
    tips: [
      "处理通常 2–4 秒；没有人为延迟或假进度条。",
      "金额、分类、时间三步顺序与实际处理链一致。",
      "原始内容继续保留，失败时不会要求重新输入。",
      "成功时有单次轻触觉，不在整个等待过程持续震动。"
    ]
  },
  "capture-result": {
    tag: "06 · 确认结果",
    title: "这是全案最重要的改动：识别后先对一下，再入账。",
    desc: "AI 对金额和分类的判断不是不可撤销的事实。结果以一张可逐行编辑的账单卡出现，用户确认后才写数据库。",
    tips: [
      "金额最大，分类、时间、备注按编辑频率纵向排列。",
      "置信度和“确认后才保存”紧贴结果，降低误记焦虑。",
      "“继续记”与“确认入账”主次明确，避免误触丢结果。",
      "修改分类会回到同一张结果卡，不打断流程。"
    ]
  },
  "capture-preview": {
    tag: "07 · 小票预览",
    title: "在开始识别前，先让用户确认画面够清楚。",
    desc: "小票被放在柔和的取景舞台中，和系统相机、相册的选择保持熟悉感；隐私说明与开始按钮在同一屏可见。",
    tips: [
      "画面清晰状态用文字 + 绿点双重表达。",
      "如果文字太小，可一键“改说一句”，不用退出重来。",
      "图片只在本次识别发送，不保存云端副本。",
      "系统相机和 Photo Picker 仍然负责真正的采集。"
    ]
  },
  "capture-error": {
    tag: "08 · 识别失败",
    title: "失败时保留内容、解释原因，并给出两条明确出路。",
    desc: "错误不使用整屏红色，也不抹掉用户输入。页面说明“未保存任何账单”，把重试和换模型并列放在拇指区。",
    tips: [
      "网络超时与模型不支持图片使用不同说明。",
      "失败不会写入账本，也不会污染预算和统计。",
      "换模型是次级动作，重试仍是主按钮。",
      "重试从当前内容继续，不重新走选择流程。"
    ]
  },
  detail: {
    tag: "09 · 账单详情",
    title: "详情页既是阅读，也是低摩擦编辑。",
    desc: "金额和分类先给一眼确认，字段以系统设置式的行出现；点哪一项就改哪一项。删除被降到底部，并继续保留确认与撤销。",
    tips: [
      "顶部大金额和分类色块强化识别，不重复首页列表样式。",
      "字段行留白 57px，视觉紧凑但热区足够。",
      "明确显示来源与脱敏说明，解释这笔账从哪里来。",
      "删除不是主操作，不靠红色描边抢走注意力。"
    ]
  },
  pending: {
    tag: "10 · 待确认",
    title: "自动识别与正式账本之间，必须有一道清晰缓冲带。",
    desc: "来自通知或页面识别的交易先停在这里。忽略和确认并排，卡片显示来源、分类、时间与置信度，所有信息都服务于判断。",
    tips: [
      "“尚未入账”是状态标签，不是只有颜色的小圆点。",
      "确认后立即进入首页，并给一次成功反馈。",
      "忽略不会删除通知原文，只代表不计入账本。",
      "全部处理完回到友好的空状态，而不是空白页。"
    ]
  },
  settings: {
    tag: "11 · 设置首页",
    title: "设置不是功能垃圾桶，而是对隐私和系统的控制面板。",
    desc: "每个入口用图标、标题、当前状态和一句解释构成。最上方先给隐私承诺，待确认、模型和智能记账都能一眼看到当前状态。",
    tips: [
      "状态直接写在行内，减少“点进去才知道”。",
      "分组按用户任务组织：记账、账本、平台、应用。",
      "深色模式在本页可直接预览，列表和玻璃材质同步变化。",
      "底部保留克制的版本信息，不显示营销内容。"
    ]
  },
  models: {
    tag: "12 · 模型与识别",
    title: "当前模型是一张主卡，不是一个被选中的普通列表项。",
    desc: "深蓝主卡明确“现在用谁”和能力边界；其他模型保持可选列表。测试连接结果显示在卡片下方，用户无需离开页面寻找反馈。",
    tips: [
      "“仅文字 / 可看图”在切换前就可见，避免识别时才失败。",
      "点击整个模型行即可切换，单选圆点给出明确状态。",
      "右上角 + 只负责添加，不混入切换逻辑。",
      "API Key 的保存方式紧跟模型列表，减少安全疑问。"
    ]
  },
  provider: {
    tag: "13 · 服务商配置",
    title: "高级配置保持完整，但用普通语言解释每一项。",
    desc: "预置服务只强调 API Key，自定义服务再暴露地址和模型名。输入框有清晰聚焦态，测试结果以内联状态卡返回。",
    tips: [
      "测试只发送最小请求，不使用用户账单数据。",
      "密钥字段默认遮蔽，眼睛按钮只改变显示状态。",
      "保存后回到模型页并保留连接成功状态。",
      "错误说明可以行动：检查 Key、地址或模型名。"
    ]
  },
  smart: {
    tag: "14 · 智能记账",
    title: "把“智能”拆成可见的来源、权限和边界。",
    desc: "总开关先解释影响；开启后显示哪些通知来源正在工作、各项权限是什么状态。关闭时内容降饱和但保留位置，避免用户失去空间记忆。",
    tips: [
      "权限行同时显示图标、作用范围和已授权 / 需授权。",
      "页面明确写明不读密码、不点击、不自动付款。",
      "每项权限都能直接进入下一步设置。",
      "识别结果永远进入待确认，不绕过用户决定。"
    ]
  },
  platforms: {
    tag: "15 · 识别平台",
    title: "平台选择做成可一眼扫描的双列卡片，而不是长开关列表。",
    desc: "每个平台有独立品牌标记、名称和勾选状态。顶部数量摘要帮助确认范围，底部解释读取触发时机与丢弃策略。",
    tips: [
      "勾选用整张卡变色 + 圆形对勾，鼠标与触屏都易识别。",
      "8 个平台同屏可见，不需要在设置层级里来回滚动。",
      "只读取支付结果页，不读取聊天和输入框。",
      "每次抽取后立即丢弃整页原文。"
    ]
  },
  rules: {
    tag: "16 · 商户规则",
    title: "让用户教一次，之后每次少改一次。",
    desc: "规则以商户和分类标签呈现，搜索框即时过滤。新增规则时只问两个核心问题：匹配什么商户、归到哪个分类。",
    tips: [
      "规则优先级高于模型默认结果，但仍有疑问时不强套。",
      "搜索结果为空时给新增入口，而不是只显示“无结果”。",
      "顶部 + 与内容区位置一致，随时可新增。",
      "每条规则可以编辑和删除，保留用户控制权。"
    ]
  },
  export: {
    tag: "17 · 导出",
    title: "导出前让用户看清范围、数量和格式。",
    desc: "范围是大号可选卡片，下方用三格摘要确认将带走什么。主按钮只做一件事；完成后替换为文件卡和分享动作。",
    tips: [
      "选择范围立即更新摘要，不会点完才看到结果。",
      "按钮有生成中状态，完成反馈不需要额外弹窗。",
      "导出文件不包含 API Key 与识别原文。",
      "文件只保存在用户选择的位置。"
    ]
  },
  "export-done": {
    tag: "17 · 导出完成",
    title: "完成后保留文件身份，再给下一步。",
    desc: "成功状态显示文件名和大小，底部按钮变成“打开文件”和“分享文件”，不再重复“导出”。",
    tips: [
      "文件名直接可核对，减少在下载目录里找错。",
      "分享由系统面板完成，App 不自造分享页。",
      "完成反馈使用绿卡与一次轻触觉，不播放庆祝动画。",
      "重新改范围会回到未导出状态。"
    ]
  },
  subcategory: {
    tag: "18 · 分类账单",
    title: "从洞察点进来，应该立即看到“这个数字由哪些账组成”。",
    desc: "分类图标、总额、笔数固定在顶部，下面复用首页账单行。用户不需要在另一个页面重新学习列表操作。",
    tips: [
      "金额和笔数先行，解释分类规模。",
      "账单行保持与首页相同的左滑和点击行为。",
      "没有记录时仍可从这里直接记一笔。",
      "返回后仍停留在洞察原来的支出 / 收入状态。"
    ]
  },
  budget: {
    tag: "19 · 预算面板",
    title: "预算只设目标，不限制用户继续记账。",
    desc: "金额输入成为面板视觉中心，常用额度一键填入；实时预览剩余金额和已用比例，让调整后果立即可见。",
    tips: [
      "输入时只更新预览，不反复重绘整张面板。",
      "80% 与 100% 各提醒一次，控制打扰频率。",
      "保存后首页总览卡与洞察预算卡同步更新。",
      "取消和向下拖拽都能无损退出。"
    ]
  },
  period: {
    tag: "20 · 时间范围",
    title: "常用范围一键到，日历负责精确选择。",
    desc: "今天、本周、本月、今年四项位于顶部；本月日历作为第二层。选中范围对账单和洞察同时生效，减少重复操作。",
    tips: [
      "今天用蓝色实心，已在范围内用浅蓝底。",
      "保留“今天”快捷按钮，随时回到当前。",
      "左右翻月只改变日历，不误触列表筛选。",
      "范围切换以内容更新为主，不播放全屏转场。"
    ]
  },
  category: {
    tag: "21 · 分类选择",
    title: "分类用大块的图标网格，选中态只保留一个焦点。",
    desc: "11 个固定分类以三列排列，图标语义和颜色稳定出现在账单、洞察和设置中；关闭面板即保留原选择，点击即提交。",
    tips: [
      "每个分类都有图标和文字，色弱用户也能分辨。",
      "选中态同时使用蓝色文字、边框和浅蓝底。",
      "分类决定统计，具体信息继续放在备注。",
      "在识别结果里修改分类会返回同一张确认卡。"
    ]
  },
  delete: {
    tag: "22 · 删除确认",
    title: "危险不藏，但也不要让每一次删除都像事故。",
    desc: "确认面板重述将删除的账单与金额，解释后果并保留取消。确认后仍给撤销，不把弹窗当作唯一的防错手段。",
    tips: [
      "删除按钮使用语义红，但不放大到整屏。",
      "确认文案写清“从账本和统计中移除”。",
      "删除后提示条保留“撤销”，给失误一条回路。",
      "只有真正不可逆动作才值得这样确认。"
    ]
  },
  addModel: {
    tag: "23 · 添加模型",
    title: "选择服务商时先说明差异，再进入密钥配置。",
    desc: "四个服务商用品牌标记和简短能力说明呈现；已添加的模型不会消失，而是变成“切换为当前”。",
    tips: [
      "图片能力在添加前就显示，避免使用时才发现。",
      "选中服务商与主卡保持同一视觉语言。",
      "下一步只填密钥，降低配置负担。",
      "密钥只在本机保存，不进入导出。"
    ]
  },
  addRule: {
    tag: "24 · 新增商户规则",
    title: "一张表单只解决两件事：匹配谁，归到哪里。",
    desc: "关键词输入放在顶部，分类图标网格紧随其后。输入过程中不重绘整张面板，选择分类后仍保留已输入的关键词。",
    tips: [
      "关键词支持商户名的一部分，例如“星巴克”。",
      "没有关键词时给出明确提示，不创建空规则。",
      "保存后新规则出现在列表顶部并可搜索。",
      "关闭面板不会改动已有规则。"
    ]
  }
};

function inspectorKey(ctx) {
  if (ctx.sheet === "add") return "add";
  if (ctx.sheet === "budget") return "budget";
  if (ctx.sheet === "period") return "period";
  if (ctx.sheet === "category") return "category";
  if (ctx.sheet === "delete") return "delete";
  if (ctx.sheet === "addModel") return "addModel";
  if (ctx.sheet === "addRule") return "addRule";
  if (ctx.screen === "capture") return `capture-${ctx.captureStep}`;
  if (ctx.screen === "export" && ctx.exportStatus === "done") return "export-done";
  return ctx.screen;
}

function updateInspector() {
  const host = document.getElementById("inspector");
  if (!host) return;
  const note = INSPECTOR[inspectorKey(state)] || INSPECTOR.bills;
  host.innerHTML = `
    <span class="inspector-kicker">${escapeHtml(note.tag)}</span>
    <h2>${escapeHtml(note.title)}</h2>
    <p class="inspector-copy">${escapeHtml(note.desc)}</p>
    <ul class="inspector-list">
      ${note.tips.map((tip, index) => `<li><b>${String(index + 1).padStart(2, "0")}</b><span>${escapeHtml(tip)}</span></li>`).join("")}
    </ul>
  `;
}

const BOARD_ITEMS = [
  { id: "home", title: "账单 · 月视图", subtitle: "深墨总览卡 + 按日账单 + 悬浮 Dock", group: "core", context: { screen: "bills", period: "month" } },
  { id: "insights", title: "洞察 · 支出", subtitle: "结论、趋势、分类占比与预算", group: "core", context: { screen: "insights", insightType: "expense" } },
  { id: "home-dark", title: "账单 · 深色", subtitle: "同一层级与同一语义色", group: "core", context: { screen: "bills", period: "month", theme: "dark" } },
  { id: "empty", title: "空白账本", subtitle: "解释下一步，而不是只显示“暂无数据”", group: "core", context: { screen: "bills", period: "empty" } },
  { id: "add", title: "记一笔 · 半屏面板", subtitle: "金额、分类、备注与可选的识别入口", group: "capture", context: { screen: "bills", sheet: "add" } },
  { id: "text-input", title: "说一句 · 输入", subtitle: "自然语言 + 示例 + 主提交", group: "capture", context: { screen: "capture", captureMode: "text", captureStep: "input" } },
  { id: "text-scanning", title: "说一句 · 识别中", subtitle: "三阶段解释正在发生什么", group: "capture", context: { screen: "capture", captureMode: "text", captureStep: "scanning", prompt: "午饭 28，公司附近" } },
  { id: "text-result", title: "说一句 · 确认结果", subtitle: "先对一下，再入账", group: "capture", context: { screen: "capture", captureMode: "text", captureStep: "result", prompt: "午饭 28，公司附近", selectedCategory: "food" } },
  { id: "image-preview", title: "扫小票 · 预览", subtitle: "清晰度确认 + 隐私说明", group: "capture", context: { screen: "capture", captureMode: "image", captureStep: "preview" } },
  { id: "image-scanning", title: "扫小票 · 读取中", subtitle: "对象不动，扫描线和阶段推进", group: "capture", context: { screen: "capture", captureMode: "image", captureStep: "scanning" } },
  { id: "capture-error", title: "识别失败", subtitle: "保留内容、解释原因、重试或换模型", group: "capture", context: { screen: "capture", captureMode: "image", captureStep: "error" } },
  { id: "detail", title: "账单详情", subtitle: "一眼确认 + 逐项低摩擦编辑", group: "capture", context: { screen: "detail", selectedBill: "lunch" } },
  { id: "category", title: "分类选择", subtitle: "11 个固定分类的图标网格", group: "capture", context: { screen: "detail", selectedBill: "lunch", sheet: "category", selectedCategory: "food" } },
  { id: "delete", title: "删除确认", subtitle: "重述后果，同时保留撤销", group: "capture", context: { screen: "detail", selectedBill: "lunch", sheet: "delete", sheetBillId: "lunch" } },
  { id: "pending", title: "待确认账单", subtitle: "自动识别与正式账本之间的缓冲带", group: "capture", context: { screen: "pending" } },
  { id: "pending-empty", title: "待确认已清空", subtitle: "完成后回到友好空状态", group: "capture", context: { screen: "pending", pending: [] } },
  { id: "settings", title: "设置 · 浅色", subtitle: "按用户任务分组的状态面板", group: "settings", context: { screen: "settings" } },
  { id: "settings-dark", title: "设置 · 深色", subtitle: "玻璃、文字和语义色同步适配", group: "settings", context: { screen: "settings", theme: "dark" } },
  { id: "models", title: "模型与识别", subtitle: "当前模型主卡 + 其他模型列表", group: "settings", context: { screen: "models" } },
  { id: "add-model", title: "添加模型", subtitle: "先看能力，再进入密钥配置", group: "settings", context: { screen: "models", sheet: "addModel", sheetProvider: "kimi" } },
  { id: "provider", title: "服务商配置", subtitle: "接口、模型、密钥和内联测试状态", group: "settings", context: { screen: "provider", testStatus: "ok" } },
  { id: "smart", title: "智能记账", subtitle: "来源、权限和隐私边界", group: "settings", context: { screen: "smart" } },
  { id: "platforms", title: "识别平台", subtitle: "8 个平台的双列选择卡", group: "settings", context: { screen: "platforms" } },
  { id: "period", title: "时间范围", subtitle: "快捷范围 + 月历第二层", group: "data", context: { screen: "bills", sheet: "period", period: "month" } },
  { id: "budget", title: "预算设置", subtitle: "目标不是限制，实时预览调整后果", group: "data", context: { screen: "bills", sheet: "budget", budgetValue: "4800" } },
  { id: "rules", title: "商户规则", subtitle: "可搜索的商户 → 分类记忆", group: "data", context: { screen: "rules" } },
  { id: "add-rule", title: "新增商户规则", subtitle: "只问匹配谁、归到哪里", group: "data", context: { screen: "rules", sheet: "addRule", ruleDraftCategory: "food", ruleDraftMerchant: "星巴克" } },
  { id: "export", title: "导出账单", subtitle: "范围、数量与格式一次确认", group: "data", context: { screen: "export", exportPeriod: "month", exportStatus: "idle" } },
  { id: "export-done", title: "导出完成", subtitle: "保留文件身份，再给打开与分享", group: "data", context: { screen: "export", exportPeriod: "month", exportStatus: "done" } },
  { id: "subcategory", title: "分类账单", subtitle: "从洞察进入，继续使用首页账单行", group: "data", context: { screen: "subcategory", selectedCategory: "food" } }
];

function renderBoard() {
  const grid = document.getElementById("boardGrid");
  if (!grid) return;
  grid.innerHTML = BOARD_ITEMS.map((item, index) => {
    const ctx = { ...createInitialState(), ...item.context };
    return `
      <article class="board-item" data-group="${item.group}">
        <div class="mock-frame">
          <div class="mock-stage">
            <div class="phone" data-theme="${ctx.theme}">${deviceInner(ctx)}</div>
          </div>
        </div>
        <div class="board-caption">
          <div><b>${escapeHtml(item.title)}</b><small>${escapeHtml(item.subtitle)}</small></div>
          <span>${String(index + 1).padStart(2, "0")}</span>
        </div>
      </article>
    `;
  }).join("");
  const count = BOARD_ITEMS.length;
  const tabCount = document.querySelector('[data-view="board"] span');
  if (tabCount) tabCount.textContent = String(count);
  const kicker = document.querySelector("#view-board .panel-kicker");
  if (kicker) kicker.textContent = `FULL SCREEN MAP · ${count} FRAMES`;
}

function filterBoard(group) {
  document.querySelectorAll("#boardFilters button").forEach((button) => {
    button.classList.toggle("is-active", button.dataset.filter === group);
  });
  document.querySelectorAll(".board-item").forEach((item) => {
    item.classList.toggle("is-hidden", group !== "all" && item.dataset.group !== group);
  });
}

function switchView(view) {
  document.querySelectorAll(".mode-tab").forEach((tab) => {
    tab.classList.toggle("is-active", tab.dataset.view === view);
  });
  document.querySelectorAll(".view").forEach((panel) => {
    panel.classList.toggle("is-active", panel.id === `view-${view}`);
  });
}

function bindShellEvents() {
  document.querySelectorAll(".mode-tab").forEach((tab) => {
    tab.addEventListener("click", () => switchView(tab.dataset.view));
  });
  document.querySelectorAll("#boardFilters button").forEach((button) => {
    button.addEventListener("click", () => filterBoard(button.dataset.filter));
  });
  document.querySelectorAll("[data-action]").forEach((button) => {
    button.addEventListener("click", () => {
      switchView("play");
      const action = button.dataset.action;
      if (action === "open-add") app.openSheet("add");
      if (action === "capture-text") app.openCapture("text");
      if (action === "open-budget") app.openSheet("budget");
      if (action === "toggle-theme") app.toggleTheme();
      if (action === "swipe-hint") {
        state.period = "month";
        state.screen = "bills";
        state.sheet = null;
        app.showToast("向左拖动任意账单行试试");
      }
    });
  });
  const themeToggle = document.getElementById("themeToggle");
  if (themeToggle) themeToggle.addEventListener("click", () => app.toggleTheme());
  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && state.sheet) app.closeSheet();
  });
}

function init() {
  const params = new URLSearchParams(window.location.search);
  const requestedScreen = params.get("screen");
  if (requestedScreen) state.screen = requestedScreen;
  const requestedSheet = params.get("sheet");
  if (requestedSheet) state.sheet = requestedSheet;
  const requestedPeriod = params.get("period");
  if (requestedPeriod) state.period = requestedPeriod;
  const requestedTheme = params.get("theme");
  if (requestedTheme === "dark" || requestedTheme === "light") state.theme = requestedTheme;
  const requestedCapture = params.get("capture");
  if (requestedCapture === "text" || requestedCapture === "image") {
    state.screen = "capture";
    state.captureMode = requestedCapture;
    state.captureStep = params.get("step") || (requestedCapture === "image" ? "preview" : "input");
    if (state.captureStep === "result") {
      state.prompt = params.get("prompt") || "午饭 28，公司附近";
      state.selectedCategory = "food";
    }
  }
  const requestedModel = params.get("model");
  if (requestedModel) state.currentModel = requestedModel;
  buildFlowNav();
  renderBoard();
  bindShellEvents();
  renderPhone();
  const requestedView = params.get("view");
  if (["play", "board", "system"].includes(requestedView)) switchView(requestedView);
  const requestedFilter = params.get("filter");
  if (requestedFilter) filterBoard(requestedFilter);
}

init();
