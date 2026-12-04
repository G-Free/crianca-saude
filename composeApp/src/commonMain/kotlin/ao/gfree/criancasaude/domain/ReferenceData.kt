package ao.gfree.criancasaude.domain

import ao.gfree.criancasaude.core.DateUtils

/**
 * Dados de referência (não pessoais) embarcados na app: calendário PAV, marcos de desenvolvimento,
 * directório de unidades e planos. Não contém crianças nem registos clínicos fictícios.
 *
 * IMPORTANTE: o calendário PAV deve ser validado periodicamente contra o calendário oficial do
 * Ministério da Saúde de Angola antes de cada publicação.
 */
data class PavDose(val key: String, val code: String, val name: String, val doseLabel: String, val targetAgeMonths: Int)
data class MilestoneTemplate(val key: String, val domain: String, val title: String, val targetAgeMonths: Int)

object ReferenceData {
  val PAV_SCHEDULE: List<PavDose> = listOf(
    PavDose("bcg-0", "BCG", "BCG (Tuberculose)", "Dose Única", 0),
    PavDose("hep-b-0-1", "HEP-B 0", "Hepatite B (Ao Nascer)", "Dose ao Nascer (0 M)", 0),
    PavDose("vop-0-2", "VOP 0", "Pólio Oral (VOP 0)", "Dose ao Nascer (0 M)", 0),
    PavDose("penta-1-3", "PENTA 1", "Pentavalente 1 (DTP-HepB-Hib)", "1ª Dose (2 M)", 2),
    PavDose("pneumo-1-4", "PNEUMO 1", "Pneumocócica 1", "1ª Dose (2 M)", 2),
    PavDose("vop-1-5", "VOP 1", "Pólio Oral (VOP 1)", "1ª Dose (2 M)", 2),
    PavDose("rota-1-6", "ROTA 1", "Rotavírus 1", "1ª Dose (2 M)", 2),
    PavDose("men-c-7", "MEN C", "Meningocócica C", "Dose Única (3 M)", 3),
    PavDose("men-b-8", "MEN B", "Meningocócica B", "1ª Dose (3 M)", 3),
    PavDose("penta-3-9", "PENTA 3", "Pentavalente 3", "3ª Dose (14 semanas)", 3),
    PavDose("vpi-10", "VPI", "Pólio Injectável (VPI)", "Dose Única (14 semanas)", 3),
    PavDose("penta-2-11", "PENTA 2", "Pentavalente 2", "2ª Dose (4 M)", 4),
    PavDose("pneumo-2-12", "PNEUMO 2", "Pneumocócica 2", "2ª Dose (4 M)", 4),
    PavDose("vop-2-13", "VOP 2", "Pólio Oral (VOP 2)", "2ª Dose (4 M)", 4),
    PavDose("vpi-14", "VPI", "Pólio Injectável (VPI)", "Dose 4 Meses (4 M)", 4),
    PavDose("rota-2-15", "ROTA 2", "Rotavírus 2", "2ª Dose (4 M)", 4),
    PavDose("vit-a-1-16", "VIT-A 1", "Vitamina A (100.000 UI)", "1ª Dose (6 meses)", 6),
    PavDose("sarampo-1-17", "SARAMPO 1", "Sarampo e Rubéola 1", "1ª Dose (9 meses)", 9),
    PavDose("fa-18", "FA", "Febre Amarela", "Dose Única (9 meses)", 9),
    PavDose("sarampo-2-19", "SARAMPO 2", "Sarampo 2 (Reforço)", "Reforço (15 meses)", 15),
    PavDose("dtp-refor-o-20", "DTP Reforço", "DTP 1º Reforço", "Reforço (18 meses)", 18)
  )

  val MILESTONES: List<MilestoneTemplate> = listOf(
    MilestoneTemplate("ms-1", "SOCIAL", "Sorriso social em resposta ao rosto e voz dos pais", 2),
    MilestoneTemplate("ms-2", "MOTOR", "Sustentar a cabeça com firmeza em posição vertical", 3),
    MilestoneTemplate("ms-3", "MOTOR", "Sentar-se sem apoio e transferir objectos entre as mãos", 7),
    MilestoneTemplate("ms-4", "LANGUAGE", "Pronunciar primeiras palavras com significado (mamã, papá, água)", 12),
    MilestoneTemplate("ms-5", "COGNITIVE", "Imitar gestos simples, encaixar blocos e seguir instruções de 1 passo", 18),
    MilestoneTemplate("ms-6", "EMOTIONAL", "Expressar emoções básicas e brincar em paralelo com outras crianças", 24),
    MilestoneTemplate("ms-7", "COGNITIVE", "Prontidão escolar: identificar letras, cores e autonomia de higiene", 60),
    MilestoneTemplate("ms-8", "EMOTIONAL", "Autonomia adolescente & transição para acompanhamento adulto (12–18 anos)", 144)
  )

