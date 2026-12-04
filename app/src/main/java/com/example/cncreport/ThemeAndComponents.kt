package com.example.cncreport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

object CncColors {
    val TopBarBg = Color(0xFF0A1214)
    val CardSurface = Color(0xFF122124)
    val MintAccent = Color(0xFF3CE3B5)
    val MintBorder = Color(0xFF287A67)
    val MintTintBg = Color(0x263CE3B5)
    val PeachAccent = Color(0xFFFFB26B)
    val PeachBorder = Color(0xFF9A6638)
    val PeachTintBg = Color(0x26FFB26B)
    val ErrorRed = Color(0xFFFF5C6C)
    val TextPrimary = Color(0xFFF0F7F6)
    val TextSecondary = Color(0xFF9BB4B0)

    val BackgroundGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF091012),
            Color(0xFF0E1B1E),
            Color(0xFF080E10)
        )
    )
}

val CncDarkColorScheme: ColorScheme = darkColorScheme(
    primary = CncColors.MintAccent,
    onPrimary = CncColors.TopBarBg,
    secondary = CncColors.PeachAccent,
    onSecondary = CncColors.TopBarBg,
    background = CncColors.TopBarBg,
    onBackground = CncColors.TextPrimary,
    surface = CncColors.CardSurface,
    onSurface = CncColors.TextPrimary,
    onSurfaceVariant = CncColors.TextSecondary,
    error = CncColors.ErrorRed,
    onError = Color.White
)

@Composable
fun StyledOutlineButton(
    text: String,
    icon: ImageVector,
    accentColor: Color,
    borderColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = accentColor
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StyledPrimaryMintButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CncColors.MintAccent,
            contentColor = CncColors.TopBarBg,
            disabledContainerColor = CncColors.CardSurface,
            disabledContentColor = CncColors.TextSecondary
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}