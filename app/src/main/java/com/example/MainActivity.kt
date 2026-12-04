package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import com.example.data.ai.configureAppCheck
import com.example.data.model.AppNotificationItem
import com.example.data.model.Child
import com.example.data.model.NotificationSeverity
import com.example.data.model.SeedDataAngola
import com.example.data.repository.ChildHealthRepository
import com.example.ui.auth.AuthGateScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.components.AppBottomNavBar
import com.example.ui.components.AppTopBar
import com.example.ui.components.MainNavTab
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.*
import com.example.ui.security.PinLockScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      MainApp()
    }
  }
}

@Composable
fun MainApp() {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val repository = remember { ChildHealthRepository(context) }
  val prefs = remember { context.getSharedPreferences("crescer_prefs", Context.MODE_PRIVATE) }

  // Splash, Onboarding & Localization State
  var showSplash by remember { mutableStateOf(true) }
  var hasSeenOnboarding by remember {
    mutableStateOf(prefs.getBoolean("has_seen_onboarding", false))
  }
  var selectedLanguage by remember {
    val savedCode = prefs.getString("selected_language", AppLanguage.PT.code) ?: AppLanguage.PT.code
    mutableStateOf(AppLanguage.entries.firstOrNull { it.code == savedCode } ?: AppLanguage.PT)
  }

  // Authentication State
  var firebaseUser by remember { mutableStateOf<FirebaseUser?>(FirebaseAuth.getInstance().currentUser) }
  var hasChosenOffline by remember { mutableStateOf(false) }

  // Listen to Auth State
  DisposableEffect(Unit) {
    val auth = FirebaseAuth.getInstance()
    val listener = FirebaseAuth.AuthStateListener { fAuth ->
      firebaseUser = fAuth.currentUser
    }
    auth.addAuthStateListener(listener)

    // Attempt silent auto-sign in
    val credentialManager = CredentialManager.create(context)
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = { user -> firebaseUser = user },
      onUnauthenticated = { /* stay in initial state */ },
      scope = coroutineScope
    )

    onDispose {
      auth.removeAuthStateListener(listener)
    }
  }

  // Sync Firestore listeners whenever auth UID changes
  LaunchedEffect(firebaseUser?.uid) {
    val uid = firebaseUser?.uid
    if (!uid.isNullOrBlank()) {
      repository.onUserSignedIn(uid)
    } else {
      repository.onUserSignedOut()
    }
  }

  // Security & PIN Lock State
  var isLocked by remember { mutableStateOf(true) }
  var currentPin by remember { mutableStateOf("1234") }
  var showSosScreen by remember { mutableStateOf(false) }
  var showUserProfileScreen by remember { mutableStateOf(false) }
  var showNotificationsScreen by remember { mutableStateOf(false) }
  var showAssistantScreen by remember { mutableStateOf(false) }
  var forceShowAuthGate by remember { mutableStateOf(false) }

  // Settings State
  var isReadingMode by remember { mutableStateOf(false) }
  var isHighContrast by remember { mutableStateOf(false) }
  var isWhiteLayout by remember { mutableStateOf(true) }
  var isDoctorMode by remember { mutableStateOf(false) }

  // Navigation State
  var currentTab by remember { mutableStateOf(MainNavTab.HOME) }
  var healthSubMode by remember { mutableStateOf(0) } // 0: Registos & Agenda, 1: Crescimento & Marcos
  var recordsInitialTab by remember { mutableStateOf(0) }
  var growthInitialTab by remember { mutableStateOf(0) }
  var moreInitialSection by remember { mutableStateOf(0) }
  var preselectedVaccineFilter by remember { mutableStateOf<String?>(null) }

  // Repository Data Observation
  val children by repository.children.collectAsState()
  val selectedChildId by repository.selectedChildId.collectAsState()
  val vaccinesMap by repository.vaccines.collectAsState()
  val growthRecordsMap by repository.growthRecords.collectAsState()
  val medicationsMap by repository.medications.collectAsState()
  val consultationsMap by repository.consultations.collectAsState()
  val clinicalExamsMap by repository.clinicalExams.collectAsState()
  val healthGoalsMap by repository.healthGoals.collectAsState()
  val doctors by repository.doctors.collectAsState()
  val shares by repository.shares.collectAsState()
  val diaryEntriesMap by repository.diaryEntries.collectAsState()
  val milestonesMap by repository.milestones.collectAsState()
  val babyRoutinesMap by repository.babyRoutines.collectAsState()
  val clinicalHistoryMap by repository.clinicalHistoryEvents.collectAsState()
  val attachmentsMap by repository.attachments.collectAsState()
  val directoryFacilities by repository.directoryFacilities.collectAsState()
  val favoriteFacilityIds by repository.favoriteFacilityIds.collectAsState()
  val userReferencePoint by repository.userReferencePoint.collectAsState()
  val userReferenceLabel by repository.userReferenceLabel.collectAsState()
  val activePlanTier by repository.activePlanTier.collectAsState()
  val isCloudSynced by repository.isCloudSynced.collectAsState()
  val profileSyncState by repository.profileSyncState.collectAsState()
  val growthSyncState by repository.growthSyncState.collectAsState()
  val activeRole by repository.activeRole.collectAsState()
  val pendingOfflineOpsCount by repository.pendingOfflineOpsCount.collectAsState()
  val readNotificationIds by repository.readNotificationIds.collectAsState()
  val consents by repository.consents.collectAsState()
  val auditLogs by repository.auditLogs.collectAsState()

  val currentChild = children.firstOrNull { it.id == selectedChildId } ?: SeedDataAngola.DEFAULT_CHILD_KAFUXI
  val childVaccines = vaccinesMap[currentChild.id] ?: emptyList()
  val childGrowth = growthRecordsMap[currentChild.id] ?: emptyList()
  val childMeds = medicationsMap[currentChild.id] ?: emptyList()
  val childConsultations = consultationsMap[currentChild.id] ?: emptyList()
  val childExams = clinicalExamsMap[currentChild.id] ?: emptyList()
  val childGoal = healthGoalsMap[currentChild.id] ?: com.example.data.model.HealthGoal(childId = currentChild.id)
  val childDiaryEntries = diaryEntriesMap[currentChild.id] ?: emptyList()
  val childMilestones = milestonesMap[currentChild.id] ?: SeedDataAngola.getDevelopmentalMilestones(currentChild.id)
  val childBabyRoutines = babyRoutinesMap[currentChild.id] ?: SeedDataAngola.getBabyRoutineEntries(currentChild.id)
  val childHistoryEvents = clinicalHistoryMap[currentChild.id] ?: SeedDataAngola.getClinicalHistoryEvents(currentChild.id)
  val childAttachments = attachmentsMap[currentChild.id] ?: emptyList()

  val childNotifications = remember(currentChild.id, childVaccines, childConsultations, pendingOfflineOpsCount) {
    val list = mutableListOf<AppNotificationItem>()
    childVaccines.filter { it.status == "OVERDUE" }.forEach { vac ->
      list.add(
        AppNotificationItem(
          id = "vac_overdue_${vac.id}",
          title = "Vacina em atraso: ${vac.vaccineName}",
          body = "Dose ${vac.doseLabel} prevista para ${vac.scheduledDate.ifBlank { "${vac.targetAgeMonths} meses" }}. Regularize no Cartão de Saúde.",
          dateLabel = vac.scheduledDate.ifBlank { "PAV Angola" },
          severity = NotificationSeverity.URGENT,
          targetArea = "VACCINES"
        )
      )
    }
    childVaccines.filter { it.status == "UPCOMING" }.take(2).forEach { vac ->
      list.add(
        AppNotificationItem(
          id = "vac_upcoming_${vac.id}",
          title = "Próxima vacina: ${vac.vaccineName}",
          body = "${vac.doseLabel} recomendada aos ${vac.targetAgeMonths} meses.",
          dateLabel = vac.scheduledDate.ifBlank { "Agendada" },
          severity = NotificationSeverity.INFO,
          targetArea = "VACCINES"
        )
      )
    }
    childConsultations.filter { it.returnDate.isNotBlank() && it.returnDate != "Conforme necessidade" }.take(2).forEach { c ->
      list.add(
        AppNotificationItem(
          id = "consult_ret_${c.id}",
          title = "Retorno médico: ${c.specialty}",
          body = "Reavaliação com ${c.doctorName} (${c.healthFacility}).",
          dateLabel = c.returnDate,
          severity = NotificationSeverity.INFO,
          targetArea = "RECORDS"
        )
      )
    }
    if (pendingOfflineOpsCount > 0) {
      list.add(
        AppNotificationItem(
          id = "offline_pending_$pendingOfflineOpsCount",
          title = "$pendingOfflineOpsCount alteração(ões) pendente(s) offline",
          body = "Inicie sessão na conta dos pais para sincronizar os dados locais do Room com o Cloud Firestore.",
          dateLabel = "Sincronização Offline",
          severity = NotificationSeverity.SYNC,
          targetArea = "SYNC"
        )
      )
    }
    list
  }
  val unreadNotificationsCount = childNotifications.count { it.id !in readNotificationIds }

  var showAddChildDialog by remember { mutableStateOf(false) }

  CompositionLocalProvider(LocalAppStrings provides stringsFor(selectedLanguage)) {
    MyApplicationTheme(highContrast = isHighContrast, pureWhiteLayout = isWhiteLayout) {
      // 1. SOS Emergency Screen (Highest Priority, works on top of everything including lock screen!)
      if (showSosScreen) {
        BackHandler { showSosScreen = false }
        EmergencySosScreen(
          child = currentChild,
          activeMedications = childMeds.filter { it.active },
          onClose = { showSosScreen = false }
        )
        return@MyApplicationTheme
      }

      // 1.2. Splash Screen
      if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return@MyApplicationTheme
      }

      // 1.5. Onboarding Screen
      if (!hasSeenOnboarding) {
        OnboardingScreen(
          selectedLanguage = selectedLanguage,
          onSelectLanguage = { lang ->
            selectedLanguage = lang
            prefs.edit().putString("selected_language", lang.code).apply()
          },
          onComplete = {
            hasSeenOnboarding = true
            prefs.edit().putBoolean("has_seen_onboarding", true).apply()
          }
        )
        return@MyApplicationTheme
      }

      // 2. Authentication Gate: If neither signed in nor chose offline mode (or requested from Profile)
      if ((firebaseUser == null && !hasChosenOffline) || (forceShowAuthGate && firebaseUser == null)) {
        BackHandler(enabled = forceShowAuthGate) { forceShowAuthGate = false }
        AuthGateScreen(
          onContinueOffline = {
            hasChosenOffline = true
            forceShowAuthGate = false
          },
          onAuthSuccess = { user ->
            firebaseUser = user
            forceShowAuthGate = false
          }
        )
        return@MyApplicationTheme
      }

      // 3. PIN Lock Screen: Requires 4-digit PIN unlock
      if (isLocked) {
        PinLockScreen(
          currentPin = currentPin,
          onUnlocked = { isLocked = false },
          onOpenSosEmergency = { showSosScreen = true }
        )
        return@MyApplicationTheme
      }

    // 3.2. User Profile & Child Firestore Registration Screen
    if (showUserProfileScreen) {
      UserProfileScreen(
        firebaseUser = firebaseUser,
        currentChild = currentChild,
        allChildren = children,
        profileSyncState = profileSyncState,
        onBack = { showUserProfileScreen = false },
        onSelectChild = { repository.selectChild(it) },
        onRegisterChildInFirestore = { childToSave -> repository.registerChildInFirestore(childToSave) },
        onEditChild = { repository.updateChild(it) },
        onDeleteChild = { repository.deleteChild(it) },
        onBeforeSignOut = { repository.onUserSignedOut() },
        onSignedOut = {
          firebaseUser = null
          hasChosenOffline = false
          showUserProfileScreen = false
        },
        onAuthSuccess = { user -> firebaseUser = user },
        onOpenEmailAuth = { forceShowAuthGate = true }
      )
      return@MyApplicationTheme
    }

      // 3.3. Notifications & Reminders Screen
      if (showNotificationsScreen) {
        NotificationsScreen(
          child = currentChild,
          notifications = childNotifications,
          readIds = readNotificationIds,
          onBack = { showNotificationsScreen = false },
          onMarkRead = { repository.markNotificationRead(it) },
          onMarkAllRead = { repository.markAllNotificationsRead(it) },
          onNavigateTab = { currentTab = it },
          onOpenUserProfile = { showUserProfileScreen = true }
        )
        return@MyApplicationTheme
      }

      // 3.5. Professional Doctor / Nurse / Guardian View Mode
      if (isDoctorMode) {
        DoctorModeScreen(
          child = currentChild,
          allChildren = children,
          consultations = childConsultations,
          vaccines = childVaccines,
          diaryEntries = childDiaryEntries,
          growthRecords = childGrowth,
          exams = childExams,
          medications = childMeds,
          onSelectChild = { repository.selectChild(it) },
          onAddConsultation = { repository.addConsultation(currentChild.id, it) },
          onAddGrowthRecord = { w, h, head, notes -> repository.addGrowthRecord(currentChild.id, w, h, head, notes) },
          onAddMedication = { repository.addMedication(currentChild.id, it) },
          onAddExam = { repository.addExam(currentChild.id, it) },
          onUpdateVaccine = { vacId, status, lot, post, vaccinator, date ->
            repository.updateVaccineStatus(currentChild.id, vacId, status, lot, post, vaccinator, date)
          },
          onExitDoctorMode = { isDoctorMode = false },
          activeRole = activeRole,
          onSwitchRole = { repository.setUserRole(it) }
        )
        return@MyApplicationTheme
      }

      // 3.7. Crescer+ Assistente (IA) Overlay
      if (showAssistantScreen) {
        val childContextSummary = remember(
          currentChild.id, childVaccines, childGrowth, childMeds, childConsultations, childHistoryEvents, childMilestones
        ) {
          repository.buildAssistantChildContext(currentChild.id)
        }
        AssistantScreen(
          child = currentChild,
          childContextSummary = childContextSummary,
          language = selectedLanguage,
          onBack = { showAssistantScreen = false },
          onOpenSos = { showSosScreen = true }
        )
        return@MyApplicationTheme
      }

      // 4. Main App Scaffold with TopBar, BottomBar, and Tabs
      BackHandler(enabled = currentTab != MainNavTab.HOME) {
        currentTab = MainNavTab.HOME
      }

      Scaffold(
        topBar = {
          AppTopBar(
            currentChild = currentChild,
            allChildren = children,
            isReadingMode = isReadingMode,
            isCloudSynced = isCloudSynced || firebaseUser != null,
            onToggleReadingMode = { isReadingMode = !isReadingMode },
            onSelectChild = { repository.selectChild(it) },
            onAddNewChild = { if (activeRole.canRegisterChild) showAddChildDialog = true },
            onLockScreen = { isLocked = true },
            onOpenSos = { showSosScreen = true },
            onOpenDoctorMode = { isDoctorMode = true },
            onOpenUserProfile = { showUserProfileScreen = true },
            activeRole = activeRole,
            unreadNotificationsCount = unreadNotificationsCount,
            onOpenNotifications = { showNotificationsScreen = true },
            onOpenAssistant = { showAssistantScreen = true }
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
            }
          )
        }
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        ) {
          when (currentTab) {
            MainNavTab.HOME -> HomeScreen(
              child = currentChild,
              allChildren = children,
              vaccines = childVaccines,
              medications = childMeds,
              consultations = childConsultations,
              isReadingMode = isReadingMode,
              onSelectChild = { repository.selectChild(it) },
              onAddNewChild = { if (activeRole.canRegisterChild) showAddChildDialog = true },
              onEditChild = { repository.updateChild(it) },
              onDeleteChild = { repository.deleteChild(it) },
              onNavigateTab = { currentTab = it },
              onOpenSos = { showSosScreen = true },
              onMarkMedTaken = { medId -> repository.markMedicationTaken(currentChild.id, medId) },
              onPostponeMed = { medId -> repository.postponeMedication(currentChild.id, medId) },
              onOpenDoctorMode = { isDoctorMode = true },
              onOpenUserProfile = { showUserProfileScreen = true },
              parentDisplayName = firebaseUser?.displayName ?: firebaseUser?.email?.substringBefore("@") ?: "",
              activeRole = activeRole,
              unreadNotificationsCount = unreadNotificationsCount,
              pendingOfflineCount = pendingOfflineOpsCount,
              onOpenNotifications = { showNotificationsScreen = true },
              onOpenAssistant = { showAssistantScreen = true },
              onOpenTimeline = {
                healthSubMode = 0
                recordsInitialTab = 5
                currentTab = MainNavTab.HEALTH
              },
              onOpenMilestones = {
                healthSubMode = 1
                growthInitialTab = 1
                currentTab = MainNavTab.HEALTH
              },
              onOpenDirectory = {
                preselectedVaccineFilter = null
                currentTab = MainNavTab.FACILITIES
              },
              onOpenRecords = {
                healthSubMode = 0
                recordsInitialTab = 0
                currentTab = MainNavTab.HEALTH
              },
              onOpenGrowth = {
                healthSubMode = 1
                growthInitialTab = 0
                currentTab = MainNavTab.HEALTH
              },
              onFindVaccineFacilities = { vaccineCode ->
                preselectedVaccineFilter = vaccineCode
                currentTab = MainNavTab.FACILITIES
              }
            )

            MainNavTab.VACCINES -> VaccinationScreen(
              child = currentChild,
              vaccines = childVaccines,
              diaryEntries = childDiaryEntries,
              growthRecords = childGrowth,
              isReadingMode = isReadingMode,
              onUpdateVaccine = { vacId, status, lot, post, vaccinator, date, manufacturer ->
                repository.updateVaccineStatus(currentChild.id, vacId, status, lot, post, vaccinator, date, manufacturer)
              },
              onAddDiaryEntry = { vId, vName, date, time, temp, symptoms, severity, action, notes ->
                repository.addDiaryEntry(currentChild.id, vId, vName, date, time, temp, symptoms, severity, action, notes)
              },
              onDeleteDiaryEntry = { entryId ->
                repository.deleteDiaryEntry(currentChild.id, entryId)
              },
              onFindVaccineFacilities = { vaccineCode ->
                preselectedVaccineFilter = vaccineCode
                currentTab = MainNavTab.FACILITIES
              }
            )

            MainNavTab.HEALTH -> Column(modifier = Modifier.fillMaxSize()) {
              Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  FilterChip(
                    selected = healthSubMode == 0,
                    onClick = { healthSubMode = 0 },
                    label = { Text("Registos & Agenda", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                  )
                  FilterChip(
                    selected = healthSubMode == 1,
                    onClick = { healthSubMode = 1 },
                    label = { Text("Crescimento & Marcos", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    modifier = Modifier.weight(1f)
                  )
                }
              }

              Box(modifier = Modifier.weight(1f)) {
                if (healthSubMode == 0) {
                  ClinicalRecordsHubScreen(
                    child = currentChild,
                    consultations = childConsultations,
                    medications = childMeds,
                    vaccines = childVaccines,
                    exams = childExams,
                    diaryEntries = childDiaryEntries,
                    growthRecords = childGrowth,
                    isReadingMode = isReadingMode,
                    onAddConsultation = { repository.addConsultation(currentChild.id, it) },
                    onAddExam = { repository.addExam(currentChild.id, it) },
                    onMarkMedTaken = { repository.markMedicationTaken(currentChild.id, it) },
                    onPostponeMed = { repository.postponeMedication(currentChild.id, it) },
                    onAddDiaryEntry = { vId, vName, date, time, temp, symptoms, severity, action, notes ->
                      repository.addDiaryEntry(currentChild.id, vId, vName, date, time, temp, symptoms, severity, action, notes)
                    },
                    onDeleteDiaryEntry = { entryId ->
                      repository.deleteDiaryEntry(currentChild.id, entryId)
                    },
                    onOpenDoctorMode = { isDoctorMode = true },
                    activeRole = activeRole,
                    milestones = childMilestones,
                    historyEvents = childHistoryEvents,
                    babyRoutines = childBabyRoutines,
                    attachments = childAttachments,
                    onAddHistoryEvent = { ev -> repository.addClinicalHistoryEvent(currentChild.id, ev) },
                    onDeleteHistoryEvent = { evId -> repository.deleteClinicalHistoryEvent(currentChild.id, evId) },
                    onAddAttachment = { att -> repository.addAttachment(currentChild.id, att) },
                    onDeleteAttachment = { attId -> repository.deleteAttachment(currentChild.id, attId) },
                    onOpenAssistant = { showAssistantScreen = true },
                    initialSubTab = recordsInitialTab
                  )
                } else {
                  GrowthScreen(
                    child = currentChild,
                    records = childGrowth,
                    isReadingMode = isReadingMode,
                    growthSyncState = growthSyncState,
                    isSignedIn = firebaseUser != null,
                    onRefreshFromFirestore = { repository.fetchGrowthHistoryFromFirestore(currentChild.id) },
                    onAddMeasurementToFirestore = { date, age, w, h, head, notes ->
                      repository.addGrowthRecordToFirestore(currentChild.id, date, age, w, h, head, notes)
                    },
                    milestones = childMilestones,
                    babyRoutines = childBabyRoutines,
                    onToggleMilestone = { mId, achieved, notes ->
                      repository.toggleMilestoneAchieved(currentChild.id, mId, achieved, notes)
                    },
                    onAddMilestone = { m -> repository.addMilestone(currentChild.id, m) },
                    onAddBabyRoutine = { entry -> repository.addBabyRoutineEntry(currentChild.id, entry) },
                    onDeleteBabyRoutine = { eId -> repository.deleteBabyRoutineEntry(currentChild.id, eId) },
                    initialSection = growthInitialTab
                  )
                }
              }
            }

            MainNavTab.FACILITIES -> UnidadesScreen(
              child = currentChild,
              vaccines = childVaccines,
              facilities = directoryFacilities,
              favoriteIds = favoriteFacilityIds,
              userReferencePoint = userReferencePoint,
              userReferenceLabel = userReferenceLabel,
              activeRole = activeRole,
              isReadingMode = isReadingMode,
              initialVaccineFilter = preselectedVaccineFilter,
              onClearInitialVaccineFilter = { preselectedVaccineFilter = null },
              onToggleFavorite = { facId -> repository.toggleFavoriteFacility(facId) },
              onSetGeoReference = { label, lat, lng -> repository.setUserGeoReference(label, lat, lng) },
              onAddFacility = { fac -> repository.addDirectoryFacility(fac) },
              onReportIncorrectInfo = { fId, fName, field, details ->
                repository.submitFacilityCorrectionReport(fId, fName, field, details)
              },
              onUpdateVerificationStatus = { fId, status, note ->
                repository.updateFacilityVerificationStatus(fId, status, note)
              }
            )

            MainNavTab.MORE -> MoreHubScreen(
              child = currentChild,
              allChildren = children,
              healthGoal = childGoal,
              doctors = doctors,
              shares = shares,
              currentPin = currentPin,
              isHighContrast = isHighContrast,
              onToggleHighContrast = { isHighContrast = it },
              isWhiteLayout = isWhiteLayout,
              onToggleWhiteLayout = { isWhiteLayout = it },
              onChangePin = { currentPin = it },
              onAddWater = { repository.addWater(currentChild.id, it) },
              onAddPlayMinutes = { repository.addPlayMinutes(currentChild.id, it) },
              onCreateShare = { doc, mod, dur -> repository.createShare(currentChild.id, doc, mod, dur) },
              onRevokeShare = { repository.revokeShare(it) },
              onAddDoctor = { repository.addDoctor(it) },
              onResetDemoData = {
                repository.selectChild(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id)
              },
              onOpenDoctorMode = { isDoctorMode = true },
              onEditChild = { repository.updateChild(it) },
              onDeleteChild = { repository.deleteChild(it) },
              onOpenUserProfile = { showUserProfileScreen = true },
              activeRole = activeRole,
              onChangeRole = { repository.setUserRole(it) },
              consents = consents,
              onToggleConsent = { id, granted -> repository.toggleConsent(id, granted) },
              auditLogs = auditLogs,
              pendingOfflineOpsCount = pendingOfflineOpsCount,
              isSignedIn = firebaseUser != null,
              onSyncOfflineNow = { repository.syncPendingOfflineChanges() },
              selectedLanguage = selectedLanguage,
              onChangeLanguage = { lang ->
                selectedLanguage = lang
                prefs.edit().putString("selected_language", lang.code).apply()
              },
              onReplayOnboarding = {
                hasSeenOnboarding = false
                prefs.edit().putBoolean("has_seen_onboarding", false).apply()
              },
              directoryFacilities = directoryFacilities,
              onAddFacility = { fac -> repository.addDirectoryFacility(fac) },
              activePlanTier = activePlanTier,
              onSelectPlanTier = { tier -> repository.selectPlanTier(tier) },
              onOpenAssistant = { showAssistantScreen = true },
              onOpenUnidadesTab = {
                preselectedVaccineFilter = null
                currentTab = MainNavTab.FACILITIES
              },
              initialSection = moreInitialSection
            )
          }
        }
      }

    // Add New Child Dialog
    if (showAddChildDialog) {
      var childName by remember { mutableStateOf("") }
      var birthDate by remember { mutableStateOf("2026-01-10") }
      var gender by remember { mutableStateOf("M") }
      var bloodType by remember { mutableStateOf("O+") }
      var allergies by remember { mutableStateOf("Nenhuma conhecida") }
      var healthCenter by remember { mutableStateOf("Centro de Saúde do Rangel") }

      AlertDialog(
        onDismissRequest = { showAddChildDialog = false },
        title = { Text("Adicionar Novo Filho / Dependente", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = childName,
              onValueChange = { childName = it },
              label = { Text("Nome Completo da Criança") },
              placeholder = { Text("Ex: Paulo Paulo") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = birthDate,
              onValueChange = { birthDate = it },
              label = { Text("Data de Nascimento (AAAA-MM-DD)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = gender == "M",
                onClick = { gender = "M" },
                label = { Text("Menino (M)") }
              )
              FilterChip(
                selected = gender == "F",
                onClick = { gender = "F" },
                label = { Text("Menina (F)") }
              )
            }
            OutlinedTextField(
              value = bloodType,
              onValueChange = { bloodType = it },
              label = { Text("Grupo Sanguíneo") },
              placeholder = { Text("Ex: O+, A+, B+, AB+") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = allergies,
              onValueChange = { allergies = it },
              label = { Text("Alergias Conhecidas") },
              placeholder = { Text("Ex: Penicilina, Amoxicilina, ou Nenhuma") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = healthCenter,
              onValueChange = { healthCenter = it },
              label = { Text("Centro de Saúde") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (childName.isNotBlank()) {
                val newChild = Child(
                  id = UUID.randomUUID().toString(),
                  fullName = childName,
                  birthDate = birthDate,
                  gender = gender,
                  bloodType = bloodType,
                  allergies = allergies,
                  healthCenter = healthCenter
                )
                repository.addChild(newChild)
                showAddChildDialog = false
              }
            }
          ) {
            Text("Registar Criança")
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddChildDialog = false }) {
            Text("Cancelar")
          }
        }
      )
    }
    }
  }
}
