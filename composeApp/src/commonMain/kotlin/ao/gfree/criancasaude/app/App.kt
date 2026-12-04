package ao.gfree.criancasaude.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ao.gfree.criancasaude.core.DateUtils
import ao.gfree.criancasaude.data.FirestoreSyncState
import ao.gfree.criancasaude.data.HealthRepository
import ao.gfree.criancasaude.data.local.StoreJson
import ao.gfree.criancasaude.data.remote.CloudApi
import ao.gfree.criancasaude.data.remote.SharedChildSnapshot
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.BackHandler
import ao.gfree.criancasaude.platform.LocalPlatform
import ao.gfree.criancasaude.platform.PlatformActions
import ao.gfree.criancasaude.security.BiometricResult
import ao.gfree.criancasaude.security.PinCheck
import ao.gfree.criancasaude.ui.assistant.AssistantViewModel
import ao.gfree.criancasaude.ui.auth.AuthActions
import ao.gfree.criancasaude.ui.auth.AuthGateScreen
import ao.gfree.criancasaude.ui.auth.LocalAuthActions
import ao.gfree.criancasaude.ui.components.AppBottomNavBar
import ao.gfree.criancasaude.ui.components.AppTopBar
import ao.gfree.criancasaude.ui.components.LocalAttachmentLoader
import ao.gfree.criancasaude.ui.components.MainNavTab
import ao.gfree.criancasaude.ui.i18n.AppLanguage
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.i18n.stringsFor
import ao.gfree.criancasaude.ui.screens.*
import ao.gfree.criancasaude.ui.security.PinLockScreen
import ao.gfree.criancasaude.ui.security.PinMode
import ao.gfree.criancasaude.ui.theme.EmergencyRed
import ao.gfree.criancasaude.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Raiz da aplicação (Android e iOS). Ordem dos portões:
 * SOS (sempre acessível) → splash → onboarding → autenticação → PIN → app.
 */
