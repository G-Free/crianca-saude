package ao.gfree.criancasaude.ui.theme

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
  primary = Blue700,
  onPrimary = Color.White,
  primaryContainer = Blue100,
  onPrimaryContainer = Blue900,
  secondary = Emerald700,
  onSecondary = Color.White,
  secondaryContainer = Emerald100,
  onSecondaryContainer = Emerald900,
  tertiary = Sky600,
  onTertiary = Color.White,
  tertiaryContainer = Sky100,
  onTertiaryContainer = Sky700,
  background = Slate50,
  onBackground = Slate900,
  surface = Color.White,
  onSurface = Slate900,
  surfaceVariant = Slate100,
  onSurfaceVariant = Slate700,
  outline = Slate300,
  error = EmergencyRed,
  onError = Color.White,
  errorContainer = EmergencyRedContainer,
  onErrorContainer = EmergencyRedText
)

private val DarkColorScheme = darkColorScheme(
  primary = Blue500,
  onPrimary = Slate900,
  primaryContainer = Blue800,
  onPrimaryContainer = Blue100,
  secondary = Emerald500,
  onSecondary = Slate900,
  secondaryContainer = Emerald800,
  onSecondaryContainer = Emerald100,
  tertiary = Amber600,
  onTertiary = Slate900,
  background = Slate900,
  onBackground = Slate50,
  surface = Slate800,
  onSurface = Slate50,
  surfaceVariant = Slate700,
  onSurfaceVariant = Slate200,
  outline = Slate600,
  error = EmergencyRed,
  onError = Color.White
)

private val PureWhiteColorScheme = lightColorScheme(
  primary = Blue700,
  onPrimary = Color.White,
  primaryContainer = Blue100,
  onPrimaryContainer = Blue900,
  secondary = Emerald700,
  onSecondary = Color.White,
  secondaryContainer = Emerald100,
  onSecondaryContainer = Emerald900,
  tertiary = Sky600,
  onTertiary = Color.White,
  tertiaryContainer = Sky100,
  onTertiaryContainer = Sky700,
  background = Color(0xFFFDFEFF),
  onBackground = Slate900,
  surface = Color.White,
  onSurface = Slate900,
  surfaceVariant = Color(0xFFF4F7FB),
  onSurfaceVariant = Slate700,
  outline = Slate200,
  error = EmergencyRed,
  onError = Color.White,
  errorContainer = EmergencyRedContainer,
  onErrorContainer = EmergencyRedText
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  highContrast: Boolean = false,
  pureWhiteLayout: Boolean = false,
  content: @Composable () -> Unit,
) {
  val baseScheme = when {
    pureWhiteLayout -> PureWhiteColorScheme
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }
  val colorScheme = if (highContrast) {
    baseScheme.copy(
      primary = if (darkTheme) Color.Cyan else Blue900,
      secondary = if (darkTheme) Emerald500 else Emerald900,
      background = if (darkTheme) Color.Black else Color.White,
      surface = if (darkTheme) Color(0xFF121212) else Color.White,
      outline = if (darkTheme) Color.White else Color.Black
    )
  } else baseScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content
  )
}
