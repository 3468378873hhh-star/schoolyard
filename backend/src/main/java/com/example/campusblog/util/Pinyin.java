package com.example.campusblog.util;

import java.util.HashMap;
import java.util.Map;

/**
 * 轻量拼音匹配（无拼音库）：内置常用字 -> 全拼映射（校园/学习/技术/生活等语境，
 * 500+ 字），由此派生拼音首字母串。支持：
 *  - 首字母串匹配：xy -> 校园、xx -> 学习、js -> 技术
 *  - 全拼片段匹配：xiao / xiaoy / xiaoyuan -> 校园
 * 多音字取最常用读音（如 行=xing、长=chang、乐=le）；表外汉字在拼音串中跳过
 * （不中断匹配，但该字不参与拼音检索）。英文/数字原样保留在拼音串中。
 */
public final class Pinyin {

    private static final Map<Character, String> TABLE = build();

    private Pinyin() {
    }

    /** 全拼串：校园生活 -> xiaoyuan shenghuo（无空格拼接）；英文原样小写保留 */
    public static String fullPinyin(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            String py = TABLE.get(c);
            if (py != null) {
                sb.append(py);
            } else if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append(Character.toLowerCase(c));
            }
            // 表外汉字与标点跳过
        }
        return sb.toString();
    }

    /** 首字母串：校园生活 -> xysh；zh/ch/sh 取首字母 z/c/s（通行约定） */
    public static String initials(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            String py = TABLE.get(c);
            if (py != null) {
                sb.append(py.charAt(0));
            } else if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.toString();
    }

    /**
     * 关键词是否为纯字母串（可尝试拼音匹配）。要求长度 >= 2，
     * 避免单字母误伤；含数字/中文的词走普通文本匹配。
     */
    public static boolean isPinyinQuery(String word) {
        if (word == null || word.length() < 2) {
            return false;
        }
        for (char c : word.toCharArray()) {
            if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 拼音匹配打分：首字母串包含关键词得 1.0，全拼串包含得 0.8，否则 0。
     * 调用方应先确认 isPinyinQuery(word)。
     */
    public static double matchScore(String word, String text) {
        if (word == null || text == null || text.isBlank()) {
            return 0;
        }
        String w = word.toLowerCase();
        if (initials(text).contains(w)) {
            return 1.0;
        }
        if (fullPinyin(text).contains(w)) {
            return 0.8;
        }
        return 0;
    }

    /** 内置字表大小（供自检/日志） */
    public static int tableSize() {
        return TABLE.size();
    }

    private static Map<Character, String> build() {
        // 每项为「汉字+全拼」，空格分隔；多音字取常用读音，ü 写 v（如 绿=lv）
        String data = ""
                // 校园
                + "校xiao 园yuan 学xue 习xi 生sheng 老lao 师shi 同tong 教jiao 室shi 课ke 程cheng 书shu 馆guan "
                + "宿su 舍she 食shi 堂tang 操cao 场chang 运yun 动dong 会hui 社she 团tuan 活huo 讲jiang 座zuo "
                + "考kao 试shi 成cheng 绩ji 毕bi 业ye 论lun 文wen 答da 辩bian 选xuan 修xiu 必bi 分fen 奖jiang "
                + "金jin 助zhu 贷dai 勤qin 工gong 俭jian 图tu 阅yue 读du 借jie 自zi 晚wan 晨chen 跑pao 军jun "
                + "训xun 典dian 礼li 新xin 迎ying 送song 班ban 级ji 院yuan 系xi 专zhuan 辅fu 导dao 员yuan "
                + "长chang 主zhu 任ren 科ke 研yan 实shi 验yan 楼lou 寝qin 卫wei 浴yu 澡zao 热re 水shui "
                + "快kuai 递di 站zhan 超chao 市shi 商shang 店dian 银yin 行xing 医yi 务wu 岗gang 亭ting 门men "
                // 学习
                + "知zhi 识shi 技ji 能neng 方fang 法fa 思si 维wei 逻luo 辑ji 记ji 忆yi 复fu 预yu 笔bi 错cuo "
                + "题ti 解jie 析xi 总zong 结jie 归gui 纳na 注zhu 效xiao 率lv 时shi 间jian 管guan 理li 目mu "
                + "标biao 计ji 划hua 坚jian 持chi 努nu 力li 进jin 步bu 提ti 升sheng 写xie 作zuo 听ting 说shuo "
                + "译yi 语yu 言yan 英ying 数shu 化hua 政zheng 史shi 地di 物wu 哲zhe 心xin 经jing 济ji 律lv "
                + "读du 背bei 诵song 练lian 刷shua 讲jiang 义yi 资zi 料liao 课ke 件jian 视shi 频pin 直zhi "
                + "播bo 回hui 放fang 倍bei 速su 字zi 幕mu 弹dan 评ping 论lun 问wen 答da 讨tao 论lun 交jiao "
                + "流liu 分fen 享xiang 心xin 得de 体ti 会hui 感gan 悟wu 启qi 发fa 收shou 获huo 成cheng 长chang "
                // 技术
                + "编bian 码ma 代dai 序xu 算suan 据ju 结jie 构gou 网wang 络luo 服fu 务wu 器qi 前qian 端duan "
                + "后hou 框kuang 架jia 开kai 发fa 测ce 部bu 署shu 维wei 安an 全quan 密mi 库ku 表biao 查cha "
                + "询xun 索suo 引yin 缓huan 存cun 队dui 列lie 线xian 并bing 异yi 步bu 接jie 口kou 协xie 议yi "
                + "请qing 求qiu 响xiang 应ying 状zhuang 态tai 误wu 日ri 志zhi 调diao 版ban 本ben 迭die 代dai "
                + "优you 化hua 性xing 模mo 块kuai 组zu 件jian 函han 变bian 量liang 常chang 类lei 对dui 象xiang "
                + "继ji 承cheng 多duo 封feng 装zhuang 抽chou 现xian 递di 排pai 序xu 遍bian 历li 树shu 链lian "
                + "栈zhan 堆dui 哈ha 希xi 符fu 串chuan 集ji 合he 映ying 射she 界jie 面mian 渲ran 染ran 路lu "
                + "由you 状zhuang 态tai 钩gou 子zi 命ming 周zhou 期qi 虚xu 拟ni 差cha 异yi 更geng 新xin 响xiang "
                + "应ying 式shi 绑bang 定ding 插cha 槽cao 指zhi 令ling 混hun 入ru 插cha 件jian 构gou 建jian "
                + "打da 包bao 压ya 缩suo 资zi 源yuan 静jing 态tai 动dong 态tai 渲ran 染ran 服fu 务wu 端duan "
                + "客ke 户hu 浏liu 览lan 兼jian 容rong 移yi 动dong 适shi 配pei 屏ping 幕mu 分fen 辨bian 像xiang "
                + "素su 样yang 式shi 布bu 局ju 弹dan 性xing 网wang 格ge 盒he 模mo 型xing 边bian 距ju 内nei "
                + "填tian 充chong 对dui 齐qi 垂chui 直zhi 水shui 平ping 居ju 中zhong 左zuo 右you 上shang 下xia "
                // 生活/情感
                + "吃chi 喝he 玩wan 乐le 旅lv 游you 美mei 食shi 影ying 音yin 戏xi 健jian 身shen 骑qi 登deng "
                + "山shan 海hai 边bian 城cheng 市shi 乡xiang 村cun 家jia 人ren 朋peng 友you 爱ai 情qing 亲qin "
                + "梦meng 想xiang 未wei 来lai 青qing 春chun 故gu 事shi 回hui 感gan 温wen 暖nuan 阳yang 光guang "
                + "风feng 雨yu 雪xue 花hua 草cao 叶ye 星xing 空kong 月yue 亮liang 太tai 云yun 朵duo 彩cai "
                + "虹hong 天tian 气qi 晴qing 阴yin 雾wu 霜shuang 露lu 冰bing 火huo 土tu 木mu 石shi 川chuan "
                + "河he 湖hu 洋yang 岛dao 桥qiao 街jie 道dao 巷xiang 房fang 屋wu 窗chuang 墙qiang 桌zhuo 椅yi "
                + "床chuang 灯deng 车che 船chuan 飞fei 机ji 铁tie 公gong 交jiao 电dian 脑nao 手shou 相xiang "
                + "耳er 键jian 盘pan 鼠shu 标biao 幕mu 池chi 充chong 信xin 号hao 流liu 量liang 话hua 费fei "
                + "外wai 卖mai 奶nai 茶cha 咖ka 啡fei 面mian 包bao 米mi 饭fan 菜cai 肉rou 鱼yu 虾xia 果guo "
                + "苹ping 香xiang 蕉jiao 西xi 瓜gua 葡pu 萄tao 莓mei 橙cheng 柠ning 檬meng 猫mao 狗gou 鸟niao "
                + "兔tu 熊xiong 猫mao 植zhi 物wu 绿lv 植zhi 盆pen 栽zai 浇jiao 晒shai 阳yang 台tai 飘piao 窗chuang "
                // 博客/社交
                + "博bo 客ke 章zhang 点dian 赞zan 收shou 藏cang 关guan 注zhu 粉fen 丝si 推tui 荐jian 门men "
                + "标biao 签qian 频pin 道dao 图tu 片pian 声sheng 录lu 制zhi 剪jian 辑ji 布bu 删shan 除chu "
                + "改gai 添tian 加jia 审shen 核he 员yuan 用yong 户hu 注zhu 册ce 登deng 录lu 退tui 出chu 账zhang "
                + "号hao 头tou 像xiang 昵ni 称cheng 简jian 介jie 设she 置zhi 通tong 知zhi 消xiao 息xi 私si "
                + "聊liao 天tian 群qun 组zu 互hu 热re 门men 榜bang 单dan 排pai 名ming 搜sou 索suo 历li 史shi "
                + "记ji 录lu 清qing 空kong 设she 置zhi 隐yin 私si 权quan 限xian 举ju 报bao 拉la 黑hei 屏ping "
                + "蔽bi 访fang 客ke 主zhu 页ye 动dong 态tai 广guang 场chang 发fa 现xian 推tui 荐jian 关guan 注zhu "
                // 求职/成长
                + "求qiu 职zhi 招zhao 聘pin 历li 面mian 实shi 习xi 作zuo 司si 岗gang 位wei 薪xin 资zi 福fu "
                + "利li 队dui 项xiang 目mu 验yan 证zheng 书shu 获huo 荣rong 誉yu 会hui 践jian 志zhi 愿yuan 者zhe "
                + "支zhi 调diao 研yan 表biao 专zhuan 竞jing 赛sai 比bi 挑tiao 战zhan 创chuang 新xin 业ye 奋fen "
                + "斗dou 年nian 代dai 希xi 望wang 明ming 路lu 远yuan 方fang 辰chen 诗shi 歌ge 唱chang 舞wu 蹈dao "
                + "画hua 绘hui 摄she 影ying 书shu 法fa 钢gang 琴qin 吉ji 他ta 尤you 克ke 里li 里li 滑hua 板ban "
                + "轮lun 滑hua 羽yu 毛mao 球qiu 乒ping 乓pang 篮lan 足zu 网wang 排pai 游you 泳yong 瑜yu 伽jia "
                + "冥ming 想xiang 呼hu 吸xi 放fang 松song 休xiu 息xi 睡shui 眠mian 早zao 起qi 熬ao 夜ye 咖ka "
                + "啡fei 续xu 命ming 秃tu 头tou 格ge 子zi 衫shan 程cheng 序xu 员yuan 产chan 品pin 设she 计ji "
                + "运yun 营ying 市shi 场chang 销xiao 售shou 客ke 服fu 财cai 务wu 人ren 事shi 行xing 政zheng "
                // 常用字
                + "是shi 有you 在zai 不bu 了le 的de 和he 与yu 或huo 也ye 都dou 就jiu 而er 及ji 等deng "
                + "之zhi 中zhong 为wei 对dui 把ba 被bei 让rang 给gei 从cong 到dao 向xiang 往wang 过guo 来lai "
                + "去qu 里li 外wai 前qian 后hou 左zuo 右you 大da 小xiao 多duo 少shao 好hao 坏huai 旧jiu 高gao "
                + "低di 短duan 快kuai 慢man 早zao 冷leng 忙mang 累lei 难nan 喜xi 欢huan 讨tao 厌yan 觉jue "
                + "得de 认ren 知zhi 道dao 明ming 白bai 记ji 住zhu 忘wang 想xiang 要yao 需xu 能neng 可ke 以yi "
                + "应ying 该gai 须xu 愿yuan 意yi 敢gan 怕pa 恨hen 笑xiao 哭ku 话hua 看kan 见jian 闻wen 摸mo "
                + "尝chang 这zhe 那na 哪na 谁shui 什shen 么me 怎zen 样yang 为wei 什shen 么me 因yin 为wei 所suo "
                + "以yi 但dan 是shi 如ru 果guo 虽sui 然ran 还hai 是shi 或huo 者zhe 并bing 且qie 不bu 仅jin "
                + "而er 且qie 既ji 又you 越yue 来lai 越yue 挺ting 怪guai 满man 够gou 极ji 其qi 相xiang 当dang "
                + "非fei 常chang 特te 别bie 超chao 级ji 十shi 分fen 太tai 很hen 真zhen 有you 点dian 稍shao "
                + "微wei 略lve 些xie 比bi 较jiao 更geng 最zui 尤you 其qi 格ge 外wai 无wu 比bi 绝jue 对dui "
                + "肯ken 定ding 一yi 定ding 必bi 须xu 应ying 当dang 需xu 要yao 打da 算suan 准zhun 备bei 开kai "
                + "始shi 结jie 束shu 继ji 续xu 停ting 止zhi 完wan 成cheng 做zuo 干gan 搞gao 弄nong 办ban 理li "
                + "处chu 解jie 决jue 问wen 题ti 答da 案an 方fang 法fa 办ban 法fa 主zhu 意yi 想xiang 法fa 看kan "
                + "法fa 观guan 点dian 角jiao 度du 层ceng 面mian 程cheng 度du 范fan 围wei 领ling 域yu 行xing 业ye "
                + "市shi 场chang 需xu 求qiu 供gong 给ji 价jia 格ge 质zhi 量liang 服fu 务wu 品pin 牌pai 口kou "
                + "碑bei 用yong 户hu 体ti 验yan 反fan 馈kui 建jian 议yi 意yi 见jian 投tou 诉su 表biao 扬yang "
                + "批pi 评ping 夸kua 奖jiang 鼓gu 励li 支zhi 持chi 帮bang 助zhu 协xie 助zhu 配pei 合he 团tuan "
                + "结jie 友you 爱ai 互hu 相xiang 尊zun 重zhong 理li 解jie 包bao 容rong 宽kuan 容rong 耐nai 心xin "
                + "细xi 心xin 认ren 真zhen 负fu 责ze 敬jing 业ye 诚cheng 信xin 友you 善shan 热re 情qing 开kai "
                + "朗lang 活huo 泼po 幽you 默mo 风feng 趣qu 可ke 爱ai 漂piao 亮liang 帅shuai 气qi 优you 雅ya "
                + "聪cong 明ming 机ji 灵ling 勤qin 奋fen 刻ke 苦ku 努nu 力li 拼pin 搏bo 进jin 取qu 向xiang 上shang "
                + "积ji 极ji 乐le 观guan 自zi 信xin 勇yong 敢gan 坚jian 强qiang 独du 立li 自zi 由you 平ping 等deng "
                + "公gong 正zheng 法fa 治zhi 爱ai 国guo 敬jing 业ye 诚cheng 信xin 友you 善shan 富fu 强qiang 民min "
                + "主zhu 文wen 明ming 和he 谐xie 自zi 由you 平ping 等deng 公gong 正zheng 法fa 治zhi 爱ai 国guo "
                // 补充高频字（分类/标题常用）
                + "术shu 娱yu 闲xian 入ru 战zhan 全quan 深shen 度du 智zhi 操cao 作zuo 统tong 四si 六liu "
                + "体ti 育yu 漫man 剧ju 综zong 艺yi 八ba 卦gua 势shi 康kang 养yang 减jian 肥fei 护hu 肤fu "
                + "穿chuan 搭da 尚shang 潮chao 码ma 汽qi 产chan 财cai 股gu 票piao 基ji 副fu 兼jian 保bao "
                + "国guo 留liu 雅ya 托tuo 驾jia 照zhao 普pu 通tong 互hu 联lian 厂chang 节jie 腾teng 讯xun "
                + "阿a 百bai 度du 京jing 东dong 拼pin 抖dou 红hong 微wei 信xin 乎hu 哔bi 哩li 营ying "
                + "野ye 餐can 春chun 秋qiu 夏xia 冬dong 季ji 节jie 假jia 期qi 周zhou 末mo 昼zhou 夜ye "
                + "晨chen 昏hun 晓xiao 暮mu 朝chao 夕xi 午wu 傍bang 晚wan 深shen 夜ye 黎li 明ming 黄huang "
                + "昏hun 落luo 日ri 余yu 晖hui 晚wan 霞xia 朝chao 阳yang 旭xu 日ri 东dong 升sheng 西xi "
                + "沉chen 南nan 北bei 中zhong 央yang 边bian 缘yuan 角jiao 落luo 尽jin 头tou 起qi 点dian "
                + "终zhong 点dian 路lu 口kou 十shi 字zi 路lu 口kou 红hong 绿lv 灯deng 斑ban 马ma 线xian "
                + "天tian 桥qiao 地di 下xia 通tong 道dao 隧sui 道dao 高gao 速su 公gong 路lu 铁tie 路lu "
                + "航hang 班ban 机ji 场chang 车che 站zhan 码ma 头tou 港gang 口kou 仓cang 库ku 物wu 流liu ";
        Map<Character, String> map = new HashMap<>();
        for (String item : data.trim().split("\\s+")) {
            if (item.length() >= 2) {
                map.put(item.charAt(0), item.substring(1));
            }
        }
        return map;
    }
}