@Composable
fun App(container: AppContainer, platform: PlatformActions) {
  val repository = container.repository
  val settings = container.settings
  val lock = container.lock
  val scope = rememberCoroutineScope()

  // Preferências de interface (cifradas)
  var selectedLanguage by remember {
    mutableStateOf(AppLanguage.entries.firstOrNull { it.code == settings.get("ui.language") } ?: AppLanguage.PT)
  }
  var hasSeenOnboarding by remember { mutableStateOf(settings.getBoolean("ui.onboardingSeen")) }
  var localModeChosen by remember { mutableStateOf(settings.getBoolean("session.localMode")) }
  var isHighContrast by remember { mutableStateOf(settings.getBoolean("ui.highContrast")) }
  var isWhiteLayout by remember { mutableStateOf(settings.getBoolean("ui.whiteLayout", true)) }

  // Navegação (sobrevive à rotação do ecrã)
  var showSplash by rememberSaveable { mutableStateOf(true) }
  var showSosScreen by rememberSaveable { mutableStateOf(false) }
  var showUserProfileScreen by rememberSaveable { mutableStateOf(false) }
  var showNotificationsScreen by rememberSaveable { mutableStateOf(false) }
  var showAssistantScreen by rememberSaveable { mutableStateOf(false) }
  var showProfessionalPortal by rememberSaveable { mutableStateOf(false) }
  var forceShowAuthGate by rememberSaveable { mutableStateOf(false) }
  var isReadingMode by rememberSaveable { mutableStateOf(false) }
  var currentTab by rememberSaveable { mutableStateOf(MainNavTab.HOME) }
  var healthSubMode by rememberSaveable { mutableStateOf(0) }
  var recordsInitialTab by rememberSaveable { mutableStateOf(0) }
  var growthInitialTab by rememberSaveable { mutableStateOf(0) }
  var moreInitialSection by rememberSaveable { mutableStateOf(0) }
  var preselectedVaccineFilter by rememberSaveable { mutableStateOf<String?>(null) }
  var showAddChildDialog by remember { mutableStateOf(false) }
  var biometricEnabled by remember { mutableStateOf(lock.biometricEnabled) }
  var autoLockMinutes by remember { mutableStateOf((lock.autoLockAfterMs / 60_000L).toInt()) }

  val authResolved by container.authResolved.collectAsStateWithLifecycle()
  val user by container.currentUser.collectAsStateWithLifecycle()
  val isLocked by lock.locked.collectAsStateWithLifecycle()
  val children by repository.children.collectAsStateWithLifecycle()
  val selectedChildId by repository.selectedChildId.collectAsStateWithLifecycle()
  val vaccinesMap by repository.vaccines.collectAsStateWithLifecycle()
  val growthRecordsMap by repository.growthRecords.collectAsStateWithLifecycle()
  val medicationsMap by repository.medications.collectAsStateWithLifecycle()
  val consultationsMap by repository.consultations.collectAsStateWithLifecycle()
  val clinicalExamsMap by repository.clinicalExams.collectAsStateWithLifecycle()
  val healthGoalsMap by repository.healthGoals.collectAsStateWithLifecycle()
  val doctors by repository.doctors.collectAsStateWithLifecycle()
  val shares by repository.shares.collectAsStateWithLifecycle()
  val diaryEntriesMap by repository.diaryEntries.collectAsStateWithLifecycle()
  val milestonesMap by repository.milestones.collectAsStateWithLifecycle()
  val babyRoutinesMap by repository.babyRoutines.collectAsStateWithLifecycle()
  val clinicalHistoryMap by repository.clinicalHistoryEvents.collectAsStateWithLifecycle()
  val attachmentsMap by repository.attachments.collectAsStateWithLifecycle()
  val directoryFacilities by repository.directoryFacilities.collectAsStateWithLifecycle()
  val favoriteFacilityIds by repository.favoriteFacilityIds.collectAsStateWithLifecycle()
  val userReferencePoint by repository.userReferencePoint.collectAsStateWithLifecycle()
  val userReferenceLabel by repository.userReferenceLabel.collectAsStateWithLifecycle()
  val activePlanTier by repository.activePlanTier.collectAsStateWithLifecycle()
  val isCloudSynced by repository.isCloudSynced.collectAsStateWithLifecycle()
  val syncStatus by repository.syncStatus.collectAsStateWithLifecycle()
  val activeRole by repository.activeRole.collectAsStateWithLifecycle()
  val pendingOfflineOpsCount by repository.pendingOfflineOpsCount.collectAsStateWithLifecycle()
  val readNotificationIds by repository.readNotificationIds.collectAsStateWithLifecycle()
  val consents by repository.consents.collectAsStateWithLifecycle()
  val auditLogs by repository.auditLogs.collectAsStateWithLifecycle()

  // Bloqueio automático ao voltar do segundo plano
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { lock.onAppBackgrounded() }
  LifecycleEventEffect(Lifecycle.Event.ON_START) {
    lock.onAppForegrounded()
    repository.requestSync(0)
  }

  val authActions = remember(container) {
    object : AuthActions {
      override val supportsApple: Boolean get() = true
      override suspend fun signInEmail(email: String, password: String) = container.auth.signInWithEmail(email, password)
      override suspend fun signUpEmail(email: String, password: String, displayName: String) = container.auth.signUpWithEmail(email, password, displayName)
      override suspend fun resetPassword(email: String) = container.auth.sendPasswordReset(email)
      override suspend fun signInGoogle() = container.auth.signInWithGoogle()
      override suspend fun signInApple() = container.auth.signInWithApple()
      override suspend fun signInMicrosoft() = container.auth.signInWithOAuth("microsoft.com")
      override suspend fun sendPhoneCode(phoneNumber: String) = container.auth.sendPhoneCode(phoneNumber)
      override suspend fun confirmPhoneCode(verificationId: String, code: String) = container.auth.confirmPhoneCode(verificationId, code)
    }
  }

  val currentChild: Child? = children.firstOrNull { it.id == selectedChildId } ?: children.firstOrNull()

  fun setLanguage(lang: AppLanguage) { selectedLanguage = lang; settings.put("ui.language", lang.code) }
  fun signOut() {
    scope.launch {
      container.signOutAndWipe()
      localModeChosen = false
      hasSeenOnboarding = true
      settings.putBoolean("ui.onboardingSeen", true)
      showUserProfileScreen = false
      currentTab = MainNavTab.HOME
    }
  }

  CompositionLocalProvider(
    LocalAppStrings provides stringsFor(selectedLanguage),
    LocalPlatform provides platform,
    LocalAuthActions provides authActions,
    LocalAttachmentLoader provides { name: String -> repository.loadAttachment(name) },
  ) {
    MyApplicationTheme(highContrast = isHighContrast, pureWhiteLayout = isWhiteLayout) {
      // 1. SOS (prioridade máxima; acessível mesmo no ecrã de bloqueio, como uma ficha médica de emergência)
      if (showSosScreen) {
        BackHandler { showSosScreen = false }
        val child = currentChild
        if (child != null) {
          EmergencySosScreen(
            child = child,
            activeMedications = medicationsMap[child.id].orEmpty().filter { it.active },
            onClose = { showSosScreen = false },
          )
        } else {
          NoChildSosScreen(onClose = { showSosScreen = false })
        }
        return@MyApplicationTheme
      }

      if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return@MyApplicationTheme
      }

      if (!hasSeenOnboarding) {
        OnboardingScreen(
          selectedLanguage = selectedLanguage,
          onSelectLanguage = ::setLanguage,
          onComplete = {
            hasSeenOnboarding = true
            settings.putBoolean("ui.onboardingSeen", true)
          },
        )
        return@MyApplicationTheme
      }

      if (!authResolved) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return@MyApplicationTheme
      }

      // 2. Autenticação (ou escolha explícita de usar só neste dispositivo)
      if ((user == null && !localModeChosen) || (forceShowAuthGate && user == null)) {
        BackHandler(enabled = forceShowAuthGate) { forceShowAuthGate = false }
        AuthGateScreen(
          onContinueOffline = {
            localModeChosen = true
            settings.putBoolean("session.localMode", true)
            forceShowAuthGate = false
          },
          onAuthSuccess = { forceShowAuthGate = false },
        )
        return@MyApplicationTheme
      }

      // 3. PIN dos pais (definição obrigatória no primeiro uso)
      if (lock.needsPinSetup() || isLocked) {
        val mode = if (lock.needsPinSetup()) PinMode.SETUP else PinMode.UNLOCK
        val bioAvailable = mode == PinMode.UNLOCK && biometricEnabled && container.biometrics.isAvailable()
        PinLockScreen(
          mode = mode,
          onSubmitPin = { lock.unlockWithPin(it) },
          onSetupPin = { lock.completePinSetup(it) },
          biometricAvailable = bioAvailable,
          onBiometric = {
            container.biometrics.authenticate("Desbloquear CriançaSaúde", "Confirme a sua identidade") { r ->
              if (r is BiometricResult.Success) lock.unlockAfterBiometric()
            }
          },
          onOpenSosEmergency = { showSosScreen = true },
          onForgotPin = { signOut() },
        )
        return@MyApplicationTheme
      }

      if (showUserProfileScreen) {
        UserProfileScreen(
          firebaseUser = user,
          currentChild = currentChild ?: Child(),
          allChildren = children,
          profileSyncState = FirestoreSyncState.from(syncStatus, children.size, pendingOfflineOpsCount),
          onBack = { showUserProfileScreen = false },
          onSelectChild = { repository.selectChild(it) },
          onRegisterChildInFirestore = { repository.registerChildInFirestore(it) },
          onEditChild = { repository.updateChild(it) },
          onDeleteChild = { repository.deleteChild(it) },
          onSignOut = { signOut() },
          onAuthSuccess = {},
          onOpenEmailAuth = { forceShowAuthGate = true },
          onResendVerification = { container.auth.resendVerification() },
          onRefreshUser = { container.refreshUser() },
          onExportData = { exportData(container, platform) },
          onDeleteAccount = {
            runCatching { container.cloud.deleteAccount() }.onSuccess {
              signOut()
              platform.toast("Conta e dados eliminados.")
            }
          },
        )
        return@MyApplicationTheme
      }

      if (showProfessionalPortal && user?.isProfessional == true) {
        ProfessionalPortalScreen(
          role = activeRole,
          actions = remember(container) { professionalActions(container.cloud) },
          onExit = { showProfessionalPortal = false },
        )
        return@MyApplicationTheme
      }

      val child = currentChild
      if (child == null) {
        NoChildScreen(
          isProfessional = user?.isProfessional == true,
          onAddChild = { showAddChildDialog = true },
          onOpenProfile = { showUserProfileScreen = true },
          onOpenSos = { showSosScreen = true },
          onOpenPortal = { showProfessionalPortal = true },
        )
        if (showAddChildDialog) AddChildDialog(repository, onDismiss = { showAddChildDialog = false })
        return@MyApplicationTheme
      }

      val childVaccines = vaccinesMap[child.id].orEmpty()
      val childGrowth = growthRecordsMap[child.id].orEmpty()
      val childMeds = medicationsMap[child.id].orEmpty()
      val childConsultations = consultationsMap[child.id].orEmpty()
      val childExams = clinicalExamsMap[child.id].orEmpty()
      val childGoal = healthGoalsMap[child.id] ?: HealthGoal(id = "goal-${child.id}", childId = child.id)
      val childDiaryEntries = diaryEntriesMap[child.id].orEmpty()
      val childMilestones = milestonesMap[child.id] ?: ReferenceData.milestonesFor(child.id)
      val childBabyRoutines = babyRoutinesMap[child.id].orEmpty()
      val childHistoryEvents = clinicalHistoryMap[child.id].orEmpty()
      val childAttachments = attachmentsMap[child.id].orEmpty()
      val alertsEnabled = consents.firstOrNull { it.id == HealthRepository.CONSENT_ALERTS }?.granted != false

      val childNotifications = remember(child.id, childVaccines, childConsultations, pendingOfflineOpsCount, alertsEnabled) {
        buildNotifications(childVaccines, childConsultations, pendingOfflineOpsCount, alertsEnabled, user != null)
      }
      val unreadNotificationsCount = childNotifications.count { it.id !in readNotificationIds }
      val openDoctorMode: () -> Unit = {
        if (user?.isProfessional == true) showProfessionalPortal = true
        else platform.toast("O portal clínico é exclusivo para profissionais verificados. Use Mais › Partilha para dar acesso ao pediatra.", long = true)
      }

      if (showNotificationsScreen) {
        NotificationsScreen(
          child = child,
          notifications = childNotifications,
          readIds = readNotificationIds,
          onBack = { showNotificationsScreen = false },
          onMarkRead = { repository.markNotificationRead(it) },
          onMarkAllRead = { repository.markAllNotificationsRead(it) },
          onNavigateTab = { currentTab = it },
          onOpenUserProfile = { showUserProfileScreen = true },
        )
        return@MyApplicationTheme
      }

      if (showAssistantScreen) {
        val contextSummary = remember(child.id, childVaccines, childGrowth, childMeds, childConsultations, childHistoryEvents, childMilestones) {
          repository.buildAssistantChildContext(child.id)
        }
        val assistantVm = viewModel {
          AssistantViewModel(send = { req ->
            // Garante que o consentimento já chegou ao servidor antes da primeira pergunta.
            repository.syncPendingOfflineChanges()
            container.cloud.assistantChat(req)
          })
        }
        AssistantScreen(
          child = child,
          childContextSummary = contextSummary,
          language = selectedLanguage,
          onBack = { showAssistantScreen = false },
          onOpenSos = { showSosScreen = true },
          viewModel = assistantVm,
          consentGranted = consents.firstOrNull { it.id == HealthRepository.CONSENT_AI }?.granted == true,
          isSignedIn = user != null,
          onGrantConsent = { repository.toggleConsent(HealthRepository.CONSENT_AI, true) },
        )
        return@MyApplicationTheme
      }

      BackHandler(enabled = currentTab != MainNavTab.HOME) { currentTab = MainNavTab.HOME }

      Scaffold(
        topBar = {
          AppTopBar(
            currentChild = child,
            allChildren = children,
            isReadingMode = isReadingMode,
            isCloudSynced = isCloudSynced,
            onToggleReadingMode = { isReadingMode = !isReadingMode },
            onSelectChild = { repository.selectChild(it) },
            onAddNewChild = { if (activeRole.canRegisterChild) showAddChildDialog = true },
            onLockScreen = { lock.lockNow() },
            onOpenSos = { showSosScreen = true },
            onOpenDoctorMode = openDoctorMode,
            onOpenUserProfile = { showUserProfileScreen = true },
            activeRole = activeRole,
            unreadNotificationsCount = unreadNotificationsCount,
            onOpenNotifications = { showNotificationsScreen = true },
            onOpenAssistant = { showAssistantScreen = true },
          )
        },
        bottomBar = {
          AppBottomNavBar(
            currentTab = currentTab,
            onTabSelected = { tab ->
              if (tab == MainNavTab.HEALTH && currentTab != MainNavTab.HEALTH) {
                recordsInitialTab = 0
                growthInitialTab = 0
              }
              if (tab == MainNavTab.MORE) moreInitialSection = 0
              currentTab = tab
            },
          )
        },
      ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
          when (currentTab) {
            MainNavTab.HOME -> HomeScreen(
              child = child,
              allChildren = children,
              vaccines = childVaccines,
              medications = childMeds,
              consultations = childConsultations,
              isReadingMode = isReadingMode,
              onSelectChild = { repository.selectChild(it) },
              onAddNewChild = { if (activeRole.canRegisterChild) showAddChildDialog = true },
              onEditChild = { repository.updateChild(it).onFailure { e -> platform.toast(e.message ?: "Dados inválidos.") } },
              onDeleteChild = { repository.deleteChild(it) },
              onNavigateTab = { currentTab = it },
              onOpenSos = { showSosScreen = true },
              onMarkMedTaken = { medId -> repository.markMedicationTaken(child.id, medId) },
              onPostponeMed = { medId -> repository.postponeMedication(child.id, medId) },
              onOpenDoctorMode = openDoctorMode,
              onOpenUserProfile = { showUserProfileScreen = true },
              parentDisplayName = user?.displayName ?: user?.email?.substringBefore("@") ?: "",
              activeRole = activeRole,
              unreadNotificationsCount = unreadNotificationsCount,
              pendingOfflineCount = pendingOfflineOpsCount,
              onOpenNotifications = { showNotificationsScreen = true },
              onOpenAssistant = { showAssistantScreen = true },
              onOpenTimeline = { healthSubMode = 0; recordsInitialTab = 5; currentTab = MainNavTab.HEALTH },
              onOpenMilestones = { healthSubMode = 1; growthInitialTab = 1; currentTab = MainNavTab.HEALTH },
              onOpenDirectory = { preselectedVaccineFilter = null; currentTab = MainNavTab.FACILITIES },
              onOpenRecords = { healthSubMode = 0; recordsInitialTab = 0; currentTab = MainNavTab.HEALTH },
              onOpenGrowth = { healthSubMode = 1; growthInitialTab = 0; currentTab = MainNavTab.HEALTH },
              onFindVaccineFacilities = { code -> preselectedVaccineFilter = code; currentTab = MainNavTab.FACILITIES },
            )

            MainNavTab.VACCINES -> VaccinationScreen(
              child = child,
              vaccines = childVaccines,
              diaryEntries = childDiaryEntries,
              growthRecords = childGrowth,
              isReadingMode = isReadingMode,
              onUpdateVaccine = { vacId, status, lot, post, vaccinator, date, manufacturer ->
                repository.updateVaccineStatus(child.id, vacId, status, lot, post, vaccinator, date, manufacturer)
              },
              onAddDiaryEntry = { vId, vName, date, time, temp, symptoms, severity, action, notes ->
                repository.addDiaryEntry(child.id, vId, vName, date, time, temp, symptoms, severity, action, notes)
              },
              onDeleteDiaryEntry = { entryId -> repository.deleteDiaryEntry(child.id, entryId) },
              onFindVaccineFacilities = { code -> preselectedVaccineFilter = code; currentTab = MainNavTab.FACILITIES },
            )

            MainNavTab.HEALTH -> Column(Modifier.fillMaxSize()) {
              Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(selected = healthSubMode == 0, onClick = { healthSubMode = 0 }, label = { Text("Registos & Agenda", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f))
                  FilterChip(selected = healthSubMode == 1, onClick = { healthSubMode = 1 }, label = { Text("Crescimento & Marcos", fontWeight = FontWeight.Bold) }, modifier = Modifier.weight(1f))
                }
              }
              Box(Modifier.weight(1f)) {
                if (healthSubMode == 0) {
                  ClinicalRecordsHubScreen(
                    child = child,
                    consultations = childConsultations,
                    medications = childMeds,
                    vaccines = childVaccines,
                    exams = childExams,
                    diaryEntries = childDiaryEntries,
                    growthRecords = childGrowth,
                    isReadingMode = isReadingMode,
                    onAddConsultation = { repository.addConsultation(child.id, it) },
                    onAddExam = { repository.addExam(child.id, it) },
                    onMarkMedTaken = { repository.markMedicationTaken(child.id, it) },
                    onPostponeMed = { repository.postponeMedication(child.id, it) },
                    onAddDiaryEntry = { vId, vName, date, time, temp, symptoms, severity, action, notes ->
                      repository.addDiaryEntry(child.id, vId, vName, date, time, temp, symptoms, severity, action, notes)
                    },
                    onDeleteDiaryEntry = { repository.deleteDiaryEntry(child.id, it) },
                    onOpenDoctorMode = openDoctorMode,
                    activeRole = activeRole,
                    milestones = childMilestones,
                    historyEvents = childHistoryEvents,
                    babyRoutines = childBabyRoutines,
                    attachments = childAttachments,
                    onAddHistoryEvent = { repository.addClinicalHistoryEvent(child.id, it) },
                    onDeleteHistoryEvent = { repository.deleteClinicalHistoryEvent(child.id, it) },
                    onAddAttachment = { att, bytes -> repository.addAttachment(child.id, att, bytes) },
                    onDeleteAttachment = { repository.deleteAttachment(child.id, it) },
                    onOpenAssistant = { showAssistantScreen = true },
                    initialSubTab = recordsInitialTab,
                  )
                } else {
                  GrowthScreen(
                    child = child,
                    records = childGrowth,
                    isReadingMode = isReadingMode,
                    growthSyncState = FirestoreSyncState.from(syncStatus, childGrowth.size, pendingOfflineOpsCount),
                    isSignedIn = user != null,
                    onRefreshFromFirestore = { repository.fetchGrowthHistoryFromFirestore(child.id) },
                    onAddMeasurementToFirestore = { date, age, w, h, head, notes ->
                      repository.addGrowthRecordToFirestore(child.id, date, age, w, h, head, notes)
                    },
                    milestones = childMilestones,
                    babyRoutines = childBabyRoutines,
                    onToggleMilestone = { mId, achieved, notes -> repository.toggleMilestoneAchieved(child.id, mId, achieved, notes) },
                    onAddMilestone = { repository.addMilestone(child.id, it) },
                    onAddBabyRoutine = { repository.addBabyRoutineEntry(child.id, it) },
                    onDeleteBabyRoutine = { repository.deleteBabyRoutineEntry(child.id, it) },
                    initialSection = growthInitialTab,
                  )
                }
              }
            }

            MainNavTab.FACILITIES -> UnidadesScreen(
              child = child,
              vaccines = childVaccines,
              facilities = directoryFacilities,
              favoriteIds = favoriteFacilityIds,
              userReferencePoint = userReferencePoint,
              userReferenceLabel = userReferenceLabel,
              activeRole = activeRole,
              isReadingMode = isReadingMode,
              initialVaccineFilter = preselectedVaccineFilter,
              onClearInitialVaccineFilter = { preselectedVaccineFilter = null },
              onToggleFavorite = { repository.toggleFavoriteFacility(it) },
              onSetGeoReference = { label, lat, lng -> repository.setUserGeoReference(label, lat, lng) },
              onAddFacility = { repository.addDirectoryFacility(it) },
              onReportIncorrectInfo = { fId, fName, field, details -> repository.submitFacilityCorrectionReport(fId, fName, field, details) },
              onUpdateVerificationStatus = { fId, status, note -> repository.updateFacilityVerificationStatus(fId, status, note) },
            )

            MainNavTab.MORE -> MoreHubScreen(
              child = child,
              allChildren = children,
              healthGoal = childGoal,
              doctors = doctors,
              shares = shares.filter { it.childId == child.id },
              biometricAvailable = container.biometrics.isAvailable(),
              biometricEnabled = biometricEnabled,
              onToggleBiometric = { on ->
                if (!on) { lock.biometricEnabled = false; biometricEnabled = false }
                else container.biometrics.authenticate("Ativar biometria", "Confirme para ativar o desbloqueio biométrico") { r ->
                  if (r is BiometricResult.Success) { lock.biometricEnabled = true; biometricEnabled = true }
                }
              },
              autoLockMinutes = autoLockMinutes,
              onChangeAutoLock = { m -> lock.autoLockAfterMs = m * 60_000L; autoLockMinutes = m },
              isHighContrast = isHighContrast,
              onToggleHighContrast = { isHighContrast = it; settings.putBoolean("ui.highContrast", it) },
              isWhiteLayout = isWhiteLayout,
              onToggleWhiteLayout = { isWhiteLayout = it; settings.putBoolean("ui.whiteLayout", it) },
              onChangePin = { current, new ->
                when (container.pinManager.verify(current)) {
                  PinCheck.Ok -> container.pinManager.setPin(new)
                  is PinCheck.LockedOut -> Result.failure(IllegalStateException("Demasiadas tentativas. Aguarde alguns minutos."))
                  is PinCheck.Wrong -> Result.failure(IllegalArgumentException("PIN atual incorreto."))
                }
              },
              onAddWater = { repository.addWater(child.id, it) },
              onAddPlayMinutes = { repository.addPlayMinutes(child.id, it) },
              onCreateShare = { doc, mod, dur ->
                repository.createShare(child.id, doc, mod, dur).map { CloudApi.formatToken(it.token) }
              },
              onRevokeShare = { repository.revokeShare(it) },
              onAddDoctor = { repository.addDoctor(it) },
              onExportData = { exportData(container, platform) },
              onOpenDoctorMode = openDoctorMode,
              onEditChild = { repository.updateChild(it) },
              onDeleteChild = { repository.deleteChild(it) },
              onOpenUserProfile = { showUserProfileScreen = true },
              activeRole = activeRole,
              consents = consents,
              onToggleConsent = { id, granted -> repository.toggleConsent(id, granted) },
              auditLogs = auditLogs,
              pendingOfflineOpsCount = pendingOfflineOpsCount,
              isSignedIn = user != null,
              onSyncOfflineNow = { repository.syncPendingOfflineChanges() },
              selectedLanguage = selectedLanguage,
              onChangeLanguage = ::setLanguage,
              onReplayOnboarding = { hasSeenOnboarding = false; settings.putBoolean("ui.onboardingSeen", false) },
              directoryFacilities = directoryFacilities,
              onAddFacility = { repository.addDirectoryFacility(it) },
              activePlanTier = activePlanTier,
              onSelectPlanTier = { repository.selectPlanTier(it) },
              onOpenAssistant = { showAssistantScreen = true },
              onOpenUnidadesTab = { preselectedVaccineFilter = null; currentTab = MainNavTab.FACILITIES },
              initialSection = moreInitialSection,
            )
          }
        }
      }

      if (showAddChildDialog) AddChildDialog(repository, onDismiss = { showAddChildDialog = false })
    }
  }
}

