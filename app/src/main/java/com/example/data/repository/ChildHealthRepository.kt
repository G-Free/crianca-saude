package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.example.data.local.AppRoomDatabase
import com.example.data.local.ChildProfileDao
import com.example.data.local.VaccineDao
import com.example.data.local.VaccineEntity
import com.example.data.local.ClinicalDiaryDao
import com.example.data.local.ClinicalDiaryEntity
import com.example.data.local.ConsultationDao
import com.example.data.local.ConsultationEntity
import com.example.data.local.GrowthRecordDao
import com.example.data.local.GrowthRecordEntity
import com.example.data.local.ClinicalExamDao
import com.example.data.local.ClinicalExamEntity
import com.example.data.local.toDomainChild
import com.example.data.local.toProfileEntity
import com.example.data.local.toDomainVaccine
import com.example.data.local.toVaccineEntity
import com.example.data.local.toDomainEntry
import com.example.data.local.toDiaryEntity
import com.example.data.local.toDomainConsultation
import com.example.data.local.toConsultationEntity
import com.example.data.local.toDomainGrowth
import com.example.data.local.toGrowthEntity
import com.example.data.local.toDomainExam
import com.example.data.local.toExamEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(exception: Exception, operationType: OperationType, path: String?): String {
  val auth = FirebaseAuth.getInstance()
  val currentUser = auth.currentUser

  val providerInfoList = currentUser?.providerData?.map { provider ->
    JSONObject().apply {
      put("providerId", provider.providerId)
      put("email", provider.email)
    }
  } ?: emptyList()

  val authInfoJson = JSONObject().apply {
    put("userId", currentUser?.uid)
    put("email", currentUser?.email)
    put("emailVerified", currentUser?.isEmailVerified)
    put("tenantId", currentUser?.tenantId)
    put("providerInfo", JSONArray(providerInfoList))
  }

  val errorInfoJson = JSONObject().apply {
    put("error", exception.message ?: exception.toString())
    put("operationType", operationType.value)
    put("path", path)
    put("authInfo", authInfoJson)
  }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

sealed class FirestoreSyncState {
  data object Idle : FirestoreSyncState()
  data object Loading : FirestoreSyncState()
  data class Synced(val count: Int, val label: String = "Sincronizado com Firestore") : FirestoreSyncState()
  data class Offline(val count: Int, val label: String = "Modo Offline (Room Local)") : FirestoreSyncState()
  data class Error(val message: String) : FirestoreSyncState()
}

class ChildHealthRepository(
  private val context: Context,
  private val firestore: FirebaseFirestore,
  private val roomProfileDao: ChildProfileDao = AppRoomDatabase.getDatabase(context).childProfileDao(),
  private val vaccineDao: VaccineDao = AppRoomDatabase.getDatabase(context).vaccineDao(),
  private val clinicalDiaryDao: ClinicalDiaryDao = AppRoomDatabase.getDatabase(context).clinicalDiaryDao(),
  private val consultationDao: ConsultationDao = AppRoomDatabase.getDatabase(context).consultationDao(),
  private val growthRecordDao: GrowthRecordDao = AppRoomDatabase.getDatabase(context).growthRecordDao(),
  private val clinicalExamDao: ClinicalExamDao = AppRoomDatabase.getDatabase(context).clinicalExamDao()
) {
  constructor(context: Context) : this(
    context = context.applicationContext,
    firestore = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    roomProfileDao = AppRoomDatabase.getDatabase(context.applicationContext).childProfileDao(),
    vaccineDao = AppRoomDatabase.getDatabase(context.applicationContext).vaccineDao(),
    clinicalDiaryDao = AppRoomDatabase.getDatabase(context.applicationContext).clinicalDiaryDao(),
    consultationDao = AppRoomDatabase.getDatabase(context.applicationContext).consultationDao(),
    growthRecordDao = AppRoomDatabase.getDatabase(context.applicationContext).growthRecordDao(),
    clinicalExamDao = AppRoomDatabase.getDatabase(context.applicationContext).clinicalExamDao()
  )

  private val auth: FirebaseAuth = FirebaseAuth.getInstance()
  private val repositoryScope = CoroutineScope(Dispatchers.IO)

  // In-memory & Room offline-first state collections
  private val _children = MutableStateFlow<List<Child>>(
    listOf(SeedDataAngola.DEFAULT_CHILD_KAFUXI, SeedDataAngola.DEFAULT_CHILD_NZOLA)
  )
  val children: StateFlow<List<Child>> = _children.asStateFlow()

  init {
    // Seed and observe Room database for child profiles
    repositoryScope.launch {
      try {
        if (roomProfileDao.getCount() == 0) {
          roomProfileDao.insertProfile(SeedDataAngola.DEFAULT_CHILD_KAFUXI.toProfileEntity())
          roomProfileDao.insertProfile(SeedDataAngola.DEFAULT_CHILD_NZOLA.toProfileEntity())
        }
        roomProfileDao.getAllProfilesFlow().collect { profileEntities ->
          if (profileEntities.isNotEmpty()) {
            _children.value = profileEntities.map { it.toDomainChild() }
          }
        }
      } catch (e: Exception) {
        Log.w("Room", "Room profile initialization: ${e.message}")
      }
    }

    // Seed and observe Room database for vaccination schedules
    repositoryScope.launch {
      try {
        if (vaccineDao.getTotalCount() == 0) {
          val kafuxiVaccines = SeedDataAngola.getPavAngolaSchedule(
            SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
            SeedDataAngola.DEFAULT_CHILD_KAFUXI.birthDate
          ).map { it.toVaccineEntity() }
          val nzolaVaccines = SeedDataAngola.getPavAngolaSchedule(
            SeedDataAngola.DEFAULT_CHILD_NZOLA.id,
            SeedDataAngola.DEFAULT_CHILD_NZOLA.birthDate
          ).map { it.toVaccineEntity() }
          vaccineDao.insertVaccines(kafuxiVaccines + nzolaVaccines)
        }
        vaccineDao.getAllVaccinesFlow().collect { vaccineEntities ->
          if (vaccineEntities.isNotEmpty()) {
            val grouped = vaccineEntities.groupBy { it.childId }
              .mapValues { entry -> entry.value.map { it.toDomainVaccine() } }
            _vaccines.value = grouped
          }
        }
      } catch (e: Exception) {
        Log.w("Room", "Room vaccination schedule initialization: ${e.message}")
      }
    }

    // Seed and observe Room database for post-vaccine clinical diary entries
    repositoryScope.launch {
      try {
        if (clinicalDiaryDao.getTotalCount() == 0) {
          val sampleEntries = listOf(
            ClinicalDiaryEntity(
              id = "diary-pentavalente-1",
              childId = SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
              vaccineId = "vac-penta1-${SeedDataAngola.DEFAULT_CHILD_KAFUXI.id}",
              vaccineName = "Pentavalente (DTP-HepB-Hib) - 1ª Dose",
              date = "2024-09-16",
              time = "18:30",
              temperature = 37.9,
              symptomsString = "Febre baixa (37.9 ºC)|Dor e sensibilidade na coxa|Irritabilidade e choro",
              severity = "LEVE",
              actionTaken = "Compressa fria na coxa esquerda e Paracetamol infantil (10 gotas) conforme prescrição",
              notes = "Febre cedeu 3 horas após a medicação. Criança amamentada normalmente."
            ),
            ClinicalDiaryEntity(
              id = "diary-pneumo-1",
              childId = SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
              vaccineId = "vac-pneumo1-${SeedDataAngola.DEFAULT_CHILD_KAFUXI.id}",
              vaccineName = "Pneumocócica Conjugada (PCV13) - 1ª Dose",
              date = "2024-09-17",
              time = "09:15",
              temperature = 36.7,
              symptomsString = "Ligeiro inchaço local no ponto de aplicação",
              severity = "LEVE",
              actionTaken = "Compressa morna suave no banho da manhã",
              notes = "Sem febre, comportamento calmo e boa disposição."
            )
          )
          clinicalDiaryDao.insertEntries(sampleEntries)
        }
        clinicalDiaryDao.getAllDiaryFlow().collect { diaryEntities ->
          val grouped = diaryEntities.groupBy { it.childId }
            .mapValues { entry -> entry.value.map { it.toDomainEntry() } }
          _diaryEntries.value = grouped
        }
      } catch (e: Exception) {
        Log.w("Room", "Room clinical diary initialization: ${e.message}")
      }
    }

    // Seed and observe Room database for consultations
    repositoryScope.launch {
      try {
        if (consultationDao.getTotalCount() == 0) {
          val kCons = SeedDataAngola.getConsultations(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id).map { it.toConsultationEntity() }
          val nCons = SeedDataAngola.getConsultations(SeedDataAngola.DEFAULT_CHILD_NZOLA.id).map { it.toConsultationEntity() }
          consultationDao.insertConsultations(kCons + nCons)
        }
        consultationDao.getAllConsultationsFlow().collect { entities ->
          if (entities.isNotEmpty()) {
            val grouped = entities.groupBy { it.childId }
              .mapValues { entry -> entry.value.map { it.toDomainConsultation() } }
            _consultations.value = grouped
          }
        }
      } catch (e: Exception) {
        Log.w("Room", "Room consultations initialization: ${e.message}")
      }
    }

    // Seed and observe Room database for growth records
    repositoryScope.launch {
      try {
        if (growthRecordDao.getTotalCount() == 0) {
          val kGrowth = SeedDataAngola.getGrowthRecords(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id).map { it.toGrowthEntity() }
          val nGrowth = SeedDataAngola.getGrowthRecords(SeedDataAngola.DEFAULT_CHILD_NZOLA.id).map { it.toGrowthEntity() }
          growthRecordDao.insertGrowthRecords(kGrowth + nGrowth)
        }
        growthRecordDao.getAllGrowthRecordsFlow().collect { entities ->
          if (entities.isNotEmpty()) {
            val grouped = entities.groupBy { it.childId }
              .mapValues { entry -> entry.value.map { it.toDomainGrowth() } }
            _growthRecords.value = grouped
          }
        }
      } catch (e: Exception) {
        Log.w("Room", "Room growth records initialization: ${e.message}")
      }
    }

    // Seed and observe Room database for clinical exams
    repositoryScope.launch {
      try {
        if (clinicalExamDao.getTotalCount() == 0) {
          val kExams = SeedDataAngola.getClinicalExams(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id).map { it.toExamEntity() }
          val nExams = SeedDataAngola.getClinicalExams(SeedDataAngola.DEFAULT_CHILD_NZOLA.id).map { it.toExamEntity() }
          clinicalExamDao.insertExams(kExams + nExams)
        }
        clinicalExamDao.getAllExamsFlow().collect { entities ->
          if (entities.isNotEmpty()) {
            val grouped = entities.groupBy { it.childId }
              .mapValues { entry -> entry.value.map { it.toDomainExam() } }
            _clinicalExams.value = grouped
          }
        }
      } catch (e: Exception) {
        Log.w("Room", "Room clinical exams initialization: ${e.message}")
      }
    }
  }

  private val _diaryEntries = MutableStateFlow<Map<String, List<ClinicalDiaryEntry>>>(emptyMap())
  val diaryEntries: StateFlow<Map<String, List<ClinicalDiaryEntry>>> = _diaryEntries.asStateFlow()

  private val _selectedChildId = MutableStateFlow(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id)
  val selectedChildId: StateFlow<String> = _selectedChildId.asStateFlow()

  private val _vaccines = MutableStateFlow<Map<String, List<VaccineRecord>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getPavAngolaSchedule(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getPavAngolaSchedule(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val vaccines: StateFlow<Map<String, List<VaccineRecord>>> = _vaccines.asStateFlow()

  private val _growthRecords = MutableStateFlow<Map<String, List<GrowthRecord>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getGrowthRecords(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getGrowthRecords(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val growthRecords: StateFlow<Map<String, List<GrowthRecord>>> = _growthRecords.asStateFlow()

  private val _medications = MutableStateFlow<Map<String, List<Medication>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getMedications(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getMedications(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val medications: StateFlow<Map<String, List<Medication>>> = _medications.asStateFlow()

  private val _consultations = MutableStateFlow<Map<String, List<Consultation>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getConsultations(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getConsultations(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val consultations: StateFlow<Map<String, List<Consultation>>> = _consultations.asStateFlow()

  private val _clinicalExams = MutableStateFlow<Map<String, List<ClinicalExam>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getClinicalExams(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getClinicalExams(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val clinicalExams: StateFlow<Map<String, List<ClinicalExam>>> = _clinicalExams.asStateFlow()

  private val _healthGoals = MutableStateFlow<Map<String, HealthGoal>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to HealthGoal(
        childId = SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
        hydrationTargetMl = 1200,
        hydrationCurrentMl = 800,
        activityTargetMinutes = 60,
        activityCurrentMinutes = 45,
        streakDays = 6
      ),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to HealthGoal(
        childId = SeedDataAngola.DEFAULT_CHILD_NZOLA.id,
        hydrationTargetMl = 800,
        hydrationCurrentMl = 600,
        activityTargetMinutes = 45,
        activityCurrentMinutes = 30,
        streakDays = 3
      )
    )
  )
  val healthGoals: StateFlow<Map<String, HealthGoal>> = _healthGoals.asStateFlow()

  private val _doctors = MutableStateFlow(SeedDataAngola.DOCTOR_CONTACTS)
  val doctors: StateFlow<List<DoctorContact>> = _doctors.asStateFlow()

  private val _shares = MutableStateFlow<List<AccessShare>>(
    listOf(
      AccessShare(
        id = "share-1",
        childId = SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
        professionalTitle = "Dra. Teresa de Carvalho (Pediatra)",
        allowedModules = "vacinas,crescimento,consultas,medicacao,emergencia",
        durationLabel = "24 horas",
        validUntil = "Hoje, 23:59",
        active = true,
        tokenCode = "CS-8924"
      )
    )
  )
  val shares: StateFlow<List<AccessShare>> = _shares.asStateFlow()

  private val _isCloudSynced = MutableStateFlow(false)
  val isCloudSynced: StateFlow<Boolean> = _isCloudSynced.asStateFlow()

  private val _profileSyncState = MutableStateFlow<FirestoreSyncState>(FirestoreSyncState.Idle)
  val profileSyncState: StateFlow<FirestoreSyncState> = _profileSyncState.asStateFlow()

  private val _growthSyncState = MutableStateFlow<FirestoreSyncState>(FirestoreSyncState.Idle)
  val growthSyncState: StateFlow<FirestoreSyncState> = _growthSyncState.asStateFlow()

  private val _activeRole = MutableStateFlow(UserRole.PARENT)
  val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

  private val _pendingOfflineOpsCount = MutableStateFlow(0)
  val pendingOfflineOpsCount: StateFlow<Int> = _pendingOfflineOpsCount.asStateFlow()

  private val _readNotificationIds = MutableStateFlow<Set<String>>(emptySet())
  val readNotificationIds: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()

  private val _consents = MutableStateFlow(
    listOf(
      ConsentSetting(
        id = "consent_cloud_sync",
        title = "Sincronização Segura na Nuvem (Firestore)",
        description = "Permite guardar e sincronizar perfis, vacinas e curvas de crescimento na sua conta protegida.",
        granted = true,
        updatedAtLabel = "Ativo por padrão"
      ),
      ConsentSetting(
        id = "consent_clinical_share",
        title = "Partilha Temporária com Profissionais de Saúde",
        description = "Autoriza a geração de códigos temporários para médicos pediatras e enfermeiros consultarem registos.",
        granted = true,
        updatedAtLabel = "Controlado pelos pais"
      ),
      ConsentSetting(
        id = "consent_vaccine_alerts",
        title = "Lembretes de Vacinação e Consultas (PAV)",
        description = "Exibe alertas preventivos sobre doses previstas, em atraso e datas de retorno médico.",
        granted = true,
        updatedAtLabel = "Ativo"
      ),
      ConsentSetting(
        id = "consent_audit_trail",
        title = "Registo de Auditoria e Autoria Clínica",
        description = "Regista data, hora e perfil responsável por alterações clínicas nos registos da criança.",
        granted = true,
        updatedAtLabel = "Obrigatório para integridade"
      )
    )
  )
  val consents: StateFlow<List<ConsentSetting>> = _consents.asStateFlow()

  private val _auditLogs = MutableStateFlow(
    listOf(
      AuditLogEntry(
        id = "audit-init-1",
        actorName = "Sistema Crescer+ Saúde",
        actorRole = UserRole.ADMIN.titlePt,
        action = "Inicialização de caderneta segura",
        targetChildId = SeedDataAngola.DEFAULT_CHILD_KAFUXI.id,
        timestampLabel = "Sessão atual",
        details = "Armazenamento local Room ativo; dados de demonstração sinalizados."
      )
    )
  )
  val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

  private val _milestones = MutableStateFlow<Map<String, List<DevelopmentalMilestone>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getDevelopmentalMilestones(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getDevelopmentalMilestones(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val milestones: StateFlow<Map<String, List<DevelopmentalMilestone>>> = _milestones.asStateFlow()

  private val _babyRoutines = MutableStateFlow<Map<String, List<BabyRoutineEntry>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getBabyRoutineEntries(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getBabyRoutineEntries(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val babyRoutines: StateFlow<Map<String, List<BabyRoutineEntry>>> = _babyRoutines.asStateFlow()

  private val _clinicalHistoryEvents = MutableStateFlow<Map<String, List<ClinicalHistoryEvent>>>(
    mapOf(
      SeedDataAngola.DEFAULT_CHILD_KAFUXI.id to SeedDataAngola.getClinicalHistoryEvents(SeedDataAngola.DEFAULT_CHILD_KAFUXI.id),
      SeedDataAngola.DEFAULT_CHILD_NZOLA.id to SeedDataAngola.getClinicalHistoryEvents(SeedDataAngola.DEFAULT_CHILD_NZOLA.id)
    )
  )
  val clinicalHistoryEvents: StateFlow<Map<String, List<ClinicalHistoryEvent>>> = _clinicalHistoryEvents.asStateFlow()

  private val _attachments = MutableStateFlow<Map<String, List<ClinicalAttachment>>>(emptyMap())
  val attachments: StateFlow<Map<String, List<ClinicalAttachment>>> = _attachments.asStateFlow()

  private val _directoryFacilities = MutableStateFlow(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA)
  val directoryFacilities: StateFlow<List<HealthDirectoryFacility>> = _directoryFacilities.asStateFlow()

  private val _favoriteFacilityIds = MutableStateFlow<Set<String>>(setOf("fac-2", "fac-1"))
  val favoriteFacilityIds: StateFlow<Set<String>> = _favoriteFacilityIds.asStateFlow()

  private val _facilityReports = MutableStateFlow<List<IncorrectInfoReport>>(emptyList())
  val facilityReports: StateFlow<List<IncorrectInfoReport>> = _facilityReports.asStateFlow()

  private val _userReferencePoint = MutableStateFlow<Pair<Double, Double>?>(
    SeedDataAngola.ANGOLA_PROVINCE_CENTROIDS["Luanda • Rangel"]
  )
  val userReferencePoint: StateFlow<Pair<Double, Double>?> = _userReferencePoint.asStateFlow()

  private val _userReferenceLabel = MutableStateFlow("Luanda • Rangel")
  val userReferenceLabel: StateFlow<String> = _userReferenceLabel.asStateFlow()

  private val _activePlanTier = MutableStateFlow("FAMILIA")
  val activePlanTier: StateFlow<String> = _activePlanTier.asStateFlow()

  private var activeFirestoreUid: String? = null
  private var childrenListener: ListenerRegistration? = null
  private var growthListener: ListenerRegistration? = null
  private var vaccinesListener: ListenerRegistration? = null

  fun onUserSignedIn(uid: String) {
    if (uid.isBlank()) return
    if (activeFirestoreUid == uid) return
    detachFirestoreListeners()
    activeFirestoreUid = uid
    _profileSyncState.value = FirestoreSyncState.Loading
    _growthSyncState.value = FirestoreSyncState.Loading

    // 1. Observe Children collection from Firestore
    val childrenPath = "users/$uid/children"
    childrenListener = firestore.collection("users").document(uid).collection("children")
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(error, OperationType.LIST, childrenPath)
            _profileSyncState.value = FirestoreSyncState.Error(error.localizedMessage ?: "Erro ao ler perfis do Firestore")
          }
          return@addSnapshotListener
        }
        if (snapshot == null) return@addSnapshotListener
        val remoteChildren = snapshot.documents.mapNotNull { it.toChildSafe(uid) }
        _isCloudSynced.value = true
        if (remoteChildren.isNotEmpty()) {
          val remoteIds = remoteChildren.map { it.id }.toSet()
          val merged = remoteChildren + _children.value.filter { it.id !in remoteIds && it.userId.isBlank() }
          _children.value = merged
          if (_selectedChildId.value.isBlank() || merged.none { it.id == _selectedChildId.value }) {
            _selectedChildId.value = remoteChildren.first().id
          }
          _profileSyncState.value = FirestoreSyncState.Synced(remoteChildren.size, "Firestore (${remoteChildren.size} perfis)")
          repositoryScope.launch {
            remoteChildren.forEach { child ->
              try {
                roomProfileDao.insertProfile(child.toProfileEntity())
                if ((_vaccines.value[child.id] ?: emptyList()).isEmpty()) {
                  val schedule = SeedDataAngola.getPavAngolaSchedule(child.id, child.birthDate)
                  _vaccines.value = _vaccines.value + (child.id to schedule)
                  vaccineDao.insertVaccines(schedule.map { it.toVaccineEntity() })
                }
              } catch (e: Exception) {
                Log.w("Room", "Failed caching Firestore child in Room: ${e.message}")
              }
            }
          }
        } else {
          _profileSyncState.value = FirestoreSyncState.Synced(0, "Firestore ligado (pronto para registar)")
        }
      }

    // 2. Observe Growth records collection from Firestore
    val growthPath = "users/$uid/growth"
    growthListener = firestore.collection("users").document(uid).collection("growth")
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(error, OperationType.LIST, growthPath)
            _growthSyncState.value = FirestoreSyncState.Error(error.localizedMessage ?: "Erro ao ler histórico do Firestore")
          }
          return@addSnapshotListener
        }
        if (snapshot == null) return@addSnapshotListener
        val remoteGrowth = snapshot.documents.mapNotNull { it.toGrowthRecordSafe(uid) }
        if (remoteGrowth.isNotEmpty()) {
          val groupedRemote = remoteGrowth.groupBy { it.childId }
          val updatedMap = _growthRecords.value.toMutableMap()
          groupedRemote.forEach { (cId, list) ->
            val existingLocal = updatedMap[cId] ?: emptyList()
            val remoteIds = list.map { it.id }.toSet()
            val merged = (list + existingLocal.filter { it.id !in remoteIds })
              .sortedWith(compareBy({ it.ageMonths }, { it.date }))
            updatedMap[cId] = merged
          }
          _growthRecords.value = updatedMap
          _growthSyncState.value = FirestoreSyncState.Synced(remoteGrowth.size, "Firestore (${remoteGrowth.size} medições)")
          repositoryScope.launch {
            try {
              growthRecordDao.insertGrowthRecords(remoteGrowth.map { it.toGrowthEntity() })
            } catch (e: Exception) {
              Log.w("Room", "Failed caching Firestore growth in Room: ${e.message}")
            }
          }
        } else {
          val localCount = _growthRecords.value[_selectedChildId.value]?.size ?: 0
          _growthSyncState.value = FirestoreSyncState.Synced(localCount, "Firestore ligado (sem medições remotas ainda)")
        }
      }

    // 3. Observe Vaccines collection from Firestore
    val vaccinesPath = "users/$uid/vaccines"
    vaccinesListener = firestore.collection("users").document(uid).collection("vaccines")
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(error, OperationType.LIST, vaccinesPath)
          }
          return@addSnapshotListener
        }
        if (snapshot == null) return@addSnapshotListener
        val remoteVaccines = snapshot.documents.mapNotNull { it.toVaccineRecordSafe(uid) }
        if (remoteVaccines.isNotEmpty()) {
          val groupedRemote = remoteVaccines.groupBy { it.childId }
          val updatedMap = _vaccines.value.toMutableMap()
          groupedRemote.forEach { (cId, list) ->
            val currentList = updatedMap[cId] ?: SeedDataAngola.getPavAngolaSchedule(cId)
            val remoteById = list.associateBy { it.id }
            val merged = currentList.map { localVac -> remoteById[localVac.id] ?: localVac } +
              list.filter { remote -> currentList.none { it.id == remote.id } }
            updatedMap[cId] = merged
          }
          _vaccines.value = updatedMap
          repositoryScope.launch {
            try {
              vaccineDao.insertVaccines(remoteVaccines.map { it.toVaccineEntity() })
            } catch (e: Exception) {
              Log.w("Room", "Failed caching Firestore vaccines in Room: ${e.message}")
            }
          }
        }
      }
  }

  fun onUserSignedOut() {
    detachFirestoreListeners()
    _isCloudSynced.value = false
    _profileSyncState.value = FirestoreSyncState.Offline(_children.value.size)
    val localCount = _growthRecords.value[_selectedChildId.value]?.size ?: 0
    _growthSyncState.value = FirestoreSyncState.Offline(localCount)
  }

  private fun detachFirestoreListeners() {
    childrenListener?.remove()
    childrenListener = null
    growthListener?.remove()
    growthListener = null
    vaccinesListener?.remove()
    vaccinesListener = null
    activeFirestoreUid = null
  }

  fun selectChild(childId: String) {
    _selectedChildId.value = childId
  }

  suspend fun registerChildInFirestore(newChild: Child): Result<Child> {
    val cleanName = newChild.fullName.trim()
    val cleanBirth = newChild.birthDate.trim()
    val cleanBlood = newChild.bloodType.trim().ifBlank { "O+" }.take(10)
    val cleanGender = if (newChild.gender == "F") "F" else "M"

    if (cleanName.length < 2 || cleanName.length > 120) {
      return Result.failure(IllegalArgumentException("O nome completo deve ter entre 2 e 120 caracteres."))
    }
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanBirth)) {
      return Result.failure(IllegalArgumentException("Data de nascimento inválida. Use o formato AAAA-MM-DD."))
    }

    val uid = auth.currentUser?.uid
    val validId = newChild.id.takeIf { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
      ?: UUID.randomUUID().toString()

    val childToSave = newChild.copy(
      id = validId,
      userId = uid ?: "",
      fullName = cleanName,
      birthDate = cleanBirth,
      gender = cleanGender,
      bloodType = cleanBlood
    )

    // Update in-memory state and Room immediately
    _children.value = _children.value.filter { it.id != childToSave.id } + childToSave
    _selectedChildId.value = childToSave.id
    val defaultSchedule = SeedDataAngola.getPavAngolaSchedule(childToSave.id, childToSave.birthDate)
      .map { it.copy(userId = uid ?: "") }
    _vaccines.value = _vaccines.value + (childToSave.id to defaultSchedule)
    _healthGoals.value = _healthGoals.value + (childToSave.id to HealthGoal(childId = childToSave.id, userId = uid ?: ""))

    repositoryScope.launch {
      try {
        roomProfileDao.insertProfile(childToSave.toProfileEntity())
        vaccineDao.insertVaccines(defaultSchedule.map { it.toVaccineEntity() })
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert child into Room", e)
      }
    }

    if (uid.isNullOrBlank()) {
      markOfflineChangePending()
      logAuditEvent("Registo local de criança", childToSave.id, "${childToSave.fullName} (${childToSave.bloodType})")
      _profileSyncState.value = FirestoreSyncState.Offline(_children.value.size)
      return Result.failure(
        IllegalStateException("Guardado localmente no Room. Inicie sessão para sincronizar no Firestore.")
      )
    }

    val path = "users/$uid/children/${childToSave.id}"
    return try {
      _profileSyncState.value = FirestoreSyncState.Loading
      val payload = buildChildCreatePayload(childToSave, uid)
      firestore.document(path).set(payload).await()
      _isCloudSynced.value = true
      _profileSyncState.value = FirestoreSyncState.Synced(_children.value.size, "Perfil guardado no Firestore")
      logAuditEvent("Registo de criança no Firestore", childToSave.id, "${childToSave.fullName} (${childToSave.bloodType})")
      Result.success(childToSave)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      _profileSyncState.value = FirestoreSyncState.Error(e.localizedMessage ?: "Erro ao guardar no Firestore")
      Result.failure(e)
    }
  }

  fun addChild(newChild: Child) {
    val uid = auth.currentUser?.uid ?: ""
    val validId = newChild.id.takeIf { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
      ?: UUID.randomUUID().toString()
    val childToSave = newChild.copy(
      userId = uid,
      id = validId
    )
    _children.value = _children.value + childToSave
    _selectedChildId.value = childToSave.id
    // Initialize default PAV schedule and goals for the child
    val defaultSchedule = SeedDataAngola.getPavAngolaSchedule(childToSave.id, childToSave.birthDate)
    _vaccines.value = _vaccines.value + (childToSave.id to defaultSchedule)
    _healthGoals.value = _healthGoals.value + (childToSave.id to HealthGoal(childId = childToSave.id))

    // Persist in local Room database
    repositoryScope.launch {
      try {
        roomProfileDao.insertProfile(childToSave.toProfileEntity())
        vaccineDao.insertVaccines(defaultSchedule.map { it.toVaccineEntity() })
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert child and vaccines into Room database", e)
      }
    }

    // Sync to Firestore if user signed in
    if (uid.isNotBlank()) {
      syncChildToFirestore(childToSave, isUpdate = false)
    }
  }

  fun updateChild(updatedChild: Child) {
    val uid = auth.currentUser?.uid ?: ""
    val childToSave = updatedChild.copy(
      userId = if (updatedChild.userId.isNotBlank()) updatedChild.userId else uid
    )
    _children.value = _children.value.map { if (it.id == childToSave.id) childToSave else it }

    // Persist in Room
    repositoryScope.launch {
      try {
        roomProfileDao.updateProfile(childToSave.toProfileEntity())
      } catch (e: Exception) {
        Log.e("Room", "Failed to update child profile in Room", e)
      }
    }

    // Sync to Firestore if user signed in
    if (uid.isNotBlank()) {
      syncChildToFirestore(childToSave, isUpdate = true)
    } else {
      markOfflineChangePending()
    }
    logAuditEvent("Atualização de perfil infantil", childToSave.id, childToSave.fullName)
  }

  fun deleteChild(childId: String) {
    val deletedName = _children.value.firstOrNull { it.id == childId }?.fullName ?: childId
    val remainingChildren = _children.value.filter { it.id != childId }
    _children.value = remainingChildren

    // If deleted child was active, select next available child
    if (_selectedChildId.value == childId) {
      _selectedChildId.value = remainingChildren.firstOrNull()?.id ?: ""
    }

    // Clean in-memory state
    _vaccines.value = _vaccines.value - childId
    _growthRecords.value = _growthRecords.value - childId
    _medications.value = _medications.value - childId
    _consultations.value = _consultations.value - childId
    _clinicalExams.value = _clinicalExams.value - childId
    _healthGoals.value = _healthGoals.value - childId
    _diaryEntries.value = _diaryEntries.value - childId

    // Remove from Room database
    repositoryScope.launch {
      try {
        roomProfileDao.deleteProfileById(childId)
        vaccineDao.deleteVaccinesForChild(childId)
        consultationDao.deleteConsultationsForChild(childId)
        growthRecordDao.deleteGrowthForChild(childId)
        clinicalExamDao.deleteExamsForChild(childId)
        clinicalDiaryDao.deleteEntriesForChild(childId)
      } catch (e: Exception) {
        Log.e("Room", "Failed to delete child and associated records from Room", e)
      }
    }

    // Remove from Firestore if signed in
    val uid = auth.currentUser?.uid
    if (!uid.isNullOrBlank()) {
      val path = "users/$uid/children/$childId"
      firestore.document(path).delete()
        .addOnFailureListener { e ->
          handleFirestoreError(e, OperationType.DELETE, path)
        }
    } else {
      markOfflineChangePending()
    }
    logAuditEvent("Eliminação de perfil infantil", childId, deletedName)
  }

  fun markMedicationTaken(childId: String, medicationId: String) {
    val currentMeds = _medications.value[childId] ?: return
    val updatedMeds = currentMeds.map { med ->
      if (med.id == medicationId) {
        val nextTaken = (med.dosesTakenToday + 1).coerceAtMost(med.totalDosesToday)
        med.copy(
          dosesTakenToday = nextTaken,
          lastTakenTimestamp = "Tomado agora"
        )
      } else med
    }
    _medications.value = _medications.value + (childId to updatedMeds)
  }

  fun postponeMedication(childId: String, medicationId: String) {
    val currentMeds = _medications.value[childId] ?: return
    val updatedMeds = currentMeds.map { med ->
      if (med.id == medicationId) {
        med.copy(nextDoseTime = "+15 min")
      } else med
    }
    _medications.value = _medications.value + (childId to updatedMeds)
  }

  suspend fun fetchGrowthHistoryFromFirestore(childId: String): Result<List<GrowthRecord>> {
    val uid = auth.currentUser?.uid
    val localList = (_growthRecords.value[childId] ?: emptyList())
      .sortedWith(compareBy({ it.ageMonths }, { it.date }))

    if (uid.isNullOrBlank()) {
      _growthSyncState.value = FirestoreSyncState.Offline(localList.size)
      return Result.success(localList)
    }

    val path = "users/$uid/growth"
    return try {
      _growthSyncState.value = FirestoreSyncState.Loading
      val snapshot = firestore.collection("users")
        .document(uid)
        .collection("growth")
        .whereEqualTo("childId", childId)
        .get()
        .await()

      val remoteList = snapshot.documents
        .mapNotNull { it.toGrowthRecordSafe(uid) }
        .sortedWith(compareBy({ it.ageMonths }, { it.date }))

      if (remoteList.isNotEmpty()) {
        _growthRecords.value = _growthRecords.value + (childId to remoteList)
        repositoryScope.launch {
          try {
            growthRecordDao.insertGrowthRecords(remoteList.map { it.toGrowthEntity() })
          } catch (e: Exception) {
            Log.w("Room", "Failed caching fetched growth records: ${e.message}")
          }
        }
        _isCloudSynced.value = true
        _growthSyncState.value = FirestoreSyncState.Synced(remoteList.size, "Firestore (${remoteList.size} medições)")
        Result.success(remoteList)
      } else if (localList.isNotEmpty()) {
        // Seed existing local history to Firestore for this child so Firestore holds the historical series
        syncGrowthListToFirestore(uid, childId, localList)
        _isCloudSynced.value = true
        _growthSyncState.value = FirestoreSyncState.Synced(localList.size, "Firestore (${localList.size} medições sincronizadas)")
        Result.success(localList)
      } else {
        _growthSyncState.value = FirestoreSyncState.Synced(0, "Firestore (sem medições para esta criança)")
        Result.success(emptyList())
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      _growthSyncState.value = FirestoreSyncState.Error(e.localizedMessage ?: "Erro ao carregar histórico do Firestore")
      Result.failure(e)
    }
  }

  private suspend fun syncGrowthListToFirestore(uid: String, childId: String, records: List<GrowthRecord>) {
    for (record in records) {
      val cleanId = record.id.takeIf { Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
        ?: "${childId}_${record.ageMonths}_${UUID.randomUUID().toString().take(6)}"
      val docPath = "users/$uid/growth/$cleanId"
      try {
        val payload = buildGrowthCreatePayload(record.copy(id = cleanId, childId = childId), uid)
        firestore.document(docPath).set(payload).await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, docPath)
      }
    }
  }

  suspend fun addGrowthRecordToFirestore(
    childId: String,
    date: String,
    ageMonths: Int,
    weight: Double,
    height: Double,
    head: Double,
    notes: String
  ): Result<GrowthRecord> {
    if (weight <= 0.0 || weight > 200.0) {
      return Result.failure(IllegalArgumentException("Peso deve estar entre 0.1 e 200 kg."))
    }
    if (height <= 0.0 || height > 250.0) {
      return Result.failure(IllegalArgumentException("Altura deve estar entre 1 e 250 cm."))
    }
    if (ageMonths < 0 || ageMonths > 240) {
      return Result.failure(IllegalArgumentException("Idade em meses deve estar entre 0 e 240."))
    }
    val validDate = date.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) }
      ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val uid = auth.currentUser?.uid
    val newRecord = GrowthRecord(
      id = UUID.randomUUID().toString(),
      userId = uid ?: "",
      childId = childId,
      date = validDate,
      ageMonths = ageMonths,
      weightKg = weight,
      heightCm = height,
      headCircumferenceCm = head.coerceIn(0.0, 100.0),
      nutritionalStatus = when {
        weight < 3.0 -> "UNDERWEIGHT"
        weight > 35.0 -> "OVERWEIGHT"
        else -> "EUTROPHIC"
      },
      notes = notes.trim().ifBlank { "Registo de rotina" }.take(500)
    )

    val currentList = _growthRecords.value[childId] ?: emptyList()
    val updatedList = (currentList + newRecord).sortedWith(compareBy({ it.ageMonths }, { it.date }))
    _growthRecords.value = _growthRecords.value + (childId to updatedList)

    repositoryScope.launch {
      try {
        growthRecordDao.insertGrowthRecord(newRecord.toGrowthEntity())
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert growth record in Room", e)
      }
    }

    if (uid.isNullOrBlank()) {
      markOfflineChangePending()
      logAuditEvent("Medição de crescimento local", childId, "${weight}kg • ${height}cm (${ageMonths}m)")
      _growthSyncState.value = FirestoreSyncState.Offline(updatedList.size)
      return Result.success(newRecord)
    }

    val path = "users/$uid/growth/${newRecord.id}"
    return try {
      val payload = buildGrowthCreatePayload(newRecord, uid)
      firestore.document(path).set(payload).await()
      _isCloudSynced.value = true
      _growthSyncState.value = FirestoreSyncState.Synced(updatedList.size, "Firestore (${updatedList.size} medições)")
      logAuditEvent("Medição de crescimento no Firestore", childId, "${weight}kg • ${height}cm (${ageMonths}m)")
      Result.success(newRecord)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      _growthSyncState.value = FirestoreSyncState.Error(e.localizedMessage ?: "Erro ao guardar medição no Firestore")
      Result.failure(e)
    }
  }

  fun addGrowthRecord(childId: String, weight: Double, height: Double, head: Double, notes: String) {
    val currentList = _growthRecords.value[childId] ?: emptyList()
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val nextAgeMonths = ((currentList.lastOrNull()?.ageMonths ?: 0) + 1).coerceIn(0, 240)
    repositoryScope.launch {
      addGrowthRecordToFirestore(
        childId = childId,
        date = today,
        ageMonths = nextAgeMonths,
        weight = weight,
        height = height,
        head = head,
        notes = notes
      )
    }
  }

  fun updateVaccineStatus(
    childId: String,
    vaccineId: String,
    newStatus: String,
    lot: String,
    post: String,
    vaccinator: String,
    administeredDate: String = "2026-10-15",
    manufacturer: String = ""
  ) {
    val currentList = _vaccines.value[childId] ?: return
    val finalAdministeredDate = if (newStatus == "COMPLETED") administeredDate.ifBlank { "2026-10-15" } else ""
    var updatedRecord: VaccineRecord? = null
    val updated = currentList.map { vac ->
      if (vac.id == vaccineId) {
        val copy = vac.copy(
          status = newStatus,
          administeredDate = finalAdministeredDate,
          batchNumber = lot.ifBlank { vac.batchNumber },
          manufacturer = manufacturer.ifBlank { vac.manufacturer },
          healthPost = post.ifBlank { vac.healthPost },
          vaccinatorName = vaccinator.ifBlank { vac.vaccinatorName }
        )
        updatedRecord = copy
        copy
      } else vac
    }
    _vaccines.value = _vaccines.value + (childId to updated)

    // Persist changes directly in Room SQLite Database
    repositoryScope.launch {
      try {
        vaccineDao.updateVaccineStatus(
          vaccineId = vaccineId,
          status = newStatus,
          administeredDate = finalAdministeredDate,
          batch = lot,
          manufacturer = manufacturer.ifBlank { updatedRecord?.manufacturer.orEmpty() },
          post = post,
          vaccinator = vaccinator
        )
      } catch (e: Exception) {
        Log.e("Room", "Failed to update vaccine status in Room database", e)
      }
      updatedRecord?.let { syncVaccineToFirestore(it) }
    }
    if (auth.currentUser == null) markOfflineChangePending()
    logAuditEvent(
      "Atualização de vacina ($newStatus)",
      childId,
      "${updatedRecord?.vaccineName ?: vaccineId} • Lote: ${lot.ifBlank { "PAV" }}"
    )
  }

  fun markVaccineAdministered(
    childId: String,
    vaccineId: String,
    administeredDate: String = "2026-10-16",
    lot: String = "",
    post: String = "Centro de Saúde do Rangel",
    vaccinator: String = "",
    manufacturer: String = ""
  ) {
    updateVaccineStatus(
      childId = childId,
      vaccineId = vaccineId,
      newStatus = "COMPLETED",
      lot = lot,
      post = post,
      vaccinator = vaccinator,
      administeredDate = administeredDate,
      manufacturer = manufacturer
    )
  }


  fun addConsultation(childId: String, consultation: Consultation) {
    val current = _consultations.value[childId] ?: emptyList()
    _consultations.value = _consultations.value + (childId to (current + consultation))
    repositoryScope.launch {
      try {
        consultationDao.insertConsultation(consultation.toConsultationEntity())
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert consultation in Room", e)
      }
    }
    if (auth.currentUser == null) markOfflineChangePending()
    logAuditEvent("Registo de consulta clínica", childId, "${consultation.doctorName} (${consultation.specialty})")
  }

  fun addExam(childId: String, exam: ClinicalExam) {
    val current = _clinicalExams.value[childId] ?: emptyList()
    _clinicalExams.value = _clinicalExams.value + (childId to (current + exam))
    repositoryScope.launch {
      try {
        clinicalExamDao.insertExam(exam.toExamEntity())
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert exam in Room", e)
      }
    }
    if (auth.currentUser == null) markOfflineChangePending()
    logAuditEvent("Registo de exame clínico", childId, exam.title)
  }

  fun addMedication(childId: String, medication: Medication) {
    val current = _medications.value[childId] ?: emptyList()
    _medications.value = _medications.value + (childId to (listOf(medication) + current))
    if (auth.currentUser == null) markOfflineChangePending()
    logAuditEvent("Prescrição de medicação", childId, "${medication.name} (${medication.dosage})")
  }

  fun addWater(childId: String, amountMl: Int) {
    val currentGoal = _healthGoals.value[childId] ?: HealthGoal(childId = childId)
    val newCurrent = currentGoal.hydrationCurrentMl + amountMl
    val streakUpdated = if (newCurrent >= currentGoal.hydrationTargetMl) currentGoal.streakDays + 1 else currentGoal.streakDays
    _healthGoals.value = _healthGoals.value + (childId to currentGoal.copy(
      hydrationCurrentMl = newCurrent,
      streakDays = streakUpdated
    ))
  }

  fun addPlayMinutes(childId: String, minutes: Int) {
    val currentGoal = _healthGoals.value[childId] ?: HealthGoal(childId = childId)
    val newCurrent = currentGoal.activityCurrentMinutes + minutes
    _healthGoals.value = _healthGoals.value + (childId to currentGoal.copy(
      activityCurrentMinutes = newCurrent
    ))
  }

  fun createShare(childId: String, doctorTitle: String, modules: String, duration: String) {
    val newShare = AccessShare(
      id = UUID.randomUUID().toString(),
      childId = childId,
      professionalTitle = doctorTitle,
      allowedModules = modules,
      durationLabel = duration,
      validUntil = "Válido por $duration",
      active = true,
      tokenCode = "CS-${(1000..9999).random()}"
    )
    _shares.value = listOf(newShare) + _shares.value
  }

  fun revokeShare(shareId: String) {
    _shares.value = _shares.value.map {
      if (it.id == shareId) it.copy(active = false) else it
    }
  }

  fun addDoctor(doctor: DoctorContact) {
    _doctors.value = _doctors.value + doctor
  }

  private fun buildChildCreatePayload(child: Child, uid: String): Map<String, Any> {
    return mapOf(
      "id" to child.id.take(128),
      "userId" to uid,
      "fullName" to child.fullName.trim().take(120),
      "birthDate" to child.birthDate.trim().take(10),
      "gender" to if (child.gender == "F") "F" else "M",
      "bloodType" to child.bloodType.trim().ifBlank { "O+" }.take(10),
      "allergies" to child.allergies.take(500),
      "chronicConditions" to child.chronicConditions.take(500),
      "emergencyContactName" to child.emergencyContactName.take(120),
      "emergencyContactPhone" to child.emergencyContactPhone.take(30),
      "secondaryContactName" to child.secondaryContactName.take(120),
      "secondaryContactPhone" to child.secondaryContactPhone.take(30),
      "healthCenter" to child.healthCenter.take(150),
      "photoUri" to child.photoUri.take(500),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )
  }

  private fun buildChildUpdatePayload(child: Child): Map<String, Any> {
    return mapOf(
      "fullName" to child.fullName.trim().take(120),
      "birthDate" to child.birthDate.trim().take(10),
      "gender" to if (child.gender == "F") "F" else "M",
      "bloodType" to child.bloodType.trim().ifBlank { "O+" }.take(10),
      "allergies" to child.allergies.take(500),
      "chronicConditions" to child.chronicConditions.take(500),
      "emergencyContactName" to child.emergencyContactName.take(120),
      "emergencyContactPhone" to child.emergencyContactPhone.take(30),
      "secondaryContactName" to child.secondaryContactName.take(120),
      "secondaryContactPhone" to child.secondaryContactPhone.take(30),
      "healthCenter" to child.healthCenter.take(150),
      "photoUri" to child.photoUri.take(500),
      "updatedAt" to FieldValue.serverTimestamp()
    )
  }

  private fun buildGrowthCreatePayload(record: GrowthRecord, uid: String): Map<String, Any> {
    val map = mutableMapOf<String, Any>(
      "id" to record.id.take(128),
      "userId" to uid,
      "childId" to record.childId.take(128),
      "date" to record.date.take(10),
      "ageMonths" to record.ageMonths.coerceIn(0, 240),
      "weightKg" to record.weightKg.coerceIn(0.1, 200.0),
      "heightCm" to record.heightCm.coerceIn(1.0, 250.0),
      "nutritionalStatus" to record.nutritionalStatus.take(30),
      "notes" to record.notes.take(500),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    if (record.headCircumferenceCm > 0.0 && record.headCircumferenceCm <= 100.0) {
      map["headCircumferenceCm"] = record.headCircumferenceCm
    }
    return map
  }

  private fun syncChildToFirestore(child: Child, isUpdate: Boolean = false) {
    val uid = auth.currentUser?.uid ?: return
    val path = "users/$uid/children/${child.id}"
    val docRef = firestore.document(path)
    if (isUpdate) {
      docRef.update(buildChildUpdatePayload(child))
        .addOnSuccessListener {
          _isCloudSynced.value = true
          _profileSyncState.value = FirestoreSyncState.Synced(_children.value.size, "Perfil atualizado no Firestore")
        }
        .addOnFailureListener { e ->
          if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
            docRef.set(buildChildCreatePayload(child, uid))
              .addOnSuccessListener { _isCloudSynced.value = true }
              .addOnFailureListener { createErr -> handleFirestoreError(createErr, OperationType.CREATE, path) }
          } else {
            handleFirestoreError(e, OperationType.UPDATE, path)
          }
        }
    } else {
      docRef.set(buildChildCreatePayload(child, uid))
        .addOnSuccessListener {
          _isCloudSynced.value = true
          _profileSyncState.value = FirestoreSyncState.Synced(_children.value.size, "Perfil guardado no Firestore")
        }
        .addOnFailureListener { e ->
          handleFirestoreError(e, OperationType.CREATE, path)
        }
    }
  }

  private fun syncVaccineToFirestore(vaccine: VaccineRecord) {
    val uid = auth.currentUser?.uid ?: return
    val cleanId = vaccine.id.takeIf { Regex("^[a-zA-Z0-9_\\-]+$").matches(it) } ?: return
    val path = "users/$uid/vaccines/$cleanId"
    val docRef = firestore.document(path)
    val updatePayload = mapOf(
      "status" to vaccine.status,
      "administeredDate" to vaccine.administeredDate.take(20),
      "batchNumber" to vaccine.batchNumber.take(50),
      "manufacturer" to vaccine.manufacturer.take(80),
      "healthPost" to vaccine.healthPost.take(150),
      "vaccinatorName" to vaccine.vaccinatorName.take(100),
      "notes" to vaccine.notes.take(500),
      "updatedAt" to FieldValue.serverTimestamp()
    )
    docRef.update(updatePayload)
      .addOnFailureListener { e ->
        if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
          val createPayload = mapOf(
            "id" to cleanId,
            "userId" to uid,
            "childId" to vaccine.childId.take(128),
            "vaccineCode" to vaccine.vaccineCode.take(30),
            "vaccineName" to vaccine.vaccineName.take(100),
            "doseLabel" to vaccine.doseLabel.take(50),
            "targetAgeMonths" to vaccine.targetAgeMonths,
            "status" to vaccine.status,
            "administeredDate" to vaccine.administeredDate.take(20),
            "batchNumber" to vaccine.batchNumber.take(50),
            "manufacturer" to vaccine.manufacturer.take(80),
            "healthPost" to vaccine.healthPost.take(150),
            "vaccinatorName" to vaccine.vaccinatorName.take(100),
            "notes" to vaccine.notes.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
          docRef.set(createPayload)
            .addOnFailureListener { err -> handleFirestoreError(err, OperationType.CREATE, path) }
        } else {
          handleFirestoreError(e, OperationType.UPDATE, path)
        }
      }
  }

  private fun DocumentSnapshot.toChildSafe(uid: String): Child? {
    val data = data ?: return null
    val fullName = (data["fullName"] as? String)?.trim().orEmpty()
    if (fullName.isBlank()) return null
    return Child(
      id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: id,
      userId = (data["userId"] as? String)?.takeIf { it.isNotBlank() } ?: uid,
      fullName = fullName,
      birthDate = (data["birthDate"] as? String)?.takeIf { it.length == 10 } ?: "2024-07-15",
      gender = (data["gender"] as? String)?.let { if (it == "F") "F" else "M" } ?: "M",
      bloodType = (data["bloodType"] as? String)?.takeIf { it.isNotBlank() } ?: "O+",
      allergies = (data["allergies"] as? String) ?: "Nenhuma conhecida",
      chronicConditions = (data["chronicConditions"] as? String) ?: "Nenhuma doença crónica registada",
      emergencyContactName = (data["emergencyContactName"] as? String) ?: "Encarregado",
      emergencyContactPhone = (data["emergencyContactPhone"] as? String) ?: "",
      secondaryContactName = (data["secondaryContactName"] as? String) ?: "",
      secondaryContactPhone = (data["secondaryContactPhone"] as? String) ?: "",
      healthCenter = (data["healthCenter"] as? String) ?: "Centro de Saúde",
      photoUri = (data["photoUri"] as? String) ?: "",
      createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
  }

  private fun DocumentSnapshot.toGrowthRecordSafe(uid: String): GrowthRecord? {
    val data = data ?: return null
    val childId = (data["childId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val weightKg = (data["weightKg"] as? Number)?.toDouble() ?: return null
    val heightCm = (data["heightCm"] as? Number)?.toDouble() ?: return null
    return GrowthRecord(
      id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: id,
      userId = (data["userId"] as? String)?.takeIf { it.isNotBlank() } ?: uid,
      childId = childId,
      date = (data["date"] as? String) ?: "",
      ageMonths = (data["ageMonths"] as? Number)?.toInt() ?: 0,
      weightKg = weightKg,
      heightCm = heightCm,
      headCircumferenceCm = (data["headCircumferenceCm"] as? Number)?.toDouble() ?: 0.0,
      nutritionalStatus = (data["nutritionalStatus"] as? String) ?: "EUTROPHIC",
      notes = (data["notes"] as? String) ?: "",
      createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
  }

  private fun DocumentSnapshot.toVaccineRecordSafe(uid: String): VaccineRecord? {
    val data = data ?: return null
    val childId = (data["childId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val vaccineName = (data["vaccineName"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return VaccineRecord(
      id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: id,
      userId = (data["userId"] as? String)?.takeIf { it.isNotBlank() } ?: uid,
      childId = childId,
      vaccineCode = (data["vaccineCode"] as? String) ?: "",
      vaccineName = vaccineName,
      doseLabel = (data["doseLabel"] as? String) ?: "",
      targetAgeMonths = (data["targetAgeMonths"] as? Number)?.toInt() ?: 0,
      status = (data["status"] as? String) ?: "UPCOMING",
      administeredDate = (data["administeredDate"] as? String) ?: "",
      batchNumber = (data["batchNumber"] as? String) ?: "",
      manufacturer = (data["manufacturer"] as? String) ?: "",
      healthPost = (data["healthPost"] as? String) ?: "Centro de Saúde",
      vaccinatorName = (data["vaccinatorName"] as? String) ?: "",
      notes = (data["notes"] as? String) ?: "",
      createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
  }

  fun addDiaryEntry(
    childId: String,
    vaccineId: String,
    vaccineName: String,
    date: String,
    time: String,
    temperature: Double,
    symptoms: List<String>,
    severity: String,
    actionTaken: String,
    notes: String
  ) {
    val newEntry = ClinicalDiaryEntry(
      id = UUID.randomUUID().toString(),
      childId = childId,
      vaccineId = vaccineId,
      vaccineName = vaccineName,
      date = date,
      time = time,
      temperature = temperature,
      symptoms = symptoms,
      severity = severity,
      actionTaken = actionTaken,
      notes = notes,
      createdAt = System.currentTimeMillis()
    )
    val current = _diaryEntries.value[childId] ?: emptyList()
    _diaryEntries.value = _diaryEntries.value + (childId to (listOf(newEntry) + current))

    repositoryScope.launch {
      try {
        clinicalDiaryDao.insertEntry(newEntry.toDiaryEntity())
      } catch (e: Exception) {
        Log.e("Room", "Failed to insert clinical diary entry in Room", e)
      }
    }
  }

  fun deleteDiaryEntry(childId: String, entryId: String) {
    val current = _diaryEntries.value[childId] ?: emptyList()
    _diaryEntries.value = _diaryEntries.value + (childId to current.filter { it.id != entryId })

    repositoryScope.launch {
      try {
        clinicalDiaryDao.deleteEntry(entryId)
      } catch (e: Exception) {
        Log.e("Room", "Failed to delete clinical diary entry from Room", e)
      }
    }
    logAuditEvent(
      action = "Remoção de nota do diário clínico",
      targetChildId = childId,
      details = "Entrada ID $entryId removida"
    )
  }

  fun setUserRole(role: UserRole) {
    _activeRole.value = role
    logAuditEvent(
      action = "Alteração de perfil de acesso ativo",
      targetChildId = _selectedChildId.value,
      details = "Perfil alterado para ${role.titlePt}"
    )
  }

  fun toggleConsent(consentId: String, granted: Boolean) {
    val nowLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    var changedTitle = consentId
    _consents.value = _consents.value.map { c ->
      if (c.id == consentId) {
        changedTitle = c.title
        c.copy(granted = granted, updatedAtLabel = nowLabel)
      } else c
    }
    logAuditEvent(
      action = if (granted) "Consentimento concedido" else "Consentimento revogado",
      targetChildId = _selectedChildId.value,
      details = changedTitle
    )
  }

  fun markNotificationRead(notificationId: String) {
    _readNotificationIds.value = _readNotificationIds.value + notificationId
  }

  fun markAllNotificationsRead(ids: List<String>) {
    _readNotificationIds.value = _readNotificationIds.value + ids
  }

  fun markOfflineChangePending() {
    if (auth.currentUser == null) {
      _pendingOfflineOpsCount.value = _pendingOfflineOpsCount.value + 1
    }
  }

  suspend fun syncPendingOfflineChanges(): Result<Int> {
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Inicie sessão para sincronizar alterações pendentes com o Firestore."))
    }
    val pending = _pendingOfflineOpsCount.value
    val activeChildId = _selectedChildId.value
    if (activeChildId.isNotBlank()) {
      fetchGrowthHistoryFromFirestore(activeChildId)
    }
    _pendingOfflineOpsCount.value = 0
    _isCloudSynced.value = true
    logAuditEvent(
      action = "Sincronização manual com Firestore",
      targetChildId = activeChildId,
      details = "$pending alterações pendentes conciliadas"
    )
    return Result.success(pending)
  }

  fun logAuditEvent(action: String, targetChildId: String, details: String) {
    val nowLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    val actorName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: auth.currentUser?.email
      ?: _activeRole.value.titlePt
    val entry = AuditLogEntry(
      actorName = actorName,
      actorRole = _activeRole.value.titlePt,
      action = action,
      targetChildId = targetChildId,
      timestampLabel = nowLabel,
      details = details
    )
    _auditLogs.value = (listOf(entry) + _auditLogs.value).take(50)
  }

  fun toggleMilestoneAchieved(childId: String, milestoneId: String, achieved: Boolean, notes: String = "") {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val list = _milestones.value[childId] ?: SeedDataAngola.getDevelopmentalMilestones(childId)
    val updated = list.map { m ->
      if (m.id == milestoneId) {
        m.copy(
          achieved = achieved,
          achievedDate = if (achieved) today else "",
          observerRole = _activeRole.value.titlePt,
          notes = notes.ifBlank { m.notes }
        )
      } else m
    }
    _milestones.value = _milestones.value + (childId to updated)
    markOfflineChangePending()
    logAuditEvent("Atualização de marco infantil", childId, "Marco $milestoneId -> ${if (achieved) "Atingido" else "Em observação"}")
  }

  fun addMilestone(childId: String, milestone: DevelopmentalMilestone) {
    val list = _milestones.value[childId] ?: SeedDataAngola.getDevelopmentalMilestones(childId)
    _milestones.value = _milestones.value + (childId to (listOf(milestone.copy(childId = childId)) + list))
    markOfflineChangePending()
    logAuditEvent("Novo marco de desenvolvimento", childId, milestone.title)
  }

  fun addBabyRoutineEntry(childId: String, entry: BabyRoutineEntry) {
    val list = _babyRoutines.value[childId] ?: SeedDataAngola.getBabyRoutineEntries(childId)
    _babyRoutines.value = _babyRoutines.value + (childId to (listOf(entry.copy(childId = childId)) + list))
    markOfflineChangePending()
    logAuditEvent("Diário do bebé / Saúde especializada", childId, "${entry.category}: ${entry.title}")
  }

  fun deleteBabyRoutineEntry(childId: String, entryId: String) {
    val list = _babyRoutines.value[childId] ?: emptyList()
    _babyRoutines.value = _babyRoutines.value + (childId to list.filter { it.id != entryId })
  }

  fun addClinicalHistoryEvent(childId: String, event: ClinicalHistoryEvent) {
    val list = _clinicalHistoryEvents.value[childId] ?: SeedDataAngola.getClinicalHistoryEvents(childId)
    _clinicalHistoryEvents.value = _clinicalHistoryEvents.value + (childId to (listOf(event.copy(childId = childId)) + list))
    markOfflineChangePending()
    logAuditEvent("Registo de antecedente clínico (${event.type})", childId, event.title)
  }

  fun deleteClinicalHistoryEvent(childId: String, eventId: String) {
    val list = _clinicalHistoryEvents.value[childId] ?: emptyList()
    _clinicalHistoryEvents.value = _clinicalHistoryEvents.value + (childId to list.filter { it.id != eventId })
  }

  fun addAttachment(childId: String, attachment: ClinicalAttachment) {
    val list = _attachments.value[childId] ?: emptyList()
    _attachments.value = _attachments.value + (childId to (listOf(attachment.copy(childId = childId)) + list))
    markOfflineChangePending()
    logAuditEvent("Anexo de documento/foto clínica", childId, "${attachment.category}: ${attachment.title}")
  }

  fun deleteAttachment(childId: String, attachmentId: String) {
    val list = _attachments.value[childId] ?: emptyList()
    _attachments.value = _attachments.value + (childId to list.filter { it.id != attachmentId })
  }

  fun addDirectoryFacility(facility: HealthDirectoryFacility) {
    _directoryFacilities.value = listOf(facility) + _directoryFacilities.value
    logAuditEvent("Adição ao directório de unidades", _selectedChildId.value, facility.name)
  }

  fun toggleFavoriteFacility(facilityId: String) {
    val current = _favoriteFacilityIds.value
    val updated = if (facilityId in current) current - facilityId else current + facilityId
    _favoriteFacilityIds.value = updated
    val facName = _directoryFacilities.value.firstOrNull { it.id == facilityId }?.name ?: facilityId
    logAuditEvent(
      if (facilityId in updated) "Unidade guardada nos favoritos" else "Unidade removida dos favoritos",
      _selectedChildId.value,
      facName
    )
  }

  fun setUserGeoReference(label: String, lat: Double, lng: Double) {
    _userReferenceLabel.value = label
    _userReferencePoint.value = lat to lng
  }

  fun submitFacilityCorrectionReport(
    facilityId: String,
    facilityName: String,
    fieldReported: String,
    details: String
  ) {
    val nowLabel = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    val report = IncorrectInfoReport(
      facilityId = facilityId,
      facilityName = facilityName,
      fieldReported = fieldReported,
      details = details.trim(),
      reporterRole = _activeRole.value.titlePt,
      timestampLabel = nowLabel
    )
    _facilityReports.value = listOf(report) + _facilityReports.value
    logAuditEvent("Reporte de informação incorrecta", _selectedChildId.value, "$facilityName ($fieldReported)")
  }

  fun updateFacilityVerificationStatus(
    facilityId: String,
    newStatus: FacilityVerificationStatus,
    note: String = ""
  ) {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    _directoryFacilities.value = _directoryFacilities.value.map { fac ->
      if (fac.id == facilityId) {
        fac.copy(
          verificationStatus = newStatus,
          verified = newStatus == FacilityVerificationStatus.VERIFIED,
          lastConfirmedDate = if (newStatus == FacilityVerificationStatus.VERIFIED) today else fac.lastConfirmedDate,
          verificationNote = note.ifBlank { fac.verificationNote }
        )
      } else fac
    }
    val facName = _directoryFacilities.value.firstOrNull { it.id == facilityId }?.name ?: facilityId
    logAuditEvent("Validação editorial de unidade", _selectedChildId.value, "$facName -> ${newStatus.labelPt}")
  }

  fun selectPlanTier(tierCode: String) {
    _activePlanTier.value = tierCode
    logAuditEvent("Seleção de plano Crescer+", _selectedChildId.value, "Plano alterado para $tierCode")
  }

  fun buildAssistantChildContext(childId: String): String {
    val child = _children.value.firstOrNull { it.id == childId } ?: SeedDataAngola.DEFAULT_CHILD_KAFUXI
    val vaccines = _vaccines.value[child.id] ?: emptyList()
    val completed = vaccines.count { it.status == "COMPLETED" }
    val overdue = vaccines.filter { it.status == "OVERDUE" }.joinToString { "${it.vaccineName} (${it.doseLabel})" }
    val upcoming = vaccines.filter { it.status == "UPCOMING" }.take(3).joinToString { "${it.vaccineName} (${it.scheduledDate})" }
    val growth = (_growthRecords.value[child.id] ?: emptyList()).sortedBy { it.ageMonths }.lastOrNull()
    val meds = (_medications.value[child.id] ?: emptyList()).filter { it.active }.joinToString { "${it.name} (${it.dosage})" }
    val cons = (_consultations.value[child.id] ?: emptyList()).take(2).joinToString(" | ") { "${it.date}: ${it.specialty} - ${it.diagnosis}" }
    val history = (_clinicalHistoryEvents.value[child.id] ?: SeedDataAngola.getClinicalHistoryEvents(child.id))
      .joinToString(" | ") { "${it.type}: ${it.title} (${it.severity})" }
    val pendingMilestones = (_milestones.value[child.id] ?: SeedDataAngola.getDevelopmentalMilestones(child.id))
      .count { !it.achieved }

    return buildString {
      appendLine("Criança: ${child.fullName} | Nascimento: ${child.birthDate} | Sexo: ${child.gender} | Sangue: ${child.bloodType}")
      appendLine("Centro de Referência: ${child.healthCenter}")
      appendLine("Alergias: ${child.allergies} | Condições crónicas: ${child.chronicConditions}")
      appendLine("Vacinas PAV: $completed/${vaccines.size} administradas. Em atraso: ${overdue.ifBlank { "Nenhuma" }}. Próximas: ${upcoming.ifBlank { "Atualizado" }}")
      if (growth != null) {
        appendLine("Última medição (${growth.date}, ${growth.ageMonths}m): Peso ${growth.weightKg}kg, Altura ${growth.heightCm}cm, P.Cefálico ${growth.headCircumferenceCm}cm (${growth.nutritionalStatus})")
      }
      appendLine("Medicação ativa: ${meds.ifBlank { "Nenhuma" }}")
      appendLine("Consultas recentes: ${cons.ifBlank { "Sem registo" }}")
      appendLine("Antecedentes registados: ${history.ifBlank { "Nenhum" }}")
      appendLine("Marcos de desenvolvimento pendentes de acompanhamento: $pendingMilestones")
    }
  }
}
