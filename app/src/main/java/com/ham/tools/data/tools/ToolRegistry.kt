package com.ham.tools.data.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LeakAdd
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WbSunny
import com.ham.tools.R
import com.ham.tools.model.ToolCategory
import com.ham.tools.model.ToolMeta

/**
 * 全量工具清单。新增工具时只需在此登记，
 * 首页宫格与导航路由会自动带上它们。
 */
object ToolRegistry {

    val tools: List<ToolMeta> = listOf(
        ToolMeta(
            id = ToolIds.WAVELENGTH,
            name = "频率波长",
            description = "频率与波长互算，含频段归属提示",
            nameRes = R.string.tool_name_wavelength,
            descriptionRes = R.string.tool_desc_wavelength,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.Straighten
        ),
        ToolMeta(
            id = ToolIds.ANTENNA_LENGTH,
            name = "天线长度",
            description = "偶极子、倒 V、垂直天线振子长度",
            nameRes = R.string.tool_name_antenna_length,
            descriptionRes = R.string.tool_desc_antenna_length,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.Cable
        ),
        ToolMeta(
            id = ToolIds.VSWR,
            name = "驻波比回损",
            description = "VSWR、回波损耗、反射系数互算",
            nameRes = R.string.tool_name_vswr,
            descriptionRes = R.string.tool_desc_vswr,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.Speed
        ),
        ToolMeta(
            id = ToolIds.FEEDLINE_LOSS,
            name = "馈线损耗",
            description = "按线型与长度估算线缆衰减",
            nameRes = R.string.tool_name_feedline_loss,
            descriptionRes = R.string.tool_desc_feedline_loss,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.Timeline
        ),
        ToolMeta(
            id = ToolIds.LINK_BUDGET,
            name = "链路预算",
            description = "弗里斯传输方程与接收电平",
            nameRes = R.string.tool_name_link_budget,
            descriptionRes = R.string.tool_desc_link_budget,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.LeakAdd
        ),
        ToolMeta(
            id = ToolIds.APRS_PASSCODE,
            name = "APRS 验证码",
            description = "按呼号计算 APRS-IS 登录验证码",
            nameRes = R.string.tool_name_aprs_passcode,
            descriptionRes = R.string.tool_desc_aprs_passcode,
            category = ToolCategory.CALCULATOR,
            implemented = true,
            icon = Icons.Filled.Key
        ),

        ToolMeta(
            id = ToolIds.BAND_PLAN,
            name = "业余频段划分",
            description = "中国与 IARU 各区频段划分表",
            nameRes = R.string.tool_name_band_plan,
            descriptionRes = R.string.tool_desc_band_plan,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.Filled.ViewWeek
        ),
        ToolMeta(
            id = ToolIds.CALLSIGN_PREFIX,
            name = "呼号前缀",
            description = "国家和地区呼号前缀检索",
            nameRes = R.string.tool_name_callsign_prefix,
            descriptionRes = R.string.tool_desc_callsign_prefix,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.Filled.TravelExplore
        ),
        ToolMeta(
            id = ToolIds.QCODE,
            name = "Q 简语",
            description = "常用 Q 简语与字母解释法",
            nameRes = R.string.tool_name_qcode,
            descriptionRes = R.string.tool_desc_qcode,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.AutoMirrored.Filled.Chat
        ),
        ToolMeta(
            id = ToolIds.MORSE_CODE,
            name = "摩尔斯对照",
            description = "字符与电码对照表，可发声",
            nameRes = R.string.tool_name_morse_code,
            descriptionRes = R.string.tool_desc_morse_code,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.Filled.GraphicEq
        ),
        ToolMeta(
            id = ToolIds.SAT_REPEATER,
            name = "卫星与中继",
            description = "业余卫星与常用中继名录",
            nameRes = R.string.tool_name_sat_repeater,
            descriptionRes = R.string.tool_desc_sat_repeater,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.Filled.SatelliteAlt
        ),
        ToolMeta(
            id = ToolIds.DMR_ID,
            name = "DMR ID 查询",
            description = "按 7 位 ID 或呼号查询 RadioID.net 登记资料",
            nameRes = R.string.tool_name_dmr_id,
            descriptionRes = R.string.tool_desc_dmr_id,
            category = ToolCategory.REFERENCE,
            implemented = true,
            icon = Icons.Filled.Contacts
        ),

        ToolMeta(
            id = ToolIds.CW_KEYER,
            name = "CW 电键",
            description = "触屏电键发射 CW，可调速度",
            nameRes = R.string.tool_name_cw_keyer,
            descriptionRes = R.string.tool_desc_cw_keyer,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.PlayArrow
        ),
        ToolMeta(
            id = ToolIds.CW_TRAINER,
            name = "CW 听抄训练",
            description = "科赫法与随机码听抄练习",
            nameRes = R.string.tool_name_cw_trainer,
            descriptionRes = R.string.tool_desc_cw_trainer,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.Headphones
        ),
        ToolMeta(
            id = ToolIds.DTMF,
            name = "DTMF",
            description = "双音多频生成与解码",
            nameRes = R.string.tool_name_dtmf,
            descriptionRes = R.string.tool_desc_dtmf,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.Dialpad
        ),
        ToolMeta(
            id = ToolIds.TONE_GENERATOR,
            name = "音调发生器",
            description = "单音与扫频信号输出",
            nameRes = R.string.tool_name_tone_generator,
            descriptionRes = R.string.tool_desc_tone_generator,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.MusicNote
        ),
        ToolMeta(
            id = ToolIds.SSTV,
            name = "SSTV 编解码",
            description = "图像与慢扫描电视基带音频互转，需麦克风解码",
            nameRes = R.string.tool_name_sstv,
            descriptionRes = R.string.tool_desc_sstv,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.Image
        ),
        ToolMeta(
            id = ToolIds.FT8,
            name = "FT8 编解码",
            description = "FT8 消息生成、播放与轻量化解码，需麦克风解码",
            nameRes = R.string.tool_name_ft8,
            descriptionRes = R.string.tool_desc_ft8,
            category = ToolCategory.AUDIO,
            implemented = true,
            icon = Icons.Filled.Waves
        ),

        ToolMeta(
            id = ToolIds.PROPAGATION,
            name = "传播指数",
            description = "太阳通量、K/A 指数与传播预测",
            nameRes = R.string.tool_name_propagation,
            descriptionRes = R.string.tool_desc_propagation,
            category = ToolCategory.NETWORK,
            implemented = true,
            icon = Icons.Filled.WbSunny
        ),
        ToolMeta(
            id = ToolIds.DX_CLUSTER,
            name = "DX 集群",
            description = "实时通联 spots 与台站查询",
            nameRes = R.string.tool_name_dx_cluster,
            descriptionRes = R.string.tool_desc_dx_cluster,
            category = ToolCategory.NETWORK,
            implemented = true,
            icon = Icons.Filled.Public
        ),
        ToolMeta(
            id = ToolIds.GRID_SQUARE,
            name = "网格与方位",
            description = "梅登海德网格与大圆距离方位",
            nameRes = R.string.tool_name_grid_square,
            descriptionRes = R.string.tool_desc_grid_square,
            category = ToolCategory.NETWORK,
            implemented = true,
            icon = Icons.Filled.Explore
        ),
        ToolMeta(
            id = ToolIds.CALLSIGN_LOOKUP,
            name = "呼号查询",
            description = "离线前缀表解析归属、后缀与中国分区",
            nameRes = R.string.tool_name_callsign_lookup,
            descriptionRes = R.string.tool_desc_callsign_lookup,
            category = ToolCategory.NETWORK,
            implemented = true,
            icon = Icons.Filled.Badge
        ),

        ToolMeta(
            id = ToolIds.LOG_BOOK,
            name = "通联日志",
            description = "记录 QSO，ADIF / CSV 导入导出与波段统计，登录后云同步",
            nameRes = R.string.tool_name_log_book,
            descriptionRes = R.string.tool_desc_log_book,
            category = ToolCategory.LOG,
            implemented = true,
            icon = Icons.AutoMirrored.Filled.MenuBook
        )
    )

