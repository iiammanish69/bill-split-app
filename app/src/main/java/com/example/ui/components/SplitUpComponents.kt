package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExpenseCategory
import com.example.domain.GroupType
import com.example.domain.QrMatrixGenerator
import com.example.domain.SettlementSuggestion
import com.example.ui.theme.EditorialDisplayFont
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

@Composable
fun SplitUpWordmark(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val accent = SplitUpColors.current.positive
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Architectural split-wedge emblem
        Canvas(modifier = Modifier.size(if (compact) 20.dp else 28.dp)) {
            val w = size.width
            val h = size.height
            val fg = if (compact) Color.Unspecified else Color.Unspecified
            val upper = Path().apply {
                moveTo(w * 0.1f, h * 0.12f)
                lineTo(w * 0.72f, h * 0.12f)
                lineTo(w * 0.48f, h * 0.46f)
                lineTo(w * 0.1f, h * 0.46f)
                close()
            }
            val lower = Path().apply {
                moveTo(w * 0.48f, h * 0.54f)
                lineTo(w * 0.90f, h * 0.54f)
                lineTo(w * 0.90f, h * 0.88f)
                lineTo(w * 0.28f, h * 0.88f)
                close()
            }
            val primaryColor = Color.White // overridden below via tint wrapper? No, pass color directly
            drawPath(upper, color = primaryColor)
            drawPath(lower, color = primaryColor)
        }
        Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
        Text(
            text = "SPLIT",
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = EditorialDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 17.sp else 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "UP",
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = EditorialDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 17.sp else 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = accent
        )
    }
}

@Composable
fun SplitUpLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    primaryColor: Color = MaterialTheme.colorScheme.onBackground
) {
    val accent = SplitUpColors.current.positive
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val upper = Path().apply {
            moveTo(w * 0.08f, h * 0.10f)
            lineTo(w * 0.72f, h * 0.10f)
            lineTo(w * 0.48f, h * 0.45f)
            lineTo(w * 0.08f, h * 0.45f)
            close()
        }
        val lower = Path().apply {
            moveTo(w * 0.48f, h * 0.55f)
            lineTo(w * 0.92f, h * 0.55f)
            lineTo(w * 0.92f, h * 0.90f)
            lineTo(w * 0.28f, h * 0.90f)
            close()
        }
        drawPath(upper, color = primaryColor)
        drawPath(lower, color = primaryColor)
        drawCircle(color = accent, radius = w * 0.11f, center = Offset(w * 0.80f, h * 0.24f))
    }
}

@Composable
fun SplitUpBrandRow(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val accent = SplitUpColors.current.positive
    val fg = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SplitUpLogoMark(size = if (compact) 22.dp else 30.dp, primaryColor = fg)
        Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
        Text(
            text = "SPLIT",
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = EditorialDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 18.sp else 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = fg
        )
        Text(
            text = "UP",
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = EditorialDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 18.sp else 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = accent
        )
    }
}

@Composable
fun HairlineCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor = SplitUpColors.current.hairline
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AnimatedBalanceText(
    amountMinor: Long,
    currency: CurrencyCode,
    masked: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    color: Color = MaterialTheme.colorScheme.onBackground,
    showSign: Boolean = false
) {
    val animatedMinor by animateFloatAsState(
        targetValue = amountMinor.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "balance_counter"
    )
    val displayText = CurrencyFormatter.formatMinor(
        amountMinor = animatedMinor.roundToLong(),
        currency = currency,
        masked = masked,
        showSign = showSign
    )
    val accessibilityDesc = if (masked) "Amount hidden for privacy" else displayText
    Text(
        text = displayText,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { contentDescription = accessibilityDesc }
    )
}

