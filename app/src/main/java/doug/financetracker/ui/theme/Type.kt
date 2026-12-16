package doug.financetracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import doug.financetracker.R

@OptIn(ExperimentalTextApi::class)
private val dmSans = FontFamily(listOf(400, 500, 600, 700).map { weight ->
    Font(R.font.dm_sans, weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
})

private fun TextStyle.menta() = copy(
    fontFamily = dmSans,
    letterSpacing = if (fontSize.value >= 20) (-0.7).sp else 0.sp,
    fontWeight = if (fontSize.value >= 20) FontWeight.SemiBold else fontWeight
)

val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.menta(),
        displayMedium = displayMedium.menta(),
        displaySmall = displaySmall.menta(),
        headlineLarge = headlineLarge.menta(),
        headlineMedium = headlineMedium.menta(),
        headlineSmall = headlineSmall.menta(),
        titleLarge = titleLarge.menta(),
        titleMedium = titleMedium.menta(),
        titleSmall = titleSmall.menta(),
        bodyLarge = bodyLarge.menta(),
        bodyMedium = bodyMedium.menta(),
        bodySmall = bodySmall.menta(),
        labelLarge = labelLarge.menta(),
        labelMedium = labelMedium.menta(),
        labelSmall = labelSmall.menta(),
    )
}
