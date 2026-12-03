package com.mystore.manager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.theme.Teal700

data class ChartBarPoint(
    val label: String,
    val primaryValue: Long,
    val secondaryValue: Long = 0L
)

/**
 * رسم بياني عمودي مزدوج باستخدام Canvas في Compose (بدون مكتبات خارجية).
 */
@Composable
fun DualBarChartCard(
    title: String,
    points: List<ChartBarPoint>,
    primaryLabel: String = "المبيعات",
    secondaryLabel: String = "الربح",
    primaryColor: Color = Teal700,
    secondaryColor: Color = ProfitGreen,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "● $primaryLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = primaryColor
                    )
                    if (points.any { it.secondaryValue != 0L }) {
                        Text(
                            text = "● $secondaryLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (points.isEmpty() || points.all { it.primaryValue == 0L && it.secondaryValue == 0L }) {
                Text(
                    text = "لا توجد بيانات كافية لعرض الرسم البياني في هذه الفترة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    textAlign = TextAlign.Center
                )
            } else {
                val maxVal = points.maxOf { maxOf(it.primaryValue, it.secondaryValue, 1L) }.toFloat()
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                val showSecondary = points.any { it.secondaryValue > 0L }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val width = size.width
                    val height = size.height
                    // خطوط الشبكة الأفقية
                    for (i in 0..3) {
                        val y = height * (i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val groupWidth = width / points.size
                    val barSpacing = 4.dp.toPx()
                    val singleBarWidth = if (showSecondary) {
                        ((groupWidth * 0.65f) - barSpacing) / 2f
                    } else {
                        groupWidth * 0.45f
                    }.coerceAtLeast(4.dp.toPx())

                    points.forEachIndexed { idx, pt ->
                        val centerX = idx * groupWidth + groupWidth / 2f
                        val h1 = (pt.primaryValue.coerceAtLeast(0L) / maxVal) * (height - 4.dp.toPx())
                        val x1 = if (showSecondary) centerX - singleBarWidth - barSpacing / 2f else centerX - singleBarWidth / 2f

                        if (h1 > 0f) {
                            drawRoundRect(
                                color = primaryColor,
                                topLeft = Offset(x1, height - h1),
                                size = Size(singleBarWidth, h1),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }

                        if (showSecondary) {
                            val h2 = (pt.secondaryValue.coerceAtLeast(0L) / maxVal) * (height - 4.dp.toPx())
                            val x2 = centerX + barSpacing / 2f
                            if (h2 > 0f) {
                                drawRoundRect(
                                    color = secondaryColor,
                                    topLeft = Offset(x2, height - h2),
                                    size = Size(singleBarWidth, h2),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LabeledProgressRow(
    label: String,
    amount: Long,
    maxAmount: Long,
    currencySymbol: String,
    color: Color = Teal700
) {
    val progress = if (maxAmount > 0L) (amount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f) else 0f
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = MoneyUtils.format(amount, currencySymbol),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = color,
            trackColor = color.copy(alpha = 0.14f)
        )
    }
}