    val categories: List<ToolCategory> = ToolCategory.entries

    fun toolsOf(category: ToolCategory): List<ToolMeta> = tools.filter { it.category == category }

    fun find(toolId: String?): ToolMeta? = tools.firstOrNull { it.id == toolId }
}

/** 工具 id 常量，路由统一从这里取，避免拼写不一致。 */
object ToolIds {
    const val WAVELENGTH = "wavelength"
    const val ANTENNA_LENGTH = "antenna_length"
    const val VSWR = "vswr"
    const val FEEDLINE_LOSS = "feedline_loss"
    const val LINK_BUDGET = "link_budget"
    const val APRS_PASSCODE = "aprs_passcode"

    const val BAND_PLAN = "band_plan"
    const val CALLSIGN_PREFIX = "callsign_prefix"
    const val QCODE = "qcode"
    const val MORSE_CODE = "morse_code"
    const val SAT_REPEATER = "sat_repeater"
    const val DMR_ID = "dmr_id"

    const val CW_KEYER = "cw_keyer"
    const val CW_TRAINER = "cw_trainer"
    const val DTMF = "dtmf"
    const val TONE_GENERATOR = "tone_generator"
    const val SSTV = "sstv"
    const val FT8 = "ft8"
    const val PROPAGATION = "propagation"
    const val DX_CLUSTER = "dx_cluster"
    const val GRID_SQUARE = "grid_square"
    const val CALLSIGN_LOOKUP = "callsign_lookup"
    const val LOG_BOOK = "log_book"
}