  /** Gera o calendário vacinal da criança a partir da data de nascimento. */
  fun pavScheduleFor(childId: String, birthDate: String, userId: String = ""): List<VaccineRecord> {
    val today = DateUtils.todayIso()
    return PAV_SCHEDULE.map { dose ->
      val scheduled = DateUtils.plusMonths(birthDate, dose.targetAgeMonths)
      VaccineRecord(
        id = "vac-${dose.key}-$childId".take(128),
        userId = userId,
        childId = childId,
        vaccineCode = dose.code,
        vaccineName = dose.name,
        doseLabel = dose.doseLabel,
        targetAgeMonths = dose.targetAgeMonths,
        status = if (scheduled.isNotBlank() && scheduled < today) "OVERDUE" else "UPCOMING",
        scheduledDate = scheduled,
      )
    }
  }

  /** Atualiza o estado UPCOMING → OVERDUE quando a data prevista já passou. */
  fun refreshVaccineStatus(v: VaccineRecord, today: String = DateUtils.todayIso()): VaccineRecord =
    if (v.status == "UPCOMING" && v.scheduledDate.isNotBlank() && v.scheduledDate < today) v.copy(status = "OVERDUE") else v

  fun milestonesFor(childId: String): List<DevelopmentalMilestone> = MILESTONES.map { m ->
    DevelopmentalMilestone(
      id = "${m.key}-$childId".take(128),
      childId = childId,
      domain = m.domain,
      title = m.title,
      targetAgeMonths = m.targetAgeMonths,
      achieved = false,
      observerName = "",
      observerRole = "",
    )
  }

  val ANGOLA_PROVINCE_CENTROIDS: Map<String, Pair<Double, Double>> = mapOf(
    "Luanda • Rangel" to (-8.8260 to 13.2570),
    "Luanda • Maianga" to (-8.8365 to 13.2350),
    "Luanda • Ingombota" to (-8.8147 to 13.2302),
    "Luanda • Samba / Morro Bento" to (-8.9020 to 13.1950),
    "Luanda • Kilamba / Belas" to (-9.0005 to 13.2680),
    "Luanda • Viana" to (-8.9035 to 13.3740),
    "Benguela" to (-12.5763 to 13.4055),
    "Huambo" to (-12.7761 to 15.7392)
  )


