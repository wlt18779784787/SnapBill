package org.snapbill.app.service

import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories
import java.util.Locale

internal data class BillClassification(
    val type: String,
    val category: String,
    val subcategory: String
)

private data class KeywordRule(
    val keywords: List<String>,
    val category: String? = null,
    val subcategory: String? = null,
    val type: String? = null
)

/**
 * Deterministic keyword mapping so common entries never fall back to "其他" even when the model
 * is unsure. Rules are ordered from specific to generic; the first match wins.
 */
internal object BillClassifier {

    private val rules: List<KeywordRule> = listOf(
        // Income first so "发工资" is never treated as an expense category.
        KeywordRule(listOf("工资", "薪水", "薪资", "月薪", "发薪"), "工资", "工资", "income"),
        KeywordRule(listOf("奖金", "年终奖", "绩效", "提成", "加班费"), "工资", "奖金", "income"),
        KeywordRule(listOf("补贴", "津贴", "餐补", "房补", "交通补"), "工资", "补贴", "income"),
        KeywordRule(listOf("理财收益", "基金收益", "股票收益", "利息", "分红", "收益"), "投资", "理财收益", "income"),
        KeywordRule(listOf("退款", "到账", "收款", "收入", "进账"), null, null, "income"),

        // 餐饮
        KeywordRule(listOf("早餐", "早饭", "包子", "豆浆", "油条", "煎饼", "肠粉", "粥"), "餐饮", "早餐"),
        KeywordRule(listOf("午餐", "午饭", "中饭", "中午饭", "工作餐", "便当"), "餐饮", "午餐"),
        KeywordRule(listOf("晚餐", "晚饭", "夜宵", "宵夜"), "餐饮", "晚餐"),
        KeywordRule(listOf("外卖", "美团", "饿了么"), "餐饮", "外卖"),
        KeywordRule(listOf("咖啡", "奶茶", "星巴克", "瑞幸", "库迪", "蜜雪", "喜茶", "茶百道", "古茗", "霸王茶姬", "饮料", "果汁", "可乐", "矿泉水"), "餐饮", "饮品"),
        KeywordRule(listOf("零食", "水果", "雪糕", "冰淇淋", "薯片", "饼干", "面包", "蛋糕", "甜品"), "餐饮", "零食"),
        KeywordRule(listOf("买菜", "菜市场", "生鲜", "盒马", "叮咚", "朴朴", "蔬菜"), "餐饮", "买菜"),
        KeywordRule(listOf("聚餐", "请客", "烧烤", "火锅", "烤肉"), "餐饮", "聚餐"),
        KeywordRule(listOf("吃饭", "食堂", "麻辣烫", "沙县", "麦当劳", "肯德基", "汉堡", "披萨", "寿司", "面馆", "餐厅", "饭店", "餐", "饭"), "餐饮", "其他"),

        // 交通
        KeywordRule(listOf("打车", "滴滴", "出租", "网约车", "的士", "花小猪", "顺风车"), "交通", "打车"),
        KeywordRule(listOf("公交", "地铁", "巴士", "乘车", "车票", "高铁", "火车", "动车", "单车", "哈啰", "骑行"), "交通", "公交地铁"),
        KeywordRule(listOf("加油", "油费", "中石化", "中石油", "汽油"), "交通", "加油"),
        KeywordRule(listOf("停车"), "交通", "停车"),
        KeywordRule(listOf("过路费", "高速", "etc", "通行费"), "交通", "过路费"),
        KeywordRule(listOf("洗车", "保养", "修车", "轮胎", "车辆维修"), "交通", "车辆保养"),
        KeywordRule(listOf("交通", "出行"), "交通", "其他"),

        // 通讯（放在娱乐“充值”之前，避免“话费充值”被归到游戏）
        KeywordRule(listOf("话费", "手机费", "充话费", "中国移动", "中国联通", "中国电信", "移动", "联通", "电信"), "通讯", "话费"),
        KeywordRule(listOf("宽带", "网费", "光纤"), "通讯", "宽带"),
        KeywordRule(listOf("流量"), "通讯", "流量包"),
        KeywordRule(listOf("通讯"), "通讯", "其他"),

        // 购物
        KeywordRule(listOf("买菜", "菜市场", "生鲜"), "餐饮", "买菜"),
        KeywordRule(listOf("日用品", "纸巾", "洗发水", "沐浴露", "牙膏", "洗衣液", "超市", "便利店", "沃尔玛", "永辉"), "购物", "生活日用品"),
        KeywordRule(listOf("衣服", "裤子", "鞋子", "外套", "t恤", "衬衫", "优衣库", "耐克", "阿迪", "鞋", "裙", "包包"), "购物", "服饰鞋包"),
        KeywordRule(listOf("手机", "电脑", "耳机", "键盘", "鼠标", "家电", "冰箱", "洗衣机", "空调", "充电器", "数码", "小米", "华为", "苹果", "显示器"), "购物", "数码家电"),
        KeywordRule(listOf("美妆", "护肤", "口红", "面膜", "化妆品", "洗面奶", "香水", "防晒"), "购物", "美妆护肤"),
        KeywordRule(listOf("家居", "家具", "床单", "被子", "收纳"), "购物", "家居"),
        KeywordRule(listOf("购物", "淘宝", "京东", "拼多多", "天猫", "抖音商城", "商场", "买东西"), "购物", "其他"),

        // 娱乐
        KeywordRule(listOf("电影", "演出", "演唱会", "话剧", "门票"), "娱乐", "电影演出"),
        KeywordRule(listOf("游戏", "steam", "点卡", "网吧"), "娱乐", "游戏"),
        KeywordRule(listOf("健身", "运动", "游泳", "瑜伽", "球馆", "羽毛球", "篮球"), "娱乐", "运动健身"),
        KeywordRule(listOf("会员", "订阅", "爱奇艺", "腾讯视频", "优酷", "网易云", "qq音乐", "icloud", "netflix", "spotify"), "娱乐", "会员订阅"),
        KeywordRule(listOf("旅游", "酒店", "民宿", "机票", "景点", "旅行"), "娱乐", "旅游"),
        KeywordRule(listOf("娱乐", "ktv", "唱歌", "充值"), "娱乐", "其他"),

        // 医疗
        KeywordRule(listOf("药店", "买药", "药品", "感冒药", "药"), "医疗", "药品"),
        KeywordRule(listOf("挂号", "门诊", "看病", "医院", "诊所", "牙科"), "医疗", "门诊"),
        KeywordRule(listOf("住院", "手术"), "医疗", "住院"),
        KeywordRule(listOf("体检"), "医疗", "体检"),
        KeywordRule(listOf("医疗"), "医疗", "其他"),

        // 教育
        KeywordRule(listOf("学费"), "教育", "学费"),
        KeywordRule(listOf("买书", "书籍", "图书", "教材", "书"), "教育", "书籍"),
        KeywordRule(listOf("培训", "课程", "网课", "补习", "辅导"), "教育", "培训课程"),
        KeywordRule(listOf("考试", "报名费", "考证", "四六级", "雅思", "托福"), "教育", "考试报名"),
        KeywordRule(listOf("教育"), "教育", "其他"),

        // 居住
        KeywordRule(listOf("房租", "租房", "租金"), "居住", "房租"),
        KeywordRule(listOf("房贷", "月供"), "居住", "房贷"),
        KeywordRule(listOf("水费", "电费", "燃气", "煤气", "天然气", "水电"), "居住", "水电燃气"),
        KeywordRule(listOf("物业"), "居住", "物业"),
        KeywordRule(listOf("装修", "维修", "修理", "保洁"), "居住", "装修维修"),
        KeywordRule(listOf("居住"), "居住", "其他"),

        // 投资（支出）
        KeywordRule(listOf("投资", "基金", "股票"), "投资", "股票基金"),

        // 其他
        KeywordRule(listOf("红包", "份子钱", "礼金", "送礼", "礼物", "随礼"), "其他", "人情往来"),
        KeywordRule(listOf("宠物", "猫粮", "狗粮", "猫砂"), "其他", "宠物"),
        KeywordRule(listOf("捐赠", "捐款", "公益", "慈善"), "其他", "公益捐赠")
    )

    fun classify(text: String, baseType: String, baseCategory: String, baseSubcategory: String): BillClassification {
        val haystack = text.lowercase(Locale.ROOT)
        if (haystack.isNotBlank()) {
            for (rule in rules) {
                if (rule.keywords.any { haystack.contains(it) }) {
                    val category = Categories.normalize(rule.category ?: baseCategory)
                    val subcategory = SubCategories.normalize(
                        category,
                        rule.subcategory ?: baseSubcategory
                    )
                    return BillClassification(
                        type = rule.type ?: baseType,
                        category = category,
                        subcategory = subcategory
                    )
                }
            }
        }
        val category = Categories.normalize(baseCategory)
        return BillClassification(
            type = if (baseType == "income") "income" else "expense",
            category = category,
            subcategory = SubCategories.normalize(category, baseSubcategory)
        )
    }
}
