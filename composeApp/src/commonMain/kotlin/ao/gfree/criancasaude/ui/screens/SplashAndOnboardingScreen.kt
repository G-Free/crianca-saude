package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_logo
import org.jetbrains.compose.resources.painterResource

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.ui.i18n.AppLanguage
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
  val strings = LocalAppStrings.current
  var startAnim by remember { mutableStateOf(false) }
  val alphaAnim by animateFloatAsState(
    targetValue = if (startAnim) 1f else 0f,
    animationSpec = tween(durationMillis = 600),
    label = "splash_alpha"
  )

  LaunchedEffect(Unit) {
    startAnim = true
    delay(1150L)
    onFinished()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Blue800, Blue700, Emerald700)
        )
      )
      .systemBarsPadding(),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .padding(32.dp)
        .alpha(alphaAnim)
    ) {
      AnimatedVisibility(
        visible = startAnim,
        enter = fadeIn(tween(500)) + scaleIn(tween(500), initialScale = 0.85f)
      ) {
        Surface(
          shape = CircleShape,
          color = Color.White,
          shadowElevation = 8.dp,
          modifier = Modifier.size(104.dp)
        ) {
          Image(
            painter = painterResource(Res.drawable.img_bebes_logo),
            contentDescription = "Emblema Crescer+ Saúde",
            modifier = Modifier
              .fillMaxSize()
              .padding(6.dp)
              .clip(CircleShape)
          )
        }
      }

      Text(
        text = strings.brandTitle,
        style = MaterialTheme.typography.headlineLarge.copy(
          fontWeight = FontWeight.Black,
          color = Color.White
        ),
        textAlign = TextAlign.Center
      )

      Text(
        text = strings.slogan,
        style = MaterialTheme.typography.bodyLarge.copy(
          color = Color.White.copy(alpha = 0.92f),
          fontWeight = FontWeight.Medium
        ),
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(12.dp))

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = Emerald100,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Diário Clínico Infantil • Angola",
            style = MaterialTheme.typography.labelMedium.copy(
              color = Color.White,
              fontWeight = FontWeight.Bold
            )
          )
        }
      }
    }
  }
}