@Composable
fun BalanceDirectionBadge(
    netMinor: Long,
    currency: CurrencyCode,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = SplitUpColors.current
    val (bg, fg, icon, label) = when {
        netMinor > 0L -> Quad(
            ext.positiveContainer,
            ext.positive,
            Icons.AutoMirrored.Filled.TrendingUp,
            CurrencyFormatter.formatMinor(netMinor, currency, masked = masked, showSign = true)
        )
        netMinor < 0L -> Quad(
            ext.negativeContainer,
            ext.negative,
            Icons.AutoMirrored.Filled.TrendingDown,
            CurrencyFormatter.formatMinor(netMinor, currency, masked = masked, showSign = true)
        )
        else -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Outlined.CheckCircle,
            "Settled"
        )
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (netMinor > 0) "Owed to you" else if (netMinor < 0) "You owe" else "Settled",
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = LedgerMonoFont, fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun StatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = contentColor,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
fun EditorialEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    HairlineCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

/**
 * Renders a genuinely scannable QR code on a crisp pure-white quiet-zone surface.
 */
@Composable
fun QrCodeView(
    payload: String,
    modifier: Modifier = Modifier,
    size: Dp = 192.dp
) {
    val matrix = remember(payload) { QrMatrixGenerator.generate(payload) }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, SplitUpColors.current.hairline, RoundedCornerShape(12.dp))
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(1f)
                .semantics { contentDescription = "Scannable QR Code" }
        ) {
            val n = matrix.size
            val cellW = this.size.width / n
            val cellH = this.size.height / n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean visual debt-flow diagram explaining simplified vs raw pairwise settlements.
 */
@Composable
fun DebtNetworkVisualization(
    members: List<String>,
    suggestions: List<SettlementSuggestion>,
    masked: Boolean,
    modifier: Modifier = Modifier
) {
    val positive = SplitUpColors.current.positive
    val negative = SplitUpColors.current.negative
    val nodeStroke = MaterialTheme.colorScheme.onSurface
    val nodeBg = MaterialTheme.colorScheme.surfaceVariant
    val hairline = SplitUpColors.current.hairline

    val activeMembers = remember(members, suggestions) {
        (suggestions.flatMap { listOf(it.fromMember, it.toMember) } + members).distinct().take(8)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (suggestions.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SplitUpColors.current.positiveContainer)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "All settled", tint = positive)
                Text(
                    text = "Zero pending transfers — every member's balance is clear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = positive
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, hairline, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = activeMembers.size.coerceAtLeast(2)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rx = (size.width * 0.36f).coerceAtLeast(40f)
                    val ry = (size.height * 0.34f).coerceAtLeast(32f)

                    val positions = activeMembers.mapIndexed { idx, name ->
                        val angle = (2.0 * PI * idx / count) - (PI / 2.0)
                        name to Offset(
                            x = cx + (rx * cos(angle)).toFloat(),
                            y = cy + (ry * sin(angle)).toFloat()
                        )
                    }.toMap()

                    // Draw directed settlement arcs
                    suggestions.forEach { edge ->
                        val start = positions[edge.fromMember] ?: return@forEach
                        val end = positions[edge.toMember] ?: return@forEach
                        val dx = end.x - start.x
                        val dy = end.y - start.y
                        val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
                        val ux = dx / dist
                        val uy = dy / dist
                        val p1 = Offset(start.x + ux * 20f, start.y + uy * 20f)
                        val p2 = Offset(end.x - ux * 22f, end.y - uy * 22f)
                        drawLine(
                            color = if (edge.toMember == "You") positive else negative,
                            start = p1,
                            end = p2,
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round
                        )
                        // Arrowhead
                        val arrowLen = 11f
                        val ax1 = p2.x - ux * arrowLen - uy * (arrowLen * 0.55f)
                        val ay1 = p2.y - uy * arrowLen + ux * (arrowLen * 0.55f)
                        val ax2 = p2.x - ux * arrowLen + uy * (arrowLen * 0.55f)
                        val ay2 = p2.y - uy * arrowLen - ux * (arrowLen * 0.55f)
                        drawLine(
                            color = if (edge.toMember == "You") positive else negative,
                            start = p2,
                            end = Offset(ax1, ay1),
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = if (edge.toMember == "You") positive else negative,
                            start = p2,
                            end = Offset(ax2, ay2),
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Draw member nodes
                    positions.forEach { (name, pos) ->
                        val isCreditor = suggestions.any { it.toMember == name }
                        val isDebtor = suggestions.any { it.fromMember == name }
                        val ringColor = when {
                            isCreditor && !isDebtor -> positive
                            isDebtor && !isCreditor -> negative
                            else -> nodeStroke
                        }
                        drawCircle(color = nodeBg, radius = 16f, center = pos)
                        drawCircle(color = ringColor, radius = 16f, center = pos, style = Stroke(width = 3f))
                    }
                }

                // Accessible compact legend inside top-left
                Text(
                    text = "${suggestions.size} transfer${if (suggestions.size == 1) "" else "s"} across ${activeMembers.size} members",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }

            Spacer(Modifier.height(8.dp))
            suggestions.forEach { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.fromMember, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "pays",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(s.toMember, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = CurrencyFormatter.formatMinor(s.amountMinor, s.currency, masked = masked),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont),
                        color = if (s.toMember == "You") positive else if (s.fromMember == "You") negative else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

fun categoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FOOD -> Icons.Outlined.Restaurant
    ExpenseCategory.TRAVEL -> Icons.Outlined.DirectionsCar
    ExpenseCategory.STAY -> Icons.Outlined.Hotel
    ExpenseCategory.RENT -> Icons.Outlined.Home
    ExpenseCategory.UTILITIES -> Icons.Outlined.ElectricBolt
    ExpenseCategory.GROCERIES -> Icons.Outlined.LocalGroceryStore
    ExpenseCategory.ENTERTAINMENT -> Icons.Outlined.Movie
    ExpenseCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ExpenseCategory.SUBSCRIPTION -> Icons.Outlined.Repeat
    ExpenseCategory.DATE -> Icons.Outlined.FavoriteBorder
    ExpenseCategory.GIFT -> Icons.Outlined.CardGiftcard
    ExpenseCategory.HEALTH -> Icons.Outlined.MedicalServices
    ExpenseCategory.OTHER -> Icons.Outlined.ReceiptLong
}

fun groupTypeIcon(type: GroupType): ImageVector = when (type) {
    GroupType.TRIP -> Icons.Outlined.Flight
    GroupType.ROOMMATE -> Icons.Outlined.Apartment
    GroupType.COUPLE -> Icons.Outlined.FavoriteBorder
    GroupType.HOSTEL -> Icons.Outlined.School
    GroupType.FRIENDS -> Icons.Outlined.Groups
    GroupType.FAMILY -> Icons.Outlined.Home
    GroupType.EVENT -> Icons.Outlined.Celebration
    GroupType.OFFICE -> Icons.Outlined.WorkOutline
    GroupType.CUSTOM -> Icons.Outlined.Category
}