private suspend fun exportData(container: AppContainer, platform: PlatformActions): Result<Unit> = runCatching {
  val json = container.repository.exportLocalJson()
  platform.shareFile(json.encodeToByteArray(), "criancasaude_exportacao_${DateUtils.todayIso()}.json", "application/json")
}

private fun professionalActions(cloud: CloudApi) = object : ProfessionalActions {
  override suspend fun redeem(token: String): Result<SharedChildSnapshot> = runCatching { cloud.redeemShare(token) }
  override suspend fun write(token: String, kind: String, record: Any): Result<Unit> = runCatching {
    val json = when (record) {
      is Consultation -> StoreJson.encodeToString(Consultation.serializer(), record)
      is GrowthRecord -> StoreJson.encodeToString(GrowthRecord.serializer(), record)
      is Medication -> StoreJson.encodeToString(Medication.serializer(), record)
      is ClinicalExam -> StoreJson.encodeToString(ClinicalExam.serializer(), record)
      is VaccineRecord -> StoreJson.encodeToString(VaccineRecord.serializer(), record)
      else -> error("Tipo de registo não suportado")
    }
    cloud.professionalWrite(token, kind, json)
  }
}

internal fun buildNotifications(
  vaccines: List<VaccineRecord>,
  consultations: List<Consultation>,
  pending: Int,
  alertsEnabled: Boolean,
  signedIn: Boolean,
): List<AppNotificationItem> {
  val list = mutableListOf<AppNotificationItem>()
  if (alertsEnabled) {
    vaccines.filter { it.status == "OVERDUE" }.forEach { vac ->
      list += AppNotificationItem(
        id = "vac_overdue_${vac.id}",
        title = "Vacina em atraso: ${vac.vaccineName}",
        body = "Dose ${vac.doseLabel} prevista para ${vac.scheduledDate.ifBlank { "${vac.targetAgeMonths} meses" }}. Confirme com o posto de vacinação.",
        dateLabel = vac.scheduledDate.ifBlank { "PAV" },
        severity = NotificationSeverity.URGENT,
        targetArea = "VACCINES",
      )
    }
    vaccines.filter { it.status == "UPCOMING" }.take(2).forEach { vac ->
      list += AppNotificationItem(
        id = "vac_upcoming_${vac.id}",
        title = "Próxima vacina: ${vac.vaccineName}",
        body = "${vac.doseLabel} recomendada aos ${vac.targetAgeMonths} meses.",
        dateLabel = vac.scheduledDate.ifBlank { "Agendada" },
        severity = NotificationSeverity.INFO,
        targetArea = "VACCINES",
      )
    }
    consultations.filter { DateUtils.isIsoDate(it.returnDate) && it.returnDate >= DateUtils.todayIso() }.take(2).forEach { c ->
      list += AppNotificationItem(
        id = "consult_ret_${c.id}",
        title = "Retorno médico: ${c.specialty}",
        body = "Reavaliação com ${c.doctorName} (${c.healthFacility}).",
        dateLabel = c.returnDate,
        severity = NotificationSeverity.INFO,
        targetArea = "RECORDS",
      )
    }
  }
  if (pending > 0) {
    list += AppNotificationItem(
      id = "offline_pending_$pending",
      title = "$pending alteração(ões) por enviar",
      body = if (signedIn) "Serão enviadas automaticamente quando houver ligação." else "Inicie sessão para guardar uma cópia na sua conta.",
      dateLabel = "Sincronização",
      severity = NotificationSeverity.SYNC,
      targetArea = "SYNC",
    )
  }
  return list
}

