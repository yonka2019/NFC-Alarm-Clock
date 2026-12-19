package com.nfcalarmclock.wakey.ui.theme

import androidx.compose.ui.graphics.Color

// Wakey is dark only. The app is used in a dark bedroom, and a light flash at
// 2am is the one thing a sleep app must never do — so there is no light palette
// to fall back to, by design.

// Night field.
val NightBase = Color(0xFF0B0D17)
val NightSurface = Color(0xFF141829)
val NightSurfaceHigh = Color(0xFF1D2238)
val NightOutline = Color(0xFF2C3250)
val NightText = Color(0xFFE8EAF2)
val NightTextMuted = Color(0xFF8A90A8)
val NightIndigo = Color(0xFF7C8CF8)

// Sunrise accent — the warm side, used for wake moments and the BEST badge.
val Sunrise = Color(0xFFF5B942)
val OnSunrise = Color(0xFF241802)

// Quality dots. All clear WCAG AA against NightSurface.
val QualityIdeal = Color(0xFF5FD39A)
val QualityOk = Color(0xFFE3B341)
val QualityMinimum = Color(0xFFE0705E)
