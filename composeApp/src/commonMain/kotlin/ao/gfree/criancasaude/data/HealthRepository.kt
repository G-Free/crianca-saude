package ao.gfree.criancasaude.data

import ao.gfree.criancasaude.core.DateUtils
import ao.gfree.criancasaude.core.isValidId
import ao.gfree.criancasaude.core.newId
import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.core.pad2
import ao.gfree.criancasaude.data.local.LOCAL_OWNER
import ao.gfree.criancasaude.data.local.RecordKind
import ao.gfree.criancasaude.data.local.RecordStore
import ao.gfree.criancasaude.data.local.StoreJson
import ao.gfree.criancasaude.data.remote.AppUser
import ao.gfree.criancasaude.data.remote.CloudApi
import ao.gfree.criancasaude.data.remote.CreateShareResponse
import ao.gfree.criancasaude.data.remote.SyncEngine
import ao.gfree.criancasaude.data.remote.SyncStatus
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.AppLog
import ao.gfree.criancasaude.security.BlobVault
import ao.gfree.criancasaude.security.SecureSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Fonte única de verdade para a UI. Todos os dados vivem na base local cifrada e são
 * sincronizados com a base de dados (Supabase/Postgres) da conta do utilizador (ver [SyncEngine]).
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class HealthRepository(
  private val store: RecordStore,
  private val prefs: SecureSettings,
  private val sync: SyncEngine,
  private val cloud: CloudApi,
  private val vault: BlobVault,
  private val scope: CoroutineScope,
) {
  private val owner = MutableStateFlow(LOCAL_OWNER)
  private val _user = MutableStateFlow<AppUser?>(null)
  val user: StateFlow<AppUser?> = _user.asStateFlow()
  private var pushJob: Job? = null
  private var loopJob: Job? = null

  // ---------- Fluxos base ----------
  private fun <T> kindFlow(kind: RecordKind, serializer: KSerializer<T>): StateFlow<List<T>> =
    owner.flatMapLatest { store.observe(it, kind, serializer) }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  private fun <T> groupByChild(flow: Flow<List<T>>, childIdOf: (T) -> String): StateFlow<Map<String, List<T>>> =
    flow.map { list -> list.groupBy(childIdOf) }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

  val children: StateFlow<List<Child>> = kindFlow(RecordKind.CHILD, Child.serializer())
    .map { it.sortedBy { c -> c.fullName.lowercase() } }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  private val _selectedChildId = MutableStateFlow(prefs.get("ui.selectedChild") ?: "")
  val selectedChildId: StateFlow<String> = combine(_selectedChildId, children) { sel, list ->
    if (list.any { it.id == sel }) sel else list.firstOrNull()?.id ?: ""
  }.stateIn(scope, SharingStarted.Eagerly, "")

  val vaccines: StateFlow<Map<String, List<VaccineRecord>>> = groupByChild(
    kindFlow(RecordKind.VACCINE, VaccineRecord.serializer()).map { list ->
      val today = DateUtils.todayIso()
      list.map { ReferenceData.refreshVaccineStatus(it, today) }.sortedWith(compareBy({ it.targetAgeMonths }, { it.vaccineName }))
    },
  ) { it.childId }

  val growthRecords = groupByChild(
    kindFlow(RecordKind.GROWTH, GrowthRecord.serializer()).map { it.sortedWith(compareBy({ g -> g.ageMonths }, { g -> g.date })) },
  ) { it.childId }
  val medications = groupByChild(kindFlow(RecordKind.MEDICATION, Medication.serializer())) { it.childId }
  val consultations = groupByChild(
    kindFlow(RecordKind.CONSULTATION, Consultation.serializer()).map { it.sortedByDescending { c -> c.date } },
  ) { it.childId }
  val clinicalExams = groupByChild(
    kindFlow(RecordKind.EXAM, ClinicalExam.serializer()).map { it.sortedByDescending { e -> e.date } },
  ) { it.childId }
  val diaryEntries = groupByChild(
    kindFlow(RecordKind.DIARY, ClinicalDiaryEntry.serializer()).map { it.sortedByDescending { d -> d.createdAt } },
  ) { it.childId }
  val babyRoutines = groupByChild(
    kindFlow(RecordKind.ROUTINE, BabyRoutineEntry.serializer()).map { it.sortedByDescending { r -> r.date + r.time } },
  ) { it.childId }
  val clinicalHistoryEvents = groupByChild(
    kindFlow(RecordKind.HISTORY, ClinicalHistoryEvent.serializer()).map { it.sortedByDescending { h -> h.date } },
  ) { it.childId }
  val attachments = groupByChild(
    kindFlow(RecordKind.ATTACHMENT, ClinicalAttachment.serializer()).map { it.sortedByDescending { a -> a.date } },
  ) { it.childId }

  val healthGoals: StateFlow<Map<String, HealthGoal>> =
    kindFlow(RecordKind.GOAL, HealthGoal.serializer()).map { list ->
      val today = DateUtils.todayIso()
      list.associate { g ->
        // Os contadores diários reiniciam quando muda o dia.
        g.childId to if (g.lastUpdatedDate.isNotBlank() && g.lastUpdatedDate != today) g.copy(hydrationCurrentMl = 0, activityCurrentMinutes = 0) else g
      }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

  /** Marcos guardados; se a criança ainda não tem nenhum, mostra-se a lista de referência. */
  val milestones: StateFlow<Map<String, List<DevelopmentalMilestone>>> =
    combine(kindFlow(RecordKind.MILESTONE, DevelopmentalMilestone.serializer()), children) { stored, kids ->
      val byChild = stored.groupBy { it.childId }
      kids.associate { c ->
        val saved = byChild[c.id].orEmpty()
        val merged = ReferenceData.milestonesFor(c.id).map { t -> saved.firstOrNull { it.id == t.id } ?: t } +
          saved.filter { s -> ReferenceData.milestonesFor(c.id).none { it.id == s.id } }
        c.id to merged.sortedBy { it.targetAgeMonths }
      }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

  val doctors: StateFlow<List<DoctorContact>> = kindFlow(RecordKind.DOCTOR, DoctorContact.serializer())

  val consents: StateFlow<List<ConsentSetting>> = kindFlow(RecordKind.CONSENT, ConsentSetting.serializer()).map { stored ->
    DEFAULT_CONSENTS.map { d -> stored.firstOrNull { it.id == d.id }?.copy(title = d.title, description = d.description) ?: d }
  }.stateIn(scope, SharingStarted.Eagerly, DEFAULT_CONSENTS)

  private val _shares = MutableStateFlow<List<AccessShare>>(emptyList())
  val shares: StateFlow<List<AccessShare>> = _shares.asStateFlow()

  private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
  val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

  val pendingOfflineOpsCount: StateFlow<Int> = owner.flatMapLatest { store.pendingCount(it) }
    .stateIn(scope, SharingStarted.Eagerly, 0)

  val syncStatus: StateFlow<SyncStatus> = sync.status
  val isCloudSynced: StateFlow<Boolean> = sync.status.map { it is SyncStatus.Synced }.stateIn(scope, SharingStarted.Eagerly, false)

  // Preferências locais (cifradas)
  private val _favoriteFacilityIds = MutableStateFlow(readStringSet("ui.favorites"))
  val favoriteFacilityIds: StateFlow<Set<String>> = _favoriteFacilityIds.asStateFlow()
  private val _readNotificationIds = MutableStateFlow(readStringSet("ui.readNotifications"))
  val readNotificationIds: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()
  private val _userReferencePoint = MutableStateFlow(readGeo())
  val userReferencePoint: StateFlow<Pair<Double, Double>?> = _userReferencePoint.asStateFlow()
  private val _userReferenceLabel = MutableStateFlow(prefs.get("geo.label") ?: "Luanda • Rangel")
  val userReferenceLabel: StateFlow<String> = _userReferenceLabel.asStateFlow()
  private val _activePlanTier = MutableStateFlow(prefs.get("plan.tier") ?: "FAMILIA")
  val activePlanTier: StateFlow<String> = _activePlanTier.asStateFlow()

  private val userFacilities = kindFlow(RecordKind.FACILITY, HealthDirectoryFacility.serializer())
  val directoryFacilities: StateFlow<List<HealthDirectoryFacility>> = userFacilities.map { own ->
    own + ReferenceData.HEALTH_DIRECTORY_ANGOLA
  }.stateIn(scope, SharingStarted.Eagerly, ReferenceData.HEALTH_DIRECTORY_ANGOLA)

  val activeRole: StateFlow<UserRole> = _user.map { it?.role ?: UserRole.PARENT }.stateIn(scope, SharingStarted.Eagerly, UserRole.PARENT)

  private val currentOwner: String get() = owner.value

  // ---------- Sessão ----------
  /** Chamado quando o estado de autenticação muda. A app só funciona com sessão iniciada. */
  suspend fun onAuthChanged(newUser: AppUser?) {
    _user.value = newUser
    loopJob?.cancel()
    if (newUser == null) {
      owner.value = LOCAL_OWNER
      _shares.value = emptyList()
      _auditLogs.value = emptyList()
      sync.setLocalOnly()
      return
    }
    store.adoptLocalData(newUser.uid)
    owner.value = newUser.uid
    // Sincronização contínua enquanto houver sessão: logo ao entrar e depois a cada minuto.
    loopJob = scope.launch {
      while (true) {
        runSync(newUser.uid)
        delay(SYNC_INTERVAL_MS)
      }
    }
  }

  private suspend fun runSync(uid: String): Result<Int> {
    val result = sync.syncNow(uid)
    if (result.isSuccess) refreshServerViews(uid)
    return result
  }

  /** Atualiza as listas que vivem só no servidor (partilhas ativas e auditoria). */
  suspend fun refreshServerViews(uid: String? = _user.value?.uid) {
    if (uid == null) return
    runCatching { cloud.listShares(uid) }.onSuccess { _shares.value = it }
    runCatching { cloud.listAudit() }.onSuccess { _auditLogs.value = it }
  }

  /** Termina a sessão apagando todos os dados deste dispositivo (os dados na conta mantêm-se). */
  suspend fun wipeLocalData() {
    loopJob?.cancel()
    pushJob?.cancel()
    store.wipeAll()
    vault.deleteAll()
    prefs.clear()
    _favoriteFacilityIds.value = emptySet()
    _readNotificationIds.value = emptySet()
    _selectedChildId.value = ""
    _shares.value = emptyList()
    _auditLogs.value = emptyList()
    owner.value = LOCAL_OWNER
    _user.value = null
  }

  /** Envia alterações com um pequeno atraso para agrupar escritas seguidas. */
  fun requestSync(delayMs: Long = 1_500) {
    val u = _user.value ?: return
    pushJob?.cancel()
    pushJob = scope.launch {
      delay(delayMs)
      runSync(u.uid)
    }
  }

  suspend fun syncPendingOfflineChanges(): Result<Int> {
    val u = _user.value ?: return Result.failure(IllegalStateException("Inicie sessão para sincronizar."))
    return runSync(u.uid)
  }

  // ---------- Escrita genérica ----------
  private fun <T> save(kind: RecordKind, id: String, childId: String, serializer: KSerializer<T>, value: T) {
    val o = currentOwner
    scope.launch {
      runCatching { store.put(o, kind, id, childId, serializer, value) }
        .onFailure { AppLog.e("Repo", "Falha ao guardar ${kind.name}", it) }
      requestSync()
    }
  }

  private fun remove(kind: RecordKind, id: String) {
    val o = currentOwner
    scope.launch {
      runCatching { store.delete(o, kind, id) }.onFailure { AppLog.e("Repo", "Falha ao apagar ${kind.name}", it) }
      requestSync()
    }
  }

  private val uidOrEmpty: String get() = _user.value?.uid ?: ""

  // ---------- Crianças ----------
  fun selectChild(childId: String) {
    _selectedChildId.value = childId
    prefs.put("ui.selectedChild", childId)
  }

  fun validateChild(child: Child): String? {
    val name = child.fullName.trim()
    return when {
      name.length !in 2..120 -> "O nome completo deve ter entre 2 e 120 caracteres."
      !DateUtils.isIsoDate(child.birthDate.trim()) -> "Data de nascimento inválida. Use o formato AAAA-MM-DD."
      child.birthDate.trim() > DateUtils.todayIso() -> "A data de nascimento não pode ser no futuro."
      child.gender !in setOf("M", "F") -> "Indique o sexo da criança."
      child.bloodType.length > 10 -> "Grupo sanguíneo inválido."
      else -> null
    }
  }

  /** Regista a criança com calendário PAV, metas e marcos iniciais. */
  fun addChild(newChild: Child): Result<Child> {
    validateChild(newChild)?.let { return Result.failure(IllegalArgumentException(it)) }
    val id = newChild.id.takeIf { isValidId(it) } ?: newId()
    val child = newChild.copy(
      id = id,
      userId = uidOrEmpty,
      fullName = newChild.fullName.trim(),
      birthDate = newChild.birthDate.trim(),
      bloodType = newChild.bloodType.trim(),
      updatedAt = nowMillis(),
    )
    val o = currentOwner
    scope.launch {
      store.put(o, RecordKind.CHILD, id, id, Child.serializer(), child)
      ReferenceData.pavScheduleFor(id, child.birthDate, uidOrEmpty).forEach { v ->
        store.put(o, RecordKind.VACCINE, v.id, id, VaccineRecord.serializer(), v)
      }
      val goal = HealthGoal(id = "goal-$id", childId = id, userId = uidOrEmpty, lastUpdatedDate = DateUtils.todayIso())
      store.put(o, RecordKind.GOAL, goal.id, id, HealthGoal.serializer(), goal)
      requestSync()
    }
    selectChild(id)
    return Result.success(child)
  }

  /** Mantido para compatibilidade com o ecrã de perfil. */
  suspend fun registerChildInFirestore(newChild: Child): Result<Child> = addChild(newChild)

  fun updateChild(updated: Child): Result<Child> {
    validateChild(updated)?.let { return Result.failure(IllegalArgumentException(it)) }
    val child = updated.copy(userId = uidOrEmpty.ifBlank { updated.userId }, updatedAt = nowMillis())
    save(RecordKind.CHILD, child.id, child.id, Child.serializer(), child)
    return Result.success(child)
  }

  fun deleteChild(childId: String) {
    val o = currentOwner
    scope.launch {
      attachments.value[childId].orEmpty().forEach { vault.delete(it.uriString) }
      store.deleteChildCascade(o, childId)
      requestSync()
    }
    if (_selectedChildId.value == childId) selectChild(children.value.firstOrNull { it.id != childId }?.id ?: "")
  }

  // ---------- Vacinas ----------
  fun updateVaccineStatus(
    childId: String,
    vaccineId: String,
    newStatus: String,
    lot: String,
    post: String,
    vaccinator: String,
    administeredDate: String = DateUtils.todayIso(),
    manufacturer: String = "",
  ) {
    val current = vaccines.value[childId]?.firstOrNull { it.id == vaccineId } ?: return
    val status = newStatus.takeIf { it in setOf("COMPLETED", "UPCOMING", "OVERDUE") } ?: return
    val date = if (status == "COMPLETED") administeredDate.takeIf { DateUtils.isIsoDate(it) } ?: DateUtils.todayIso() else ""
    val updated = current.copy(
      status = status,
      administeredDate = date,
      batchNumber = lot.ifBlank { current.batchNumber }.take(50),
      manufacturer = manufacturer.ifBlank { current.manufacturer }.take(100),
      healthPost = post.ifBlank { current.healthPost }.take(150),
      vaccinatorName = vaccinator.ifBlank { current.vaccinatorName }.take(100),
      userId = uidOrEmpty,
      updatedAt = nowMillis(),
    )
    save(RecordKind.VACCINE, updated.id, childId, VaccineRecord.serializer(), updated)
  }

  fun markVaccineAdministered(childId: String, vaccineId: String, administeredDate: String, lot: String = "", post: String = "", vaccinator: String = "", manufacturer: String = "") =
    updateVaccineStatus(childId, vaccineId, "COMPLETED", lot, post, vaccinator, administeredDate, manufacturer)

  // ---------- Crescimento ----------
  fun validateGrowth(weight: Double, height: Double, head: Double, ageMonths: Int): String? = when {
    weight <= 0.0 || weight > 200.0 -> "Peso deve estar entre 0,1 e 200 kg."
    height <= 0.0 || height > 250.0 -> "Altura deve estar entre 1 e 250 cm."
    head < 0.0 || head > 100.0 -> "Perímetro cefálico deve estar entre 0 e 100 cm."
    ageMonths !in 0..240 -> "Idade em meses deve estar entre 0 e 240."
    else -> null
  }

  suspend fun addGrowthRecordToFirestore(
    childId: String, date: String, ageMonths: Int, weight: Double, height: Double, head: Double, notes: String,
  ): Result<GrowthRecord> {
    validateGrowth(weight, height, head, ageMonths)?.let { return Result.failure(IllegalArgumentException(it)) }
    val record = GrowthRecord(
      id = newId(),
      userId = uidOrEmpty,
      childId = childId,
      date = date.trim().takeIf { DateUtils.isIsoDate(it) } ?: DateUtils.todayIso(),
      ageMonths = ageMonths,
      weightKg = weight,
      heightCm = height,
      headCircumferenceCm = head,
      // A classificação nutricional exige as tabelas OMS por idade/sexo; até lá fica por avaliar.
      nutritionalStatus = "NOT_ASSESSED",
      notes = notes.trim().take(500),
      updatedAt = nowMillis(),
    )
    store.put(currentOwner, RecordKind.GROWTH, record.id, childId, GrowthRecord.serializer(), record)
    requestSync(0)
    return Result.success(record)
  }

  fun addGrowthRecord(childId: String, weight: Double, height: Double, head: Double, notes: String) {
    val birth = children.value.firstOrNull { it.id == childId }?.birthDate.orEmpty()
    val age = DateUtils.ageInMonths(birth).coerceIn(0, 240)
    scope.launch { addGrowthRecordToFirestore(childId, DateUtils.todayIso(), age, weight, height, head, notes) }
  }

  suspend fun fetchGrowthHistoryFromFirestore(childId: String): Result<List<GrowthRecord>> {
    _user.value?.let { runSync(it.uid) }
    return Result.success(growthRecords.value[childId].orEmpty())
  }

  // ---------- Registos clínicos ----------
  fun addConsultation(childId: String, consultation: Consultation) {
    val c = consultation.copy(id = consultation.id.takeIf { isValidId(it) } ?: newId(), childId = childId, userId = uidOrEmpty, updatedAt = nowMillis())
    save(RecordKind.CONSULTATION, c.id, childId, Consultation.serializer(), c)
  }

  fun addExam(childId: String, exam: ClinicalExam) {
    val e = exam.copy(id = exam.id.takeIf { isValidId(it) } ?: newId(), childId = childId, userId = uidOrEmpty, updatedAt = nowMillis())
    save(RecordKind.EXAM, e.id, childId, ClinicalExam.serializer(), e)
  }

  fun addMedication(childId: String, medication: Medication) {
    val dosesPerDay = (24 / medication.frequencyHours.coerceIn(1, 72)).coerceAtLeast(1)
    val m = medication.copy(
      id = medication.id.takeIf { isValidId(it) } ?: newId(),
      childId = childId,
      userId = uidOrEmpty,
      startDate = medication.startDate.takeIf { DateUtils.isIsoDate(it) } ?: DateUtils.todayIso(),
      totalDosesToday = dosesPerDay,
      nextDoseTime = medication.nextDoseTime.ifBlank { DateUtils.nowTime() },
      updatedAt = nowMillis(),
    )
    save(RecordKind.MEDICATION, m.id, childId, Medication.serializer(), m)
  }

  fun markMedicationTaken(childId: String, medicationId: String) {
    val med = medications.value[childId]?.firstOrNull { it.id == medicationId } ?: return
    val now = DateUtils.nowTime()
    val (h, min) = now.split(":").map { it.toInt() }
    val nextHour = (h + med.frequencyHours) % 24
    val updated = med.copy(
      dosesTakenToday = (med.dosesTakenToday + 1).coerceAtMost(med.totalDosesToday.coerceAtLeast(1)),
      lastTakenTimestamp = DateUtils.nowLabel(),
      nextDoseTime = "${nextHour.pad2()}:${min.pad2()}",
      updatedAt = nowMillis(),
    )
    save(RecordKind.MEDICATION, med.id, childId, Medication.serializer(), updated)
  }

  fun postponeMedication(childId: String, medicationId: String) {
    val med = medications.value[childId]?.firstOrNull { it.id == medicationId } ?: return
    val base = med.nextDoseTime.takeIf { Regex("^\\d{2}:\\d{2}$").matches(it) } ?: DateUtils.nowTime()
    val (h, m) = base.split(":").map { it.toInt() }
    val total = (h * 60 + m + 15) % (24 * 60)
    save(RecordKind.MEDICATION, med.id, childId, Medication.serializer(), med.copy(nextDoseTime = "${(total / 60).pad2()}:${(total % 60).pad2()}", updatedAt = nowMillis()))
  }

  fun addDiaryEntry(
    childId: String, vaccineId: String, vaccineName: String, date: String, time: String, temperature: Double,
    symptoms: List<String>, severity: String, actionTaken: String, notes: String,
  ) {
    val entry = ClinicalDiaryEntry(
      id = newId(), childId = childId, vaccineId = vaccineId, vaccineName = vaccineName,
      date = date.takeIf { DateUtils.isIsoDate(it) } ?: DateUtils.todayIso(), time = time.take(5),
      temperature = temperature.coerceIn(0.0, 45.0), symptoms = symptoms.take(20).map { it.take(60) },
      severity = severity, actionTaken = actionTaken.take(300), notes = notes.take(500), createdAt = nowMillis(),
    )
    save(RecordKind.DIARY, entry.id, childId, ClinicalDiaryEntry.serializer(), entry)
  }

  fun deleteDiaryEntry(childId: String, entryId: String) = remove(RecordKind.DIARY, entryId)

  // ---------- Metas diárias ----------
  private fun goalFor(childId: String): HealthGoal =
    healthGoals.value[childId] ?: HealthGoal(id = "goal-$childId", childId = childId, userId = uidOrEmpty)

  fun addWater(childId: String, amountMl: Int) {
    val g = goalFor(childId)
    val newCurrent = (g.hydrationCurrentMl + amountMl).coerceIn(0, 10_000)
    val reached = g.hydrationCurrentMl < g.hydrationTargetMl && newCurrent >= g.hydrationTargetMl
    val updated = g.copy(
      hydrationCurrentMl = newCurrent,
      streakDays = if (reached) g.streakDays + 1 else g.streakDays,
      lastUpdatedDate = DateUtils.todayIso(),
      userId = uidOrEmpty,
      updatedAt = nowMillis(),
    )
    save(RecordKind.GOAL, updated.id, childId, HealthGoal.serializer(), updated)
  }

  fun addPlayMinutes(childId: String, minutes: Int) {
    val g = goalFor(childId)
    val updated = g.copy(
      activityCurrentMinutes = (g.activityCurrentMinutes + minutes).coerceIn(0, 1440),
      lastUpdatedDate = DateUtils.todayIso(),
      userId = uidOrEmpty,
      updatedAt = nowMillis(),
    )
    save(RecordKind.GOAL, updated.id, childId, HealthGoal.serializer(), updated)
  }

  // ---------- Médicos ----------
  fun addDoctor(doctor: DoctorContact) {
    val d = doctor.copy(id = doctor.id.takeIf { isValidId(it) } ?: newId(), userId = uidOrEmpty, updatedAt = nowMillis())
    save(RecordKind.DOCTOR, d.id, "", DoctorContact.serializer(), d)
  }

  // ---------- Partilha com profissionais (servidor) ----------
  suspend fun createShare(childId: String, doctorTitle: String, modules: String, duration: String): Result<CreateShareResponse> {
    if (_user.value == null) return Result.failure(IllegalStateException("Inicie sessão para partilhar com um profissional."))
    if (consents.value.firstOrNull { it.id == CONSENT_SHARE }?.granted != true) {
      return Result.failure(IllegalStateException("Ative primeiro o consentimento de partilha com profissionais."))
    }
    val hours = Regex("(\\d+)").find(duration)?.value?.toIntOrNull()?.let { if (duration.contains("dia")) it * 24 else it } ?: 24
    val mods = modules.split(",").map { it.trim() }.filter { it.isNotBlank() }
    // Garante que a criança já está na nuvem antes de partilhar.
    syncPendingOfflineChanges()
    return runCatching { cloud.createShare(childId, doctorTitle, mods, hours.coerceIn(1, 24 * 7)) }
      .onSuccess { refreshServerViews() }
  }

  suspend fun revokeShare(shareId: String): Result<Unit> =
    runCatching { cloud.revokeShare(shareId) }.onSuccess { refreshServerViews() }

  // ---------- Consentimentos e notificações ----------
  fun toggleConsent(consentId: String, granted: Boolean) {
    val base = consents.value.firstOrNull { it.id == consentId } ?: return
    if (consentId == CONSENT_AUDIT || consentId == CONSENT_CLOUD) return // obrigatórios
    val updated = base.copy(granted = granted, updatedAtLabel = DateUtils.nowLabel())
    save(RecordKind.CONSENT, consentId, "", ConsentSetting.serializer(), updated)
  }

  fun isConsentGranted(id: String): Boolean = consents.value.firstOrNull { it.id == id }?.granted == true

  fun markNotificationRead(id: String) = markAllNotificationsRead(listOf(id))
  fun markAllNotificationsRead(ids: List<String>) {
    _readNotificationIds.value = _readNotificationIds.value + ids
    writeStringSet("ui.readNotifications", _readNotificationIds.value.toList().takeLast(500).toSet())
  }

  // ---------- Desenvolvimento e rotinas ----------
  fun toggleMilestoneAchieved(childId: String, milestoneId: String, achieved: Boolean, notes: String = "") {
    val m = milestones.value[childId]?.firstOrNull { it.id == milestoneId } ?: return
    val updated = m.copy(
      achieved = achieved,
      achievedDate = if (achieved) DateUtils.todayIso() else "",
      observerName = _user.value?.displayName ?: m.observerName.ifBlank { "Encarregado" },
      observerRole = activeRole.value.titlePt,
      notes = notes.ifBlank { m.notes }.take(500),
    )
    save(RecordKind.MILESTONE, m.id, childId, DevelopmentalMilestone.serializer(), updated)
  }

  fun addMilestone(childId: String, milestone: DevelopmentalMilestone) {
    val m = milestone.copy(id = milestone.id.takeIf { isValidId(it) } ?: newId(), childId = childId)
    save(RecordKind.MILESTONE, m.id, childId, DevelopmentalMilestone.serializer(), m)
  }

  fun addBabyRoutineEntry(childId: String, entry: BabyRoutineEntry) {
    val e = entry.copy(id = entry.id.takeIf { isValidId(it) } ?: newId(), childId = childId)
    save(RecordKind.ROUTINE, e.id, childId, BabyRoutineEntry.serializer(), e)
  }

  fun deleteBabyRoutineEntry(childId: String, entryId: String) = remove(RecordKind.ROUTINE, entryId)

  fun addClinicalHistoryEvent(childId: String, event: ClinicalHistoryEvent) {
    val e = event.copy(id = event.id.takeIf { isValidId(it) } ?: newId(), childId = childId)
    save(RecordKind.HISTORY, e.id, childId, ClinicalHistoryEvent.serializer(), e)
  }

  fun deleteClinicalHistoryEvent(childId: String, eventId: String) = remove(RecordKind.HISTORY, eventId)

  // ---------- Anexos (ficheiros cifrados, só no dispositivo) ----------
  fun addAttachment(childId: String, attachment: ClinicalAttachment, bytes: ByteArray? = null) {
    val id = attachment.id.takeIf { isValidId(it) } ?: newId()
    val blobName = if (bytes != null) "att-$id" else attachment.uriString
    scope.launch {
      if (bytes != null) vault.write(blobName, bytes)
      store.put(currentOwner, RecordKind.ATTACHMENT, id, childId, ClinicalAttachment.serializer(), attachment.copy(id = id, childId = childId, uriString = blobName))
    }
  }

  fun deleteAttachment(childId: String, attachmentId: String) {
    val att = attachments.value[childId]?.firstOrNull { it.id == attachmentId }
    scope.launch {
      att?.uriString?.takeIf { it.isNotBlank() }?.let { vault.delete(it) }
      store.delete(currentOwner, RecordKind.ATTACHMENT, attachmentId)
    }
  }

  suspend fun loadAttachment(blobName: String): ByteArray? = vault.read(blobName)

  // ---------- Directório de unidades ----------
  fun addDirectoryFacility(facility: HealthDirectoryFacility) {
    val f = facility.copy(
      id = facility.id.takeIf { isValidId(it) } ?: newId(),
      verificationStatus = FacilityVerificationStatus.PENDING_VALIDATION,
      verified = false,
    )
    scope.launch {
      store.put(currentOwner, RecordKind.FACILITY, f.id, "", HealthDirectoryFacility.serializer(), f, sync = false)
      if (_user.value != null) {
        runCatching { cloud.suggestFacility(StoreJson.encodeToString(HealthDirectoryFacility.serializer(), f)) }
      }
    }
  }

  fun toggleFavoriteFacility(facilityId: String) {
    val cur = _favoriteFacilityIds.value
    _favoriteFacilityIds.value = if (facilityId in cur) cur - facilityId else cur + facilityId
    writeStringSet("ui.favorites", _favoriteFacilityIds.value)
  }

  fun setUserGeoReference(label: String, lat: Double, lng: Double) {
    _userReferenceLabel.value = label
    _userReferencePoint.value = lat to lng
    prefs.put("geo.label", label)
    prefs.put("geo.point", "$lat,$lng")
  }

  fun submitFacilityCorrectionReport(facilityId: String, facilityName: String, fieldReported: String, details: String) {
    if (_user.value == null) return
    scope.launch { runCatching { cloud.reportFacility(facilityId, facilityName, fieldReported, details.trim()) } }
  }

  /** Validação editorial: só disponível para administradores (papel atribuído pelo servidor). */
  fun updateFacilityVerificationStatus(facilityId: String, newStatus: FacilityVerificationStatus, note: String = "") {
    if (activeRole.value != UserRole.ADMIN) return
    val fac = userFacilities.value.firstOrNull { it.id == facilityId } ?: return
    val updated = fac.copy(
      verificationStatus = newStatus,
      verified = newStatus == FacilityVerificationStatus.VERIFIED,
      lastConfirmedDate = if (newStatus == FacilityVerificationStatus.VERIFIED) DateUtils.todayIso() else fac.lastConfirmedDate,
      verificationNote = note.ifBlank { fac.verificationNote },
    )
    scope.launch { store.put(currentOwner, RecordKind.FACILITY, fac.id, "", HealthDirectoryFacility.serializer(), updated, sync = false) }
  }

  fun selectPlanTier(tierCode: String) {
    _activePlanTier.value = tierCode
    prefs.put("plan.tier", tierCode)
  }

  // ---------- Assistente ----------
  fun buildAssistantChildContext(childId: String): String {
    val child = children.value.firstOrNull { it.id == childId } ?: return ""
    return AssistantContextBuilder.build(
      child = child,
      vaccines = vaccines.value[childId].orEmpty(),
      growth = growthRecords.value[childId].orEmpty(),
      medications = medications.value[childId].orEmpty(),
      consultations = consultations.value[childId].orEmpty(),
      history = clinicalHistoryEvents.value[childId].orEmpty(),
      milestones = milestones.value[childId].orEmpty(),
    )
  }

  // ---------- Exportação ----------
  /** Exportação local completa (JSON legível) para o direito de portabilidade. */
  suspend fun exportLocalJson(): String {
    val o = currentOwner
    val out = buildString {
      append("{\n")
      append("  \"exportadoEm\": \"${DateUtils.nowLabel()}\",\n")
      RecordKind.entries.forEachIndexed { i, kind ->
        val rows = store.entities(o, kind)
        append("  \"${kind.name.lowercase()}\": [")
        append(rows.mapNotNull { row -> runCatching { decodeAny(kind, row.payload) }.getOrNull() }.joinToString(","))
        append("]")
        if (i < RecordKind.entries.size - 1) append(",")
        append("\n")
      }
      append("}\n")
    }
    return out
  }

  private fun decodeAny(kind: RecordKind, payload: ByteArray): String? {
    fun <T> enc(s: KSerializer<T>): String? = store.decode(s, payload)?.let { StoreJson.encodeToString(s, it) }
    return when (kind) {
      RecordKind.CHILD -> enc(Child.serializer())
      RecordKind.VACCINE -> enc(VaccineRecord.serializer())
      RecordKind.GROWTH -> enc(GrowthRecord.serializer())
      RecordKind.MEDICATION -> enc(Medication.serializer())
      RecordKind.CONSULTATION -> enc(Consultation.serializer())
      RecordKind.EXAM -> enc(ClinicalExam.serializer())
      RecordKind.DIARY -> enc(ClinicalDiaryEntry.serializer())
      RecordKind.GOAL -> enc(HealthGoal.serializer())
      RecordKind.DOCTOR -> enc(DoctorContact.serializer())
      RecordKind.MILESTONE -> enc(DevelopmentalMilestone.serializer())
      RecordKind.ROUTINE -> enc(BabyRoutineEntry.serializer())
      RecordKind.HISTORY -> enc(ClinicalHistoryEvent.serializer())
      RecordKind.CONSENT -> enc(ConsentSetting.serializer())
      RecordKind.ATTACHMENT -> enc(ClinicalAttachment.serializer())
      RecordKind.FACILITY -> enc(HealthDirectoryFacility.serializer())
    }
  }

  // ---------- Utilitários de preferências ----------
  private fun readStringSet(key: String): Set<String> = runCatching {
    prefs.get(key)?.let { StoreJson.decodeFromString(ListSerializer(String.serializer()), it).toSet() }
  }.getOrNull() ?: emptySet()

  private fun writeStringSet(key: String, value: Set<String>) =
    prefs.put(key, StoreJson.encodeToString(ListSerializer(String.serializer()), value.toList()))

  private fun readGeo(): Pair<Double, Double>? = prefs.get("geo.point")?.split(",")?.let {
    val lat = it.getOrNull(0)?.toDoubleOrNull()
    val lng = it.getOrNull(1)?.toDoubleOrNull()
    if (lat != null && lng != null) lat to lng else null
  }

  companion object {
    const val CONSENT_CLOUD = "consent_cloud_sync"
    private const val SYNC_INTERVAL_MS = 60_000L
    const val CONSENT_SHARE = "consent_clinical_share"
    const val CONSENT_ALERTS = "consent_vaccine_alerts"
    const val CONSENT_AUDIT = "consent_audit_trail"
    const val CONSENT_AI = "consent_ai_assistant"

    val DEFAULT_CONSENTS = listOf(
      ConsentSetting(CONSENT_CLOUD, "Sincronização segura na nuvem", "Os registos ficam guardados na sua conta (ligação cifrada, acesso isolado por utilizador) e cifrados neste dispositivo. Necessário para usar a app e recuperar os dados noutro telemóvel.", true, "Obrigatório"),
      ConsentSetting(CONSENT_SHARE, "Partilha temporária com profissionais de saúde", "Permite gerar códigos temporários (com validade e módulos escolhidos por si) para pediatras e enfermeiros verificados.", false, "Desativado"),
      ConsentSetting(CONSENT_ALERTS, "Lembretes de vacinação e consultas (PAV)", "Mostra alertas sobre doses previstas, em atraso e datas de retorno médico.", true, "Predefinição"),
      ConsentSetting(CONSENT_AI, "Assistente IA (Gemini)", "Envia um resumo pseudonimizado (sem nome, contactos nem data de nascimento) para o modelo de IA gerar respostas. Pode revogar a qualquer momento.", false, "Desativado"),
      ConsentSetting(CONSENT_AUDIT, "Registo de auditoria", "Regista no servidor quem alterou ou consultou registos clínicos e quando. Obrigatório para a integridade clínica.", true, "Obrigatório"),
    )
  }
}