@Composable
private fun NoChildScreen(
  isProfessional: Boolean,
  onAddChild: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenSos: () -> Unit,
  onOpenPortal: () -> Unit,
) {
  Surface(Modifier.fillMaxSize()) {
    Column(
      Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(Icons.Default.ChildCare, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
      Text("Bem-vindo à caderneta digital", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
      Text(
        "Registe a primeira criança para começar. O calendário vacinal é gerado automaticamente a partir da data de nascimento.",
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
      )
      Button(onClick = onAddChild, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("Registar criança") }
      OutlinedButton(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Icon(Icons.Default.Person, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Conta e perfil")
      }
      if (isProfessional) {
        OutlinedButton(onClick = onOpenPortal, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("Abrir portal profissional") }
      }
      TextButton(onClick = onOpenSos) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyRed); Spacer(Modifier.width(6.dp)); Text("Emergência (SOS)")
      }
    }
  }
}

@Composable
private fun NoChildSosScreen(onClose: () -> Unit) {
  val platform = LocalPlatform.current
  Surface(Modifier.fillMaxSize(), color = EmergencyRed) {
    Column(
      Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text("Emergência", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = androidx.compose.ui.graphics.Color.White)
      Button(onClick = { platform.dial("112") }, modifier = Modifier.fillMaxWidth()) { Text("Ligar 112") }
      TextButton(onClick = onClose) { Text("Fechar", color = androidx.compose.ui.graphics.Color.White) }
    }
  }
}

@Composable
private fun AddChildDialog(repository: HealthRepository, onDismiss: () -> Unit) {
  var childName by remember { mutableStateOf("") }
  var birthDate by remember { mutableStateOf("") }
  var gender by remember { mutableStateOf("M") }
  var bloodType by remember { mutableStateOf("") }
  var allergies by remember { mutableStateOf("") }
  var healthCenter by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Adicionar filho / dependente", fontWeight = FontWeight.Bold) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(childName, { childName = it.take(120) }, label = { Text("Nome completo da criança") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(birthDate, { birthDate = it.take(10) }, label = { Text("Data de nascimento (AAAA-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = gender == "M", onClick = { gender = "M" }, label = { Text("Menino") })
          FilterChip(selected = gender == "F", onClick = { gender = "F" }, label = { Text("Menina") })
        }
        OutlinedTextField(bloodType, { bloodType = it.take(10) }, label = { Text("Grupo sanguíneo (se conhecido)") }, placeholder = { Text("Ex.: O+") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(allergies, { allergies = it.take(500) }, label = { Text("Alergias conhecidas") }, placeholder = { Text("Ex.: penicilina, ou deixe vazio") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(healthCenter, { healthCenter = it.take(150) }, label = { Text("Unidade de saúde de referência") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        repository.addChild(
          Child(fullName = childName, birthDate = birthDate, gender = gender, bloodType = bloodType, allergies = allergies, healthCenter = healthCenter),
        ).onSuccess { onDismiss() }.onFailure { error = it.message }
      }) { Text("Registar criança") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
  )
}

@Suppress("unused")
private val unusedJson = Json