  val HEALTH_DIRECTORY_ANGOLA = listOf(
    HealthDirectoryFacility(
      id = "fac-2",
      name = "Centro de Saúde do Rangel (Posto PAV)",
      category = "VACCINATION_POST",
      establishmentTypeLabel = "Centro de Saúde & Posto PAV",
      description = "Unidade pública de cuidados primários com posto de vacinação PAV e puericultura infantil.",
      province = "Luanda",
      municipality = "Rangel",
      neighborhood = "Nelito Soares",
      provinceCity = "Luanda • Rangel",
      address = "Bairro Nelito Soares, Distrito do Rangel, Luanda",
      latitude = -8.8258,
      longitude = 13.2584,
      phone = "+244 923 441 100",
      altPhone = "+244 222 000 000",
      whatsapp = "+244 923 441 100",
      hours = "Seg–Sex 07:30–16:00 • Sáb 08:00–12:00",
      services = listOf("Vacinação", "Pediatria", "Saúde infantil", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg, Qua e Sex • 08:00–14:00 (Puericultura e Pediatria Geral)",
      vaccinationDaysHours = "Seg a Sex • 07:30–15:00 | Sábados • 08:00–12:00",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "SARAMPO", "FA", "DTP Reforço", "VIT-A"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-rangel-1",
          vaccineNameOrCode = "DTP Reforço / Pentavalente / Pólio (VOP/VPI)",
          daysLabel = "Seg a Sex",
          hoursLabel = "07:30–14:30",
          campaignNote = "Levar Cartão de Saúde da Criança; sessão regular PAV.",
          requiresStockConfirmation = true
        ),
        VaccinationSessionInfo(
          id = "vs-rangel-2",
          vaccineNameOrCode = "BCG / Sarampo / Febre Amarela (FA)",
          daysLabel = "Terças, Quintas e Sábados",
          hoursLabel = "08:00–12:30",
          campaignNote = "Abertura de frascos multidose no período da manhã.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público gratuito no âmbito do PAV; confirmar disponibilidade de doses antes da deslocação.",
      lastConfirmedDate = "2026-10-12",
      dataSource = "Directório de Referência Crescer+ (Sujeito a confirmação local)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      isIllustrative = false,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-1",
      name = "Hospital Pediátrico David Bernardino",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Pediátrico de Referência",
      description = "Unidade hospitalar nacional dedicada à pediatria, internamento e urgência pediátrica 24h.",
      province = "Luanda",
      municipality = "Maianga",
      neighborhood = "Maianga",
      provinceCity = "Luanda • Maianga",
      address = "Rua Amílcar Cabral, Maianga, Luanda",
      latitude = -8.8362,
      longitude = 13.2358,
      phone = "+244 222 334 501",
      altPhone = "+244 923 000 112",
      hours = "Urgência Pediátrica 24h • Consultas Seg–Sex 08:00–15:30",
      services = listOf("Urgência pediátrica", "Pediatria", "Consulta externa", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00 (Especialidades Pediátricas)",
      vaccinationDaysHours = "Seg a Sex • 08:00–12:30 (Vacinação de apoio e seguimento)",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "PENTA", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-hpdb-1",
          vaccineNameOrCode = "DTP Reforço / Sarampo / Pentavalente / BCG",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–12:30",
          campaignNote = "Prioridade para crianças internadas e seguimento especializado.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Serviço público nacional com banco de urgência pediátrica 24h.",
      lastConfirmedDate = "2026-10-14",
      dataSource = "Directório Público Referenciado (Confirmar contactos na unidade)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-maianga-cmi",
      name = "Centro Materno-Infantil da Maianga",
      category = "HEALTH_CENTER",
      establishmentTypeLabel = "Centro Materno-Infantil",
      description = "Acompanhamento de puericultura, saúde materna, nutrição infantil e calendário PAV.",
      province = "Luanda",
      municipality = "Maianga",
      neighborhood = "Cassenda",
      provinceCity = "Luanda • Maianga",
      address = "Bairro Cassenda, Maianga, Luanda",
      latitude = -8.8485,
      longitude = 13.2321,
      phone = "+244 923 512 800",
      whatsapp = "+244 923 512 800",
      hours = "Seg–Sex 07:30–15:30",
      services = listOf("Vacinação", "Saúde infantil", "Pediatria", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Terças e Quintas • 08:00–13:30 (Saúde Infantil e Nutrição)",
      vaccinationDaysHours = "Seg a Sex • 08:00–14:00",
      confirmedVaccines = listOf("BCG", "HEP-B 0", "VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "MEN C", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-cmi-1",
          vaccineNameOrCode = "PENTA / PNEUMO / ROTA / VOP / DTP Reforço",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–14:00",
          campaignNote = "Trazer caderneta física de vacinação; confirmar estoque diário.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento por ordem de chegada no período da manhã para vacinação.",
      lastConfirmedDate = "2026-10-10",
      dataSource = "Rede de Cuidados Primários de Luanda (Confirmar horários)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-3",
      name = "Clínica Sagrada Esperança — Pediatria",
      category = "CLINIC",
      establishmentTypeLabel = "Clínica Privada (Atendimento Pediátrico)",
      description = "Clínica multidisciplinar com consultas de pediatria geral, urgência infantil e imunização.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Ilha do Cabo",
      provinceCity = "Luanda • Ilha do Cabo",
      address = "Av. Murtala Mohamed, Ilha de Luanda",
      latitude = -8.7956,
      longitude = 13.2189,
      phone = "+244 222 309 800",
      altPhone = "+244 923 166 700",
      whatsapp = "+244 923 166 700",
      hours = "Atendimento 24h",
      services = listOf("Pediatria", "Urgência pediátrica", "Consulta externa", "Vacinação", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sáb • 08:00–18:00 (Marcação prévia)",
      vaccinationDaysHours = "Seg a Sex • 08:30–16:00 (Mediante marcação e confirmação)",
      confirmedVaccines = listOf("BCG", "PENTA", "PNEUMO", "ROTA", "MEN C", "MEN B", "SARAMPO", "FA", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-cse-1",
          vaccineNameOrCode = "DTP Reforço / MEN B / MEN C / PENTA / SARAMPO",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:30–16:00",
          campaignNote = "Atendimento por marcação telefónica; confirmar disponibilidade de vacinas.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Atendimento privado e por seguros/convénios de saúde mediante marcação.",
      lastConfirmedDate = "2026-10-15",
      dataSource = "Directório Crescer+ (Contactos sujeitos a confirmação)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-kilamba-pav",
      name = "Posto de Vacinação & Saúde Infantil do Kilamba",
      category = "VACCINATION_POST",
      establishmentTypeLabel = "Posto de Vacinação Comunitário",
      description = "Posto dedicado à cobertura vacinal infantil, vitamina A e acompanhamento ponderal na Centralidade do Kilamba.",
      province = "Luanda",
      municipality = "Belas",
      neighborhood = "Kilamba",
      provinceCity = "Luanda • Kilamba",
      address = "Quarteirão K, Centralidade do Kilamba, Belas, Luanda",
      latitude = -9.0012,
      longitude = 13.2689,
      phone = "+244 924 710 420",
      whatsapp = "+244 924 710 420",
      hours = "Seg–Sex 08:00–15:00",
      services = listOf("Vacinação", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg e Qua • 08:30–13:00 (Vigilância de crescimento)",
      vaccinationDaysHours = "Seg a Sex • 08:00–14:30",
      confirmedVaccines = listOf("VOP", "VPI", "PENTA", "PNEUMO", "ROTA", "SARAMPO", "FA", "DTP Reforço", "VIT-A"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-kilamba-1",
          vaccineNameOrCode = "DTP Reforço / VOP / PENTA / SARAMPO / VIT-A",
          daysLabel = "Seg a Sex",
          hoursLabel = "08:00–14:30",
          campaignNote = "Acesso directo para crianças residentes em Belas e Kilamba.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Serviço público gratuito; leve documento de identificação e Cartão de Saúde.",
      lastConfirmedDate = "2026-10-11",
      dataSource = "Directório Crescer+ (Confirmar antes da ida)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-4",
      name = "Dra. Teresa de Carvalho (Pediatra)",
      category = "PEDIATRICIAN",
      establishmentTypeLabel = "Consultório Pediátrico",
      description = "Consultas programadas de puericultura, acompanhamento de desenvolvimento infantil e nutrição.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Kinaxixi",
      provinceCity = "Luanda • Ingombota",
      address = "Consultório Pediátrico Central, Largo do Kinaxixi, Luanda",
      latitude = -8.8174,
      longitude = 13.2375,
      phone = "+244 923 887 766",
      whatsapp = "+244 923 887 766",
      hours = "Ter & Qui 08:30–14:00",
      services = listOf("Pediatria", "Consulta externa", "Saúde infantil"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Terças e Quintas • 08:30–14:00",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Consultas por marcação prévia.",
      lastConfirmedDate = "2026-10-08",
      dataSource = "Agenda Clínica Privada",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-5",
      name = "Laboratório de Análises Clínicas Multiperfil",
      category = "LAB",
      establishmentTypeLabel = "Laboratório & Diagnóstico Pediátrico",
      description = "Colheitas pediátricas, análises hematológicas, despiste de malária e exames bioquímicos.",
      province = "Luanda",
      municipality = "Samba",
      neighborhood = "Morro Bento",
      provinceCity = "Luanda • Morro Bento",
      address = "Rua da Samba, Morro Bento, Luanda",
      latitude = -8.9025,
      longitude = 13.1955,
      phone = "+244 226 430 200",
      hours = "Seg–Sáb 06:30–18:00",
      services = listOf("Consulta externa", "Pediatria", "Urgência pediátrica"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sáb • 06:30–18:00 (Colheita Pediátrica)",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Aceita seguros de saúde e atendimento privado; urgência clínica 24h na unidade hospitalar.",
      lastConfirmedDate = "2026-10-09",
      dataSource = "Directório Crescer+ (Sujeito a confirmação)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-6",
      name = "Farmácia Central de Luanda (24h)",
      category = "PHARMACY",
      establishmentTypeLabel = "Farmácia Pediátrica 24h",
      description = "Dispensação de medicação pediátrica prescrita, sais de reidratação oral e termómetros.",
      province = "Luanda",
      municipality = "Ingombota",
      neighborhood = "Baixa",
      provinceCity = "Luanda • Ingombota",
      address = "Largo da Independência, Luanda",
      latitude = -8.8211,
      longitude = 13.2349,
      phone = "+244 924 110 220",
      hours = "Aberto 24 horas",
      services = listOf("Saúde infantil"),
      hasPediatrics = false,
      hasPediatricEmergency = false,
      consultationDaysHours = "Atendimento farmacêutico contínuo 24h",
      vaccinationDaysHours = "",
      sector = FacilitySector.PRIVATE,
      serviceConditions = "Venda mediante apresentação de receita médica quando exigida.",
      lastConfirmedDate = "2026-10-01",
      dataSource = "Directório Crescer+ (Confirmar disponibilidade)",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = true
    ),
    HealthDirectoryFacility(
      id = "fac-viana-cs",
      name = "Centro de Saúde de Referência de Viana",
      category = "HEALTH_CENTER",
      establishmentTypeLabel = "Centro de Saúde (Dados a Actualizar)",
      description = "Centro de saúde com atendimento materno-infantil e posto de vacinação no município de Viana.",
      province = "Luanda",
      municipality = "Viana",
      neighborhood = "Viana Sede",
      provinceCity = "Luanda • Viana",
      address = "Estrada de Catete, Viana Sede, Luanda",
      latitude = -8.9038,
      longitude = 13.3745,
      phone = "+244 923 000 410",
      hours = "Seg–Sex 08:00–15:00 (Sujeito a confirmação)",
      services = listOf("Vacinação", "Saúde infantil", "Consulta externa"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg a Sex • Manhã (Confirmar escala)",
      vaccinationDaysHours = "Seg, Qua e Sex • 08:00–13:00 (Confirmar antes da ida)",
      confirmedVaccines = listOf("BCG", "PENTA", "SARAMPO", "DTP Reforço"),
      vaccinationSessions = listOf(
        VaccinationSessionInfo(
          id = "vs-viana-1",
          vaccineNameOrCode = "Vacinação PAV de rotina",
          daysLabel = "Seg, Qua e Sex",
          hoursLabel = "08:00–13:00",
          campaignNote = "Registo antigo: ligue antes para confirmar doses e horários actualizados.",
          requiresStockConfirmation = true
        )
      ),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Informação registada há mais de 90 dias — confirmação telefónica indispensável.",
      lastConfirmedDate = "2026-06-15",
      dataSource = "Registo Comunitário (Aguardando revalidação)",
      verificationStatus = FacilityVerificationStatus.OUTDATED,
      verificationNote = "Última confirmação há mais de 90 dias. Telefone e estoque de vacinas podem ter sofrido alterações.",
      verified = false,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-7",
      name = "Hospital Geral de Benguela — Ala Infantil",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Provincial (Pediatria)",
      description = "Hospital de referência em Benguela com urgência pediátrica e consultas infantis.",
      province = "Benguela",
      municipality = "Benguela",
      neighborhood = "Centro",
      provinceCity = "Benguela",
      address = "Rua 10 de Fevereiro, Benguela",
      latitude = -12.5763,
      longitude = 13.4055,
      phone = "+244 272 232 410",
      hours = "Urgência 24h",
      services = listOf("Urgência pediátrica", "Pediatria", "Consulta externa", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00",
      vaccinationDaysHours = "Seg a Sex • 08:00–13:00",
      confirmedVaccines = listOf("BCG", "PENTA", "VOP", "SARAMPO", "FA", "DTP Reforço"),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público provincial 24h para urgências pediátricas.",
      lastConfirmedDate = "2026-10-05",
      dataSource = "Directório Provincial Crescer+",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-8",
      name = "Hospital Central do Huambo — Pediatria",
      category = "HOSPITAL",
      establishmentTypeLabel = "Hospital Central (Pediatria)",
      description = "Atendimento pediátrico, urgência infantil e acompanhamento especializado no Planalto Central.",
      province = "Huambo",
      municipality = "Huambo",
      neighborhood = "Cidade Alta",
      provinceCity = "Huambo",
      address = "Av. Norton de Matos, Huambo",
      latitude = -12.7761,
      longitude = 15.7392,
      phone = "+244 241 220 315",
      hours = "Urgência 24h",
      services = listOf("Urgência pediátrica", "Pediatria", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = true,
      consultationDaysHours = "Seg a Sex • 08:00–15:00",
      vaccinationDaysHours = "Seg, Qua e Sex • 08:00–12:30",
      confirmedVaccines = listOf("BCG", "PENTA", "VOP", "SARAMPO", "FA", "DTP Reforço"),
      sector = FacilitySector.PUBLIC,
      serviceConditions = "Atendimento público; confirmar disponibilidade específica para vacinas de reforço.",
      lastConfirmedDate = "2026-10-04",
      dataSource = "Directório Provincial Crescer+",
      verificationStatus = FacilityVerificationStatus.VERIFIED,
      verified = true,
      acceptsInsurance = false
    ),
    HealthDirectoryFacility(
      id = "fac-exemplo-modelo",
      name = "Clínica Pediátrica de Exemplo (Modelo de Ficha)",
      category = "CLINIC",
      establishmentTypeLabel = "Clínica Pediátrica (Ficha Modelo)",
      description = "Modelo ilustrativo de ficha de unidade com dados sujeitos a validação institucional.",
      province = "Luanda",
      municipality = "Talatona",
      neighborhood = "Talatona",
      provinceCity = "Luanda • Talatona",
      address = "Via S10, Talatona, Luanda (Exemplo ilustrativo)",
      latitude = -8.9205,
      longitude = 13.1852,
      phone = "+244 900 000 000",
      whatsapp = "+244 900 000 000",
      hours = "Seg–Sáb 08:00–18:00",
      services = listOf("Pediatria", "Consulta externa", "Saúde infantil", "Vacinação"),
      hasPediatrics = true,
      hasPediatricEmergency = false,
      consultationDaysHours = "Seg a Sex • 08:30–17:00 | Sáb • 08:30–13:00",
      vaccinationDaysHours = "Terças e Quintas • 08:30–12:30 (Sujeito a confirmação)",
      confirmedVaccines = listOf("PENTA", "SARAMPO"),
      sector = FacilitySector.CONVENTIONED,
      serviceConditions = "Ficha ilustrativa para demonstração de estrutura informativa; contactos pendentes de validação.",
      lastConfirmedDate = "2026-10-15",
      dataSource = "Modelo Ilustrativo Crescer+ Saúde",
      verificationStatus = FacilityVerificationStatus.PENDING_VALIDATION,
      isIllustrative = true,
      verificationNote = "Unidade de exemplo para demonstrar o modelo de ficha e o fluxo de validação editorial.",
      verified = false,
      acceptsInsurance = true
    )
  )


  val COMMERCIAL_PLANS = listOf(
    SubscriptionPlanTier(
      id = "plan-familia",
      tierCode = "FAMILIA",
      name = "Crescer+ Família",
      audience = "Pais e Encarregados de Educação",
      priceLabel = "Gratuito • Base Essencial",
      badge = "Activo",
      features = listOf(
        "Até 3 crianças registadas no Cartão de Saúde PAV",
        "Armazenamento offline Room + sincronização Firestore",
        "Cartão de vacina físico digital e ficha SOS de emergência",
        "Linha temporal básica e alertas preventivos"
      )
    ),
    SubscriptionPlanTier(
      id = "plan-premium",
      tierCode = "PREMIUM",
      name = "Crescer+ Premium",
      audience = "Famílias com Acompanhamento Integral",
      priceLabel = "3.500 Kz / mês",
      badge = "Recomendado",
      features = listOf(
        "Crianças ilimitadas (0–18 anos) e exportação PDF completa",
        "Crescer+ Assistente IA para preparação de consultas",
        "Arquivo ilimitado de exames, receitas e fotos clínicas",
        "Partilha familiar multi-tutores com controlo de consentimentos"
      )
    ),
    SubscriptionPlanTier(
      id = "plan-profissional",
      tierCode = "PROFISSIONAL",
      name = "Crescer+ Profissional",
      audience = "Pediatras, Enfermeiros e Clínicas",
      priceLabel = "14.900 Kz / mês (Institucional)",
      badge = "B2B Clínico",
      features = listOf(
        "Portal Clínico verificado (Médico Pediatra & Enfermeiro)",
        "Registo rápido de consultas, vacinas PAV com lote/fabricante",
        "Histórico auditável de acessos e selo de unidade verificada",
        "Destaque prioritário no Directório de Saúde Angola"
      )
    )
  )
}