private data class OnboardingPageData(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val accentColor: Color,
  val containerColor: Color,
  val highlights: List<String>
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
  selectedLanguage: AppLanguage,
  onSelectLanguage: (AppLanguage) -> Unit,
  onComplete: () -> Unit
) {
  val strings = LocalAppStrings.current
  val coroutineScope = rememberCoroutineScope()

  val pages = remember(selectedLanguage) {
    when (selectedLanguage) {
      AppLanguage.EN -> listOf(
        OnboardingPageData(
          title = "Every Stage Followed",
          subtitle = "Keep your child's complete clinical diary, consultations, exams, and medications safely in one place.",
          icon = Icons.Default.ChildCare,
          accentColor = Blue700,
          containerColor = Blue100,
          highlights = listOf("Child profiles with blood type & allergies", "Consultations & exams history", "Personalized family dashboard")
        ),
        OnboardingPageData(
          title = "Health Card & Growth Curves",
          subtitle = "Digital PAV vaccination booklet and height/weight charts, encrypted and synced to your account.",
          icon = Icons.Default.Vaccines,
          accentColor = Emerald700,
          containerColor = Emerald100,
          highlights = listOf("Physical Health Card stamp layout", "WHO reference growth curves", "Limited offline safety access")
        ),
        OnboardingPageData(
          title = "Privacy, Roles & Consent",
          subtitle = "Built for parents, guardians, pediatricians, and nurses with explicit consent and audit logging.",
          icon = Icons.Default.Security,
          accentColor = Blue800,
          containerColor = Sky100,
          highlights = listOf("Role-based access permissions", "Timestamped clinical audit log", "Supportive tool — does not replace medical care")
        )
      )
      AppLanguage.FR -> listOf(
        OnboardingPageData(
          title = "Chaque Étape Accompagnée",
          subtitle = "Suivez le carnet clinique numérique, les consultations, examens et médicaments de votre enfant.",
          icon = Icons.Default.ChildCare,
          accentColor = Blue700,
          containerColor = Blue100,
          highlights = listOf("Profils avec groupe sanguin et allergies", "Historique complet des consultations", "Tableau de bord familial personnalisé")
        ),
        OnboardingPageData(
          title = "Carte de Santé & Croissance",
          subtitle = "Carnet de vaccination PAV et courbes de poids et taille, chiffrés et synchronisés avec votre compte.",
          icon = Icons.Default.Vaccines,
          accentColor = Emerald700,
          containerColor = Emerald100,
          highlights = listOf("Modèle officiel Carte de Santé", "Courbes de référence OMS", "Mode hors-ligne sécurisé")
        ),
        OnboardingPageData(
          title = "Sécurité & Consentements",
          subtitle = "Contrôle d'accès par profil (Parents, Tuteur, Pédiatre, Infirmier) avec journal d'audit clinique.",
          icon = Icons.Default.Security,
          accentColor = Blue800,
          containerColor = Sky100,
          highlights = listOf("Gestion granulaire des consentements", "Traçabilité horodatée des actions", "Outil de suivi — ne remplace pas un médecin")
        )
      )
      AppLanguage.PT -> listOf(
        OnboardingPageData(
          title = "Diário Clínico Infantil Digital",
          subtitle = "Cada etapa do crescimento merece ser acompanhada com confiança, clareza e segurança.",
          icon = Icons.Default.ChildCare,
          accentColor = Blue700,
          containerColor = Blue100,
          highlights = listOf("Registo completo de crianças e alergias", "Consultas, prescrições e exames clínicos", "Saudação personalizada no painel inicial")
        ),
        OnboardingPageData(
          title = "Cartão de Saúde & Crescimento",
          subtitle = "Cartão de vacinas PAV de Angola e gráficos de peso e altura, cifrados e sincronizados na sua conta.",
          icon = Icons.Default.Vaccines,
          accentColor = Emerald700,
          containerColor = Emerald100,
          highlights = listOf("Modelo físico oficial Cartão de Saúde", "Curvas comparativas com referência OMS", "Acesso offline seguro com sincronização posterior")
        ),
        OnboardingPageData(
          title = "Privacidade, Perfis & Auditoria",
          subtitle = "Controlo rigoroso para Pais, Encarregados, Médicos Pediatras e Enfermeiros com gestão de consentimentos.",
          icon = Icons.Default.Security,
          accentColor = Blue800,
          containerColor = Sky100,
          highlights = listOf("Consentimentos controlados pelos pais", "Registo de auditoria com autoria, data e hora", "Ferramenta de acompanhamento — não substitui o médico")
        )
      )
    }
  }

  val pagerState = rememberPagerState(pageCount = { pages.size })

  Surface(
    modifier = Modifier
      .fillMaxSize()
      .systemBarsPadding(),
    color = MaterialTheme.colorScheme.background
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top row: Language Chips & Skip button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AppLanguage.values().forEach { lang ->
            FilterChip(
              selected = selectedLanguage == lang,
              onClick = { onSelectLanguage(lang) },
              label = { Text(lang.code.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold) },
              modifier = Modifier.testTag("onboarding_lang_${lang.code}")
            )
          }
        }

        TextButton(
          onClick = onComplete,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("onboarding_skip_button")
        ) {
          Text(
            text = when (selectedLanguage) {
              AppLanguage.EN -> "Skip"
              AppLanguage.FR -> "Passer"
              AppLanguage.PT -> "Saltar"
            },
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      // Pager Content
      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
      ) { pageIndex ->
        val page = pages[pageIndex]
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = page.containerColor,
            modifier = Modifier.size(104.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = page.accentColor,
                modifier = Modifier.size(54.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(24.dp))

          Text(
            text = strings.brandTitle,
            style = MaterialTheme.typography.labelLarge.copy(
              color = page.accentColor,
              fontWeight = FontWeight.Bold
            )
          )

          Spacer(modifier = Modifier.height(6.dp))

          Text(
            text = page.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
          )

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = page.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(22.dp))

          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              page.highlights.forEach { bullet ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Emerald600,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = bullet,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
              }
            }
          }
        }
      }

      // Bottom indicators & Next/Start CTA
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          repeat(pages.size) { idx ->
            val isCurrent = pagerState.currentPage == idx
            Box(
              modifier = Modifier
                .height(8.dp)
                .width(if (isCurrent) 24.dp else 8.dp)
                .clip(CircleShape)
                .background(
                  if (isCurrent) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            )
          }
        }

        val isLastPage = pagerState.currentPage == pages.lastIndex
        Button(
          onClick = {
            if (isLastPage) {
              onComplete()
            } else {
              coroutineScope.launch {
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
              }
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("onboarding_next_button")
        ) {
          Text(
            text = if (isLastPage) {
              when (selectedLanguage) {
                AppLanguage.EN -> "Get Started"
                AppLanguage.FR -> "Commencer"
                AppLanguage.PT -> "Começar Acompanhamento"
              }
            } else {
              when (selectedLanguage) {
                AppLanguage.EN -> "Next"
                AppLanguage.FR -> "Suivant"
                AppLanguage.PT -> "Continuar"
              }
            },
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
          )
          Spacer(modifier = Modifier.width(8.dp))
          Icon(
            imageVector = if (isLastPage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}
