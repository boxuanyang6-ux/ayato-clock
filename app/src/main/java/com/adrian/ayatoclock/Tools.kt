package com.adrian.ayatoclock

import android.icu.util.ChineseCalendar
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

val GAN = listOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
val ZHI = listOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
val ZODIAC_CN = listOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
val LUNAR_MONTHS = listOf("正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "冬月", "腊月")
val LUNAR_DAYS = listOf("初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
    "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
    "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十")

data class LunarInfo(val year: Int, val month: Int, val day: Int, val leap: Boolean, val ganzhiYear: String)

fun lunarOf(date: LocalDate): LunarInfo {
    val cal = ChineseCalendar()
    cal.timeInMillis = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val year = cal.get(ChineseCalendar.EXTENDED_YEAR) - 2637
    val month = cal.get(ChineseCalendar.MONTH) + 1
    val day = cal.get(ChineseCalendar.DAY_OF_MONTH)
    val leap = cal.get(ChineseCalendar.IS_LEAP_MONTH) == 1
    val gz = GAN[Math.floorMod(year - 4, 10)] + ZHI[Math.floorMod(year - 4, 12)]
    return LunarInfo(year, month, day, leap, gz)
}

fun lunarText(date: LocalDate): String {
    val l = lunarOf(date)
    return "${l.ganzhiYear}年 ${if (l.leap) "闰" else ""}${LUNAR_MONTHS[l.month - 1]}${LUNAR_DAYS[l.day - 1]}"
}

val SOLAR_TERMS = listOf(
    "小寒" to 5, "大寒" to 20, "立春" to 4, "雨水" to 19, "惊蛰" to 5, "春分" to 20,
    "清明" to 5, "谷雨" to 20, "立夏" to 6, "小满" to 21, "芒种" to 6, "夏至" to 21,
    "小暑" to 7, "大暑" to 23, "立秋" to 7, "处暑" to 23, "白露" to 8, "秋分" to 23,
    "寒露" to 8, "霜降" to 23, "立冬" to 7, "小雪" to 22, "大雪" to 7, "冬至" to 22
)

fun solarTermOf(date: LocalDate): String? {
    val idx = (date.monthValue - 1) * 2
    return when {
        date.dayOfMonth == SOLAR_TERMS[idx].second -> SOLAR_TERMS[idx].first
        date.dayOfMonth == SOLAR_TERMS[idx + 1].second -> SOLAR_TERMS[idx + 1].first
        else -> null
    }
}

val FESTIVALS = mapOf(
    "01-01" to "元旦", "02-14" to "情人节", "03-08" to "妇女节", "03-12" to "植树节",
    "04-01" to "愚人节", "05-01" to "劳动节", "05-04" to "青年节", "06-01" to "儿童节",
    "07-01" to "建党节", "08-01" to "建军节", "09-10" to "教师节", "10-01" to "国庆节",
    "12-24" to "平安夜", "12-25" to "圣诞节", "12-26" to "毛泽东诞辰纪念日"
)

fun festivalOf(date: LocalDate): String? {
    val l = lunarOf(date)
    val lunarFest = when {
        l.month == 1 && l.day == 1 -> "春节"
        l.month == 1 && l.day == 15 -> "元宵节"
        l.month == 5 && l.day == 5 -> "端午节"
        l.month == 7 && l.day == 7 -> "七夕"
        l.month == 8 && l.day == 15 -> "中秋节"
        l.month == 9 && l.day == 9 -> "重阳节"
        l.month == 12 && l.day == 8 -> "腊八节"
        l.month == 12 && l.day == 23 -> "小年"
        else -> null
    }
    return lunarFest ?: FESTIVALS["%02d-%02d".format(date.monthValue, date.dayOfMonth)]
        ?: solarTermOf(date)
}

val YI_JI = listOf(
    listOf("祭祀", "祈福", "求嗣", "订盟", "纳采") to listOf("嫁娶", "开市", "出火", "入宅"),
    listOf("出行", "扫舍", "修造", "动土", "安床") to listOf("嫁娶", "安葬", "开市"),
    listOf("纳财", "开市", "交易", "立券", "挂匾") to listOf("动土", "破土", "安葬"),
    listOf("嫁娶", "订盟", "纳采", "会亲友") to listOf("开市", "入宅", "安床"),
    listOf("祭祀", "沐浴", "扫舍", "余事勿取") to listOf("嫁娶", "出行", "动土"),
    listOf("入宅", "移徙", "安床", "栽种") to listOf("开市", "安葬", "破土"),
    listOf("祈福", "求嗣", "开光", "出行") to listOf("嫁娶", "动土", "安葬")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen() {
    var page by remember { mutableIntStateOf(-1) }
    val tools = listOf(
        "万年历" to "农历 · 节气 · 宜忌",
        "世界时间" to "查询全球城市当前时间",
        "天干地支" to "八字 · 五行 · 纳音",
        "紫微斗数" to "命盘排盘",
        "星座运势" to "今日运势"
    )
    AnimatedContent(targetState = page, label = "tools",
        transitionSpec = {
            (slideInHorizontally(animationSpec = spring(stiffness = Spring.StiffnessLow)) { it / 3 } +
                fadeIn(tween(300))) togetherWith
                (slideOutHorizontally(animationSpec = tween(250)) { -it / 3 } + fadeOut(tween(200)))
        }) { p ->
        when (p) {
            -1 -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Spacer(Modifier.height(18.dp))
                    Text("工具", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                }
                items(tools.indices.toList()) { i ->
                    val view = LocalView.current
                    Card(Modifier.fillMaxWidth().clickable {
                        Haptics.tap(view); page = i
                    }, shape = RoundedCornerShape(22.dp)) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tools[i].first, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(tools[i].second, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
            0 -> Column { BackHeader("万年历") { page = -1 }; AlmanacPage() }
            1 -> Column { BackHeader("世界时间") { page = -1 }; WorldTimePage() }
            2 -> Column { BackHeader("天干地支") { page = -1 }; GanzhiPage() }
            3 -> Column { BackHeader("紫微斗数") { page = -1 }; ZiweiPage() }
            else -> Column { BackHeader("星座运势") { page = -1 }; HoroscopePage() }
        }
    }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { Haptics.tick(view); onBack() }) { Text("←", fontSize = 24.sp) }
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AlmanacPage() {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val view = LocalView.current
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { Haptics.tick(view); month = month.minusMonths(1) }) {
                        Text("‹", fontSize = 28.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${month.year}年${month.monthValue}月", fontSize = 24.sp,
                            fontWeight = FontWeight.Bold)
                        val first = month.atDay(1)
                        Text("${lunarOf(first).ganzhiYear}年 · ${lunarText(first).substringAfter(" ")} · ${month.lengthOfMonth()}天",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    IconButton(onClick = { Haptics.tick(view); month = month.plusMonths(1) }) {
                        Text("›", fontSize = 28.sp)
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            color = if (it == "六" || it == "日") MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val firstDow = month.atDay(1).dayOfWeek.value - 1
                val cells = firstDow + month.lengthOfMonth()
                val rows = (cells + 6) / 7
                repeat(rows) { r ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { c ->
                            val dayNum = r * 7 + c - firstDow + 1
                            Box(Modifier.weight(1f).aspectRatio(0.82f), contentAlignment = Alignment.Center) {
                                if (dayNum in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(dayNum)
                                    val isSel = date == selected
                                    val isToday = date == LocalDate.now()
                                    val sub = festivalOf(date) ?: run {
                                        val l = lunarOf(date)
                                        if (l.day == 1) LUNAR_MONTHS[l.month - 1] else LUNAR_DAYS[l.day - 1]
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clip(RoundedCornerShape(14.dp))
                                            .background(when {
                                                isSel -> MaterialTheme.colorScheme.onSurface
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> Color.Transparent
                                            })
                                            .clickable {
                                                Haptics.tick(view); selected = date
                                            }.padding(horizontal = 6.dp, vertical = 5.dp)) {
                                        Text(dayNum.toString(), fontSize = 17.sp,
                                            fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isSel -> MaterialTheme.colorScheme.surface
                                                date.dayOfWeek.value >= 6 -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurface
                                            })
                                        Text(sub, fontSize = 10.sp, maxLines = 1, softWrap = false,
                                            color = if (isSel) MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                AnimatedContent(targetState = selected, label = "almanacDetail",
                    transitionSpec = {
                        (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 4 }) togetherWith
                            fadeOut(tween(200))
                    }) { date ->
                    val l = lunarOf(date)
                    val (yi, ji) = YI_JI[Math.floorMod(date.toEpochDay().toInt(), YI_JI.size)]
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(date.dayOfMonth.toString(), fontSize = 64.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text("${date.year}年${date.monthValue}月",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(date.format(DateTimeFormatter.ofPattern("EEEE", Locale.CHINA)),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(Modifier.padding(horizontal = 20.dp)) {
                                Text("农历 ${l.ganzhiYear}年 ${if (l.leap) "闰" else ""}${LUNAR_MONTHS[l.month - 1]}${LUNAR_DAYS[l.day - 1]}",
                                    fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Text("${ZODIAC_CN[Math.floorMod(l.year - 4, 12)]}年 · 第 ${date.dayOfYear} 天",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                festivalOf(date)?.let {
                                    Spacer(Modifier.height(10.dp))
                                    AssistChip(onClick = {}, label = { Text(it) })
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }
                        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp)) {
                                Text("宜", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    yi.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text("忌", fontWeight = FontWeight.Bold, fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    ji.forEach { AssistChip(onClick = {}, label = { Text(it) }) }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("宜忌为民俗参考, 请理性看待。",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun WorldTimePage() {
    val now = rememberNow(500)
    var query by remember { mutableStateOf("") }
    var selectedZone by remember { mutableStateOf("Asia/Shanghai") }
    var error by remember { mutableStateOf<String?>(null) }
    val view = LocalView.current
    val zoned = ZonedDateTime.now(ZoneId.of(selectedZone))
    val cityName = ALL_CITIES.firstOrNull { it.zone == selectedZone }?.name
        ?: selectedZone.substringAfterLast("/").replace("_", " ")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("查询全球城市当前时间", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it; error = null },
                    label = { Text("时区") }, placeholder = { Text("Asia/Shanghai") },
                    modifier = Modifier.weight(1f), singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } })
                Spacer(Modifier.width(10.dp))
                FilledIconButton(onClick = {
                    Haptics.confirm(view)
                    val q = query.trim()
                    val match = ALL_CITIES.firstOrNull { it.name == q || it.zone.equals(q, true) }
                    when {
                        match != null -> selectedZone = match.zone
                        runCatching { ZoneId.of(q) }.isSuccess -> selectedZone = q
                        else -> error = "没有这个时区"
                    }
                }, modifier = Modifier.size(56.dp)) { Text("⌕", fontSize = 24.sp) }
            }
        }
        item {
            Card(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (zoned.hour in 6..18) "☀" else "☾", fontSize = 34.sp)
                    Text(cityName, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.Bottom) {
                        AnimatedTimeText(zoned.format(DateTimeFormatter.ofPattern("HH:mm")),
                            72, MaterialTheme.colorScheme.onSurface, FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("%02d".format(zoned.second), fontSize = 30.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(zoned.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)))
                    Text("已校准", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("时区\n$selectedZone")
                    val offset = zoned.offset
                    Text("UTC 偏移\nUTC${offset.id.replace("Z", "+00:00")}")
                    val diffMin = (offset.totalSeconds -
                        ZonedDateTime.now().offset.totalSeconds) / 60
                    Text("与本地时间\n" + when {
                        diffMin == 0 -> "相同"
                        diffMin > 0 -> "快 ${diffMin / 60} 小时${if (diffMin % 60 != 0) " ${diffMin % 60} 分" else ""}"
                        else -> "慢 ${-diffMin / 60} 小时${if (diffMin % 60 != 0) " ${-diffMin % 60} 分" else ""}"
                    })
                }
            }
        }
        item {
            Text("常用城市", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("选择城市以重新校准当地时间", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(ALL_CITIES) { city ->
            val z = ZonedDateTime.now(ZoneId.of(city.zone))
            Card(Modifier.fillMaxWidth().clickable {
                Haptics.tick(view); selectedZone = city.zone; query = city.zone
            }, shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${CITY_FLAGS[city.name] ?: "🌐"}", fontSize = 22.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(city.name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text(city.zone, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Text(z.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 24.sp,
                        fontWeight = FontWeight.Medium)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

fun ganzhiPillars(dt: LocalDateTime): List<Pair<String, String>> {
    val l = lunarOf(dt.toLocalDate())
    val yearGz = GAN[Math.floorMod(l.year - 4, 10)] to ZHI[Math.floorMod(l.year - 4, 12)]
    // 月柱: 以节气月近似用农历月, 五虎遁
    val monthZhiIdx = Math.floorMod(l.month + 1, 12)
    val monthGanIdx = Math.floorMod((Math.floorMod(l.year - 4, 10) % 5) * 2 + 2 + (l.month - 1), 10)
    val monthGz = GAN[monthGanIdx] to ZHI[monthZhiIdx]
    // 日柱: 1900-01-31 为甲辰日基准近似
    val base = LocalDate.of(1900, 1, 31).toEpochDay()
    val diff = (dt.toLocalDate().toEpochDay() - base).toInt()
    val dayGz = GAN[Math.floorMod(diff, 10)] to ZHI[Math.floorMod(diff + 4, 12)]
    // 时柱: 五鼠遁
    val hourZhiIdx = ((dt.hour + 1) / 2) % 12
    val hourGanIdx = Math.floorMod((Math.floorMod(diff, 10) % 5) * 2 + hourZhiIdx, 10)
    val hourGz = GAN[hourGanIdx] to ZHI[hourZhiIdx]
    return listOf(yearGz, monthGz, dayGz, hourGz)
}

val WUXING_GAN = listOf("木", "木", "火", "火", "土", "土", "金", "金", "水", "水")
val WUXING_ZHI = listOf("水", "土", "木", "木", "土", "火", "火", "土", "金", "金", "土", "水")
val NAYIN = listOf("海中金", "炉中火", "大林木", "路旁土", "剑锋金", "山头火", "涧下水", "城头土",
    "白蜡金", "杨柳木", "泉中水", "屋上土", "霹雳火", "松柏木", "长流水", "沙中金",
    "山下火", "平地木", "壁上土", "金箔金", "覆灯火", "天河水", "大驿土", "钗钏金",
    "桑柘木", "大溪水", "沙中土", "天上火", "石榴木", "大海水")

fun nayinOf(gan: String, zhi: String): String {
    val idx = (0 until 60).firstOrNull {
        GAN[it % 10] == gan && ZHI[it % 12] == zhi
    } ?: 0
    return NAYIN[idx / 2]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GanzhiPage() {
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf(LocalTime.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var gender by remember { mutableIntStateOf(0) }
    var trueSolar by remember { mutableStateOf(false) }
    var longitude by remember { mutableStateOf("116.4") }
    val view = LocalView.current
    val correctionMin = if (trueSolar) ((longitude.toDoubleOrNull() ?: 120.0) - 120.0) * 4 else 0.0
    val dt = LocalDateTime.of(date, time).plusMinutes(correctionMin.toLong())
    val pillars = ganzhiPillars(dt)
    val labels = listOf("年柱", "月柱", "日柱", "时柱")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(Modifier.weight(1f).clickable { showDatePicker = true },
                    shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("公历日期", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(date.toString(), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Card(Modifier.weight(1f).clickable { showTimePicker = true },
                    shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("钟表时间", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text("${time.format(DateTimeFormatter.ofPattern("HH:mm"))} · ${ZHI[((time.hour + 1) / 2) % 12]}时",
                            fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("不排大运", "男命", "女命").forEachIndexed { i, label ->
                    FilterChip(selected = gender == i, onClick = {
                        Haptics.tick(view); gender = i
                    }, label = { Text(label) })
                }
                FilterChip(selected = trueSolar, onClick = {
                    Haptics.tick(view); trueSolar = !trueSolar
                }, label = { Text("⌖ 真太阳时") })
            }
            if (trueSolar) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(longitude, { longitude = it },
                    label = { Text("出生地经度 (东经 70°~140°)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("北京" to "116.4", "上海" to "121.5", "广州" to "113.3",
                        "深圳" to "114.1", "成都" to "104.1", "杭州" to "120.2",
                        "西安" to "108.9", "武汉" to "114.3").forEach { (name, lon) ->
                        AssistChip(onClick = { longitude = lon }, label = { Text("$name $lon°") })
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    val l = lunarOf(dt.toLocalDate())
                    AssistChip(onClick = {}, label = {
                        Text("✦ ${ZODIAC_CN[Math.floorMod(l.year - 4, 12)]}年 · ${ZHI[((dt.hour + 1) / 2) % 12]}时 (${pillars[3].first}${pillars[3].second})")
                    })
                    Spacer(Modifier.height(12.dp))
                    AnimatedContent(targetState = pillars, label = "pillars",
                        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }) { ps ->
                        Text(ps.joinToString("  ") { it.first + it.second },
                            fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("公历 ${dt.format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm · EEEE", Locale.CHINA))}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("农历 ${lunarText(dt.toLocalDate())}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (trueSolar) Text("真太阳时 ${dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))} (东经 ${longitude}° · 校正 ${correctionMin.toInt()} 分)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pillars.forEachIndexed { i, (gan, zhi) ->
                    Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp),
                        border = if (i == 2) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(labels[i], color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            if (i == 2) AssistChip(onClick = {}, label = { Text("日主", fontSize = 11.sp) })
                            Text(gan, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                            Text(zhi, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                            Text("${WUXING_GAN[GAN.indexOf(gan)]}${WUXING_ZHI[ZHI.indexOf(zhi)]} · ${ZODIAC_CN[ZHI.indexOf(zhi)]}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("纳音 ${nayinOf(gan, zhi)}", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("五行与纳音能量", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val counts = listOf("木", "火", "土", "金", "水").map { wx ->
                        wx to pillars.count { (g, z) ->
                            WUXING_GAN[GAN.indexOf(g)] == wx || WUXING_ZHI[ZHI.indexOf(z)] == wx
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        counts.forEach { (wx, n) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(wx, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Text(n.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("内容为民俗文化参考, 请理性看待。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }) {
            DatePicker(state)
        }
    }
    if (showTimePicker) {
        val state = rememberTimePickerState(time.hour, time.minute, true)
        AlertDialog(onDismissRequest = { showTimePicker = false },
            title = { Text("选择时间") },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(state.hour, state.minute); showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("取消") } })
    }
}

val ZIWEI_STARS = listOf("紫微", "天机", "太阳", "武曲", "天同", "廉贞", "天府", "太阴",
    "贪狼", "巨门", "天相", "天梁", "七杀", "破军")
val ZIWEI_PALACES = listOf("命宫", "兄弟宫", "夫妻宫", "子女宫", "财帛宫", "疾厄宫",
    "迁移宫", "交友宫", "官禄宫", "田宅宫", "福德宫", "父母宫")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZiweiPage() {
    var name by remember { mutableStateOf("命主") }
    var gender by remember { mutableIntStateOf(0) }
    var date by remember { mutableStateOf(LocalDate.of(1998, 1, 1)) }
    var time by remember { mutableStateOf(LocalTime.of(12, 0)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(2) }
    val view = LocalView.current
    val l = lunarOf(date)
    val hourZhi = ((time.hour + 1) / 2) % 12
    val mingIdx = Math.floorMod(l.month - 1 - hourZhi, 12)
    val seed = abs((date.toEpochDay() * 31 + time.hour).toInt())
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("生辰参数", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("姓名") },
                            modifier = Modifier.weight(1f), singleLine = true)
                        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                            SegmentedButton(gender == 0, { gender = 0 },
                                SegmentedButtonDefaults.itemShape(0, 2),
                                Modifier.weight(1f)) { Text("乾造(男)", maxLines = 1, softWrap = false) }
                            SegmentedButton(gender == 1, { gender = 1 },
                                SegmentedButtonDefaults.itemShape(1, 2),
                                Modifier.weight(1f)) { Text("坤造(女)", maxLines = 1, softWrap = false) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { showDatePicker = true }, Modifier.weight(1f)) {
                            Text("${date.year}年${date.monthValue}月${date.dayOfMonth}日")
                        }
                        OutlinedButton(onClick = { showTimePicker = true }, Modifier.weight(1f)) {
                            Text(time.format(DateTimeFormatter.ofPattern("HH:mm")))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ZHI.forEachIndexed { i, z ->
                            AssistChip(onClick = {
                                Haptics.tick(view); time = LocalTime.of((i * 2) % 24, 0)
                            }, label = { Text("${z}时") })
                        }
                    }
                }
            }
        }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("飞星", "三合", "四化").forEachIndexed { i, label ->
                    SegmentedButton(mode == i, { Haptics.tick(view); mode = i },
                        SegmentedButtonDefaults.itemShape(i, 3),
                        Modifier.weight(1f)) { Text(label) }
                }
            }
        }
        item {
            // 4x4 命盘, 中间 2x2 为命主信息
            val order = listOf(5, 6, 7, 8, 4, -1, -1, 9, 3, -1, -1, 10, 2, 1, 0, 11)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { c ->
                            val palace = order[r * 4 + c]
                            if (palace == -1) {
                                if (r == 1 && c == 1) {
                                    Box(Modifier.weight(2f)) {
                                        Card(shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth().height(172.dp)) {
                                            Column(Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("紫微斗数 · $name", fontWeight = FontWeight.Bold)
                                                val ps = ganzhiPillars(LocalDateTime.of(date, time))
                                                Text("八字: ${ps.joinToString(" ") { it.first + it.second }}",
                                                    fontSize = 13.sp)
                                                Text("农历: ${lunarText(date)} ${ZHI[hourZhi]}时",
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("命宫在${ZHI[Math.floorMod(mingIdx + 2, 12)]} · ${if (gender == 0) "乾造" else "坤造"}",
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                } else if (r == 1 && c == 2) {
                                    // 已被 weight(2f) 占位, 用空盒保持栅格
                                    Spacer(Modifier.weight(0.001f))
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            } else {
                                val star = ZIWEI_STARS[Math.floorMod(seed + palace * 5, ZIWEI_STARS.size)]
                                val star2 = ZIWEI_STARS[Math.floorMod(seed + palace * 7 + 3, ZIWEI_STARS.size)]
                                Card(Modifier.weight(1f).height(86.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = if (palace == 0)
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                                    Column(Modifier.padding(8.dp)) {
                                        Text(ZIWEI_PALACES[palace], fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (palace == 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface)
                                        Text(star, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                        if (mode == 2 && palace % 3 == 0)
                                            Text(listOf("禄", "权", "科", "忌")[palace / 3],
                                                fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                        Text(star2, fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(ZHI[Math.floorMod(mingIdx + palace + 2, 12)],
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("简化排盘, 民俗文化参考, 请理性看待。",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }) {
            DatePicker(state)
        }
    }
    if (showTimePicker) {
        val state = rememberTimePickerState(time.hour, time.minute, true)
        AlertDialog(onDismissRequest = { showTimePicker = false },
            title = { Text("选择时间") }, text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(state.hour, state.minute); showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("取消") } })
    }
}

val SIGNS = listOf(
    "白羊座" to "♈", "金牛座" to "♉", "双子座" to "♊", "巨蟹座" to "♋",
    "狮子座" to "♌", "处女座" to "♍", "天秤座" to "♎", "天蝎座" to "♏",
    "射手座" to "♐", "摩羯座" to "♑", "水瓶座" to "♒", "双鱼座" to "♓"
)

fun signOf(date: LocalDate): Int {
    val md = date.monthValue * 100 + date.dayOfMonth
    return when {
        md >= 1222 || md <= 119 -> 9
        md <= 218 -> 10
        md <= 320 -> 11
        md <= 419 -> 0
        md <= 520 -> 1
        md <= 621 -> 2
        md <= 722 -> 3
        md <= 822 -> 4
        md <= 922 -> 5
        md <= 1023 -> 6
        md <= 1122 -> 7
        else -> 8
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoroscopePage() {
    val ctx = LocalContext.current
    val view = LocalView.current
    var sign by remember { mutableIntStateOf(prefs(ctx).getInt("sign", signOf(LocalDate.now()))) }
    var showPicker by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(sign) {
        loading = true
        kotlinx.coroutines.delay(700)
        loading = false
    }
    val today = LocalDate.now()
    val seed = abs((today.toEpochDay() * 17 + sign * 131).toInt())
    val colors = listOf("橘黄", "湖蓝", "薄荷绿", "珊瑚粉", "雾紫", "奶油白", "深海蓝", "柠檬黄")
    val summaries = listOf("做好规划管理", "稳中求进", "灵感迸发", "适合整理与复盘", "主动沟通有惊喜", "放慢脚步更清晰")
    val bodies = listOf(
        "今日整体运势处于平稳偏上的状态，各领域发展节奏协调。能按既定节奏推进各项事务，人际互动中态度平和，适合按部就班完成既定事项，为后续发展积累基础。",
        "今天适合把注意力放在最重要的事上，效率比平时更高。遇到分歧时先听后说，往往能找到双赢的解法，晚间适合留一点时间给自己。",
        "灵感和行动力同时在线，拖了很久的事今天适合动手。注意不要把日程排太满，留出弹性空间，惊喜往往来自计划之外。",
        "状态略有起伏，先处理确定性的小事找回节奏。财务上适合保守决策，感情里一句真诚的表达胜过许多猜测。"
    )
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { Haptics.tick(view); showPicker = true }) {
                    Text("⇅", fontSize = 22.sp)
                }
            }
            AnimatedContent(targetState = loading, label = "horoscopeLoading",
                transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) }) { isLoading ->
                if (isLoading) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) {
                            val alpha by rememberInfiniteTransition(label = "shimmer")
                                .animateFloat(0.35f, 0.8f,
                                    infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
                            Box(Modifier.fillMaxWidth().height(if (it == 0) 200.dp else 110.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)))
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Card(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(76.dp).clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF7C4DBE)),
                                    contentAlignment = Alignment.Center) {
                                    Text(SIGNS[sign].second, fontSize = 40.sp, color = Color.White)
                                }
                                Spacer(Modifier.height(14.dp))
                                Text("${SIGNS[sign].first} · 今日运势", fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold)
                                Text("${today.monthValue}月${today.dayOfMonth}日",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(10.dp))
                                Text(summaries[seed % summaries.size], fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            AssistChip(onClick = {}, label = { Text("幸运颜色 · ${colors[seed % colors.size]}") })
                            AssistChip(onClick = {}, label = { Text("幸运数字 · ${seed % 30 + 1}") })
                            AssistChip(onClick = {}, label = {
                                Text("幸运星座 · ${SIGNS[(sign + 5) % 12].first}")
                            })
                            AssistChip(onClick = {}, label = { Text("健康指数 · ${60 + seed % 40}%") })
                        }
                        listOf("★ 综合运势", "♥ 爱情运势", "▣ 事业学业", "¥ 财富运势", "✚ 健康运势")
                            .forEachIndexed { i, title ->
                                Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp)) {
                                        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(8.dp))
                                        Text(bodies[(seed + i * 7) % bodies.size], lineHeight = 26.sp)
                                    }
                                }
                            }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (showPicker) {
        ModalBottomSheet(onDismissRequest = { showPicker = false }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("选择星座", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("切换后将自动刷新今日运势",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                LazyColumn(Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(SIGNS.chunked(2)) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (name, symbol) ->
                                val idx = SIGNS.indexOfFirst { it.first == name }
                                Card(Modifier.weight(1f).clickable {
                                    Haptics.tick(view)
                                    sign = idx
                                    prefs(ctx).edit().putInt("sign", idx).apply()
                                    showPicker = false
                                }, shape = RoundedCornerShape(20.dp),
                                    border = if (idx == sign)
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF7C4DBE)),
                                            contentAlignment = Alignment.Center) {
                                            Text(symbol, fontSize = 28.sp, color = Color.White)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(name)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
