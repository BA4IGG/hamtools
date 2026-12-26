package com.ham.tools.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ham.tools.R
import com.ham.tools.data.onboarding.LANGUAGE_FOLLOW_SYSTEM
import com.ham.tools.data.onboarding.ONBOARDING_LANGUAGES
import com.ham.tools.data.onboarding.isFollowSystemLanguage

/**
 * 首次引导与设置页共用的语言选项列表。
 *
 * 首项「跟随系统」会清空应用级语言覆盖，界面随系统首选语言实时切换；
 * 其余 17 种语言覆盖全球持证业余无线电爱好者前 20 名国家/地区的主要用语。
 * 每个选项右侧展示对应国家/地区的旗帜（英语与跟随系统用地球标识）。
 */
@Composable
fun LanguageOptionList(
    selectedCode: String,
    detectedLanguageName: String,
    onSelect: (String) -> Unit,
    largeCards: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (largeCards) 12.dp else 8.dp)
    ) {
        LanguageOptionCard(
            title = stringResource(R.string.language_follow_system),
            subtitle = stringResource(R.string.language_follow_system_current, detectedLanguageName),
            flagPainter = null,
            selected = isFollowSystemLanguage(selectedCode),
            onClick = { onSelect(LANGUAGE_FOLLOW_SYSTEM) },
            largeCards = largeCards
        )
        ONBOARDING_LANGUAGES.forEach { language ->
            LanguageOptionCard(
                title = language.displayName,
                subtitle = language.subtitle,
                flagPainter = painterResource(languageFlagRes(language.code)),
                selected = language.code == selectedCode,
                onClick = { onSelect(language.code) },
                largeCards = largeCards
            )
        }
    }
}

/** 语言代码到国家/地区旗帜矢量资源的映射。 */
internal fun languageFlagRes(code: String): Int = when (code) {
    "zh_cn" -> R.drawable.flag_cn
    "zh_hk" -> R.drawable.flag_hk
    "zh_tw" -> R.drawable.flag_tw
    "en" -> R.drawable.flag_global
    "ja" -> R.drawable.flag_jp
    "pt_br" -> R.drawable.flag_br
    "de" -> R.drawable.flag_de
    "th" -> R.drawable.flag_th
    "id" -> R.drawable.flag_id
    "it" -> R.drawable.flag_it
    "ru" -> R.drawable.flag_ru
    "tr" -> R.drawable.flag_tr
    "es" -> R.drawable.flag_es
    "ko" -> R.drawable.flag_kr
    "hi" -> R.drawable.flag_in
    "pl" -> R.drawable.flag_pl
    "fr" -> R.drawable.flag_fr
    else -> R.drawable.flag_global
}

@Composable
private fun LanguageOptionCard(
    title: String,
    subtitle: String,
    flagPainter: Painter?,
    selected: Boolean,
    onClick: () -> Unit,
    largeCards: Boolean
) {
    Surface(
        onClick = onClick,
        shape = if (largeCards) MaterialTheme.shapes.large else RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (selected && largeCards) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (largeCards) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (largeCards) {
                RadioButton(selected = selected, onClick = onClick)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (largeCards) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = if (selected && !largeCards) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = subtitle,
                    style = if (largeCards) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = if (selected && !largeCards) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (selected && !largeCards) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (flagPainter != null) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(4.dp)
                        )
                ) {
                    Image(
                        painter = flagPainter,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds
                    )
                }
            } else {
                // 「跟随系统」不是某个国家或地区，用地球/语言图标代替旗帜
                Box(
                    modifier = Modifier.size(width = 36.dp, height = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
