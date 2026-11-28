package com.example.aiagent.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * 设计语言：暖纸底 + 墨黑字 + 单一赤陶强调色。
 * 参考 ChatGPT 的克制（无彩色干扰、AI 回答直排不套气泡）与 Claude 的纸感（暖白底、衬线式标题气质），
 * 并把强调色收窄到只用于「当前状态」——激活的知识库、发送按钮以外的少量点缀，避免 Material 默认蓝的廉价感。
 */

/* ----------------------------- 亮色 ----------------------------- */
val Paper = Color(0xFFF7F6F2) // 页面底色（暖白纸）
val Ink = Color(0xFF171613) // 主文字 / 主按钮底
val InkMuted = Color(0xFF5E5B54) // 次级文字
val InkFaint = Color(0xFF8C887F) // 三级文字 / 占位符
val SurfaceElevated = Color(0xFFFFFFFF) // 卡片、输入条
val SurfaceSoft = Color(0xFFEFEDE6) // 柔和填充（用户气泡、选中项）
val SurfaceTonal = Color(0xFFF2F0EA) // 分区底色
val Hairline = Color(0xFFE6E2D9) // 1dp 描边
val Accent = Color(0xFFC2603E) // 赤陶强调
val AccentSoft = Color(0xFFF7E8E1) // 强调浅底
val Danger = Color(0xFFB3261E) // 错误

/* ----------------------------- 暗色 ----------------------------- */
val Night = Color(0xFF0E0E0D) // 页面底色
val NightSurface = Color(0xFF171715) // 卡片、输入条
val NightSoft = Color(0xFF232320) // 柔和填充（用户气泡、选中项）
val NightTonal = Color(0xFF1D1D1A) // 分区底色
val NightInk = Color(0xFFF0EEE7) // 主文字
val NightInkMuted = Color(0xFFA9A59C) // 次级文字
val NightHairline = Color(0xFF2E2D29) // 描边
val NightAccent = Color(0xFFD97757) // 赤陶强调（暗色下提亮）
val NightAccentSoft = Color(0xFF3A2620) // 强调浅底
val NightDanger = Color(0xFFFFB4AB) // 暗色错误

/* -------------------- 兼容旧引用（值已并入新体系） -------------------- */
val BrandPrimary = Ink
val BrandOnPrimary = Color(0xFFFFFFFF)
val BrandPrimaryContainer = AccentSoft
val BrandOnPrimaryContainer = Color(0xFF3B1B10)
val BrandSecondary = InkMuted
val BrandOnSecondary = Color(0xFFFFFFFF)
val BrandSecondaryContainer = SurfaceSoft
val BrandOnSecondaryContainer = Ink
val BrandTertiary = Accent
val BrandOnTertiary = Color(0xFFFFFFFF)
val BrandError = Danger
val BrandOnError = Color(0xFFFFFFFF)
val SurfaceLight = Paper
val SurfaceVariantLight = SurfaceSoft
val BrandPrimaryDark = NightInk
val BrandOnPrimaryDark = Color(0xFF171613)
val SurfaceDark = Night
val SurfaceVariantDark = NightSoft
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)
val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)
