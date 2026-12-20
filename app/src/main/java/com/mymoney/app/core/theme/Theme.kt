package com.mymoney.app.core.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class MyMoneyColors(
    val isDark: Boolean,
    val primaryBg: Color,
    val secondaryBg: Color,
    val cardBg: Color,
    val elevatedCardBg: Color,
    val primaryAccent: Color,
    val incomeGreen: Color,
    val incomeChipBg: Color,
    val incomeChipText: Color,
    val expenseRed: Color,
    val expenseChipBg: Color,
    val expenseChipText: Color,
    val warningAmber: Color,
    val warningBg: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val divider: Color
)

val LocalMyMoneyColors = staticCompositionLocalOf {
    MyMoneyColors(
        isDark = true,
        primaryBg = DarkPrimaryBg,
        secondaryBg = DarkSecondaryBg,
        cardBg = DarkCardBg,
        elevatedCardBg = DarkElevatedCardBg,
        primaryAccent = PrimaryBlue,
        incomeGreen = IncomeGreen,
        incomeChipBg = IncomeGreenDarkBg,
        incomeChipText = IncomeGreen,
        expenseRed = ExpenseRed,
        expenseChipBg = ExpenseRedDarkBg,
        expenseChipText = ExpenseRed,
        warningAmber = WarningAmber,
        warningBg = WarningAmberDarkBg,
        primaryText = DarkPrimaryText,
        secondaryText = DarkSecondaryText,
        divider = DarkDivider
    )
}

@Composable
fun MyMoneyTheme(
    darkTheme: Boolean = true,
    accentColorLong: Long = 0xFF2866D9L,
    content: @Composable () -> Unit
) {
    val accent = Color(accentColorLong)
    val customColors = if (darkTheme) {
        MyMoneyColors(
            isDark = true,
            primaryBg = DarkPrimaryBg,
            secondaryBg = DarkSecondaryBg,
            cardBg = DarkCardBg,
            elevatedCardBg = DarkElevatedCardBg,
            primaryAccent = accent,
            incomeGreen = IncomeGreen,
            incomeChipBg = IncomeGreenDarkBg,
            incomeChipText = IncomeGreen,
            expenseRed = ExpenseRed,
            expenseChipBg = ExpenseRedDarkBg,
            expenseChipText = ExpenseRed,
            warningAmber = WarningAmber,
            warningBg = WarningAmberDarkBg,
            primaryText = DarkPrimaryText,
            secondaryText = DarkSecondaryText,
            divider = DarkDivider
        )
    } else {
        MyMoneyColors(
            isDark = false,
            primaryBg = LightPrimaryBg,
            secondaryBg = LightSecondaryBg,
            cardBg = LightCardBg,
            elevatedCardBg = LightElevatedCardBg,
            primaryAccent = accent,
            incomeGreen = IncomeGreenDarkText,
            incomeChipBg = IncomeGreenLightBg,
            incomeChipText = IncomeGreenDarkText,
            expenseRed = ExpenseRedDarkText,
            expenseChipBg = ExpenseRedLightBg,
            expenseChipText = ExpenseRedDarkText,
            warningAmber = Color(0xFFD97706),
            warningBg = Color(0xFFFEF3C7),
            primaryText = LightPrimaryText,
            secondaryText = LightSecondaryText,
            divider = LightDivider
        )
    }

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = IncomeGreen,
            onSecondary = DarkPrimaryBg,
            tertiary = ExpenseRed,
            background = DarkPrimaryBg,
            onBackground = DarkPrimaryText,
            surface = DarkSecondaryBg,
            onSurface = DarkPrimaryText,
            surfaceVariant = DarkCardBg,
            onSurfaceVariant = DarkSecondaryText,
            outline = DarkDivider,
            error = ExpenseRed
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = IncomeGreenDarkText,
            onSecondary = Color.White,
            tertiary = ExpenseRedDarkText,
            background = LightPrimaryBg,
            onBackground = LightPrimaryText,
            surface = LightSecondaryBg,
            onSurface = LightPrimaryText,
            surfaceVariant = LightCardBg,
            onSurfaceVariant = LightSecondaryText,
            outline = LightDivider,
            error = ExpenseRedDarkText
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalMyMoneyColors provides customColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = MyMoneyTypography,
            content = content
        )
    }
}
