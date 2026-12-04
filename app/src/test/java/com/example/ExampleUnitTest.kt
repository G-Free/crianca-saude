package com.example

import com.example.data.local.toDomainVaccine
import com.example.data.local.toVaccineEntity
import com.example.data.model.FacilityVerificationStatus
import com.example.data.model.SeedDataAngola
import com.example.data.model.VaccineRecord
import com.example.data.model.buildChildTimeline
import com.example.data.model.calculateDistanceKm
import com.example.data.model.filterHealthFacilities
import com.example.data.model.findVaccinationUnitsForVaccine
import com.example.data.model.formatDistanceKm
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun buildChildTimeline_aggregatesAndSortsChronologicallyDescending() {
    val child = SeedDataAngola.DEFAULT_CHILD_KAFUXI
    val vaccines = SeedDataAngola.getPavAngolaSchedule(child.id, child.birthDate)
    val consultations = SeedDataAngola.getConsultations(child.id)
    val growth = SeedDataAngola.getGrowthRecords(child.id)
    val milestones = SeedDataAngola.getDevelopmentalMilestones(child.id)
    val history = SeedDataAngola.getClinicalHistoryEvents(child.id)
    val routines = SeedDataAngola.getBabyRoutineEntries(child.id)

    val timeline = buildChildTimeline(
      child = child,
      vaccines = vaccines,
      consultations = consultations,
      growthRecords = growth,
      milestones = milestones,
      historyEvents = history,
      babyRoutines = routines
    )

    assertTrue(timeline.any { it.category == "BIRTH" })
    assertTrue(timeline.any { it.category == "VACCINE" && it.isUrgent })
    assertTrue(timeline.any { it.category == "CONSULTATION" })
    assertTrue(timeline.any { it.category == "GROWTH" })
    assertTrue(timeline.any { it.category == "MILESTONE" })
    assertTrue(timeline.any { it.category == "HISTORY" && it.isUrgent })
    assertTrue(timeline.any { it.category == "SPECIALIZED" })

    for (i in 0 until timeline.size - 1) {
      assertTrue(
        "Timeline must be sorted descending by date: ${timeline[i].date} >= ${timeline[i + 1].date}",
        timeline[i].date >= timeline[i + 1].date
      )
    }
  }

  @Test
  fun seedDataAngola_providesDirectoryPlansMilestonesAndRoutines() {
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.size >= 8)
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "HOSPITAL" })
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "CLINIC" })
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "PEDIATRICIAN" })
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "LAB" })
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "PHARMACY" })
    assertTrue(SeedDataAngola.HEALTH_DIRECTORY_ANGOLA.any { it.category == "VACCINATION_POST" })

    assertEquals(3, SeedDataAngola.COMMERCIAL_PLANS.size)
    assertEquals(listOf("FAMILIA", "PREMIUM", "PROFISSIONAL"), SeedDataAngola.COMMERCIAL_PLANS.map { it.tierCode })

    val milestones = SeedDataAngola.getDevelopmentalMilestones("c1")
    val domains = milestones.map { it.domain }.toSet()
    assertTrue(domains.containsAll(listOf("MOTOR", "LANGUAGE", "COGNITIVE", "SOCIAL", "EMOTIONAL")))

    val routines = SeedDataAngola.getBabyRoutineEntries("c1")
    assertTrue(routines.any { it.category == "DENTAL" })
    assertTrue(routines.any { it.category == "VISION_HEARING" })
  }

  @Test
  fun vaccineEntityMapper_preservesManufacturerField() {
    val domain = VaccineRecord(
      id = "vac-test-1",
      childId = "child-1",
      vaccineCode = "BCG",
      vaccineName = "BCG (Tuberculose)",
      doseLabel = "Dose Única",
      targetAgeMonths = 0,
      status = "COMPLETED",
      administeredDate = "2026-08-01",
      batchNumber = "LOT-551",
      manufacturer = "Bio-Manguinhos",
      healthPost = "Centro do Rangel",
      vaccinatorName = "Enf. Graça"
    )
    val roundTrip = domain.toVaccineEntity().toDomainVaccine()
    assertEquals("Bio-Manguinhos", roundTrip.manufacturer)
    assertEquals("LOT-551", roundTrip.batchNumber)
  }

  @Test
  fun appStrings_localizesAllNewModulesInPtEnFr() {
    val pt = stringsFor(AppLanguage.PT)
    val en = stringsFor(AppLanguage.EN)
    val fr = stringsFor(AppLanguage.FR)

    assertTrue(pt.assistantTitle.contains("Assistente"))
    assertTrue(en.assistantTitle.contains("Assistant"))
    assertTrue(fr.assistantTitle.contains("Assistant"))
    assertTrue(pt.directoryTitle.contains("Angola"))
    assertTrue(en.directoryTitle.contains("Angola"))
    assertTrue(fr.directoryTitle.contains("Angola"))
    assertEquals("Unidades", pt.tabFacilities)
    assertEquals("Facilities", en.tabFacilities)
    assertEquals("Unités", fr.tabFacilities)
  }

  @Test
  fun healthDirectory_filtersByCategoryServiceLocationAndProximity() {
    val facilities = SeedDataAngola.HEALTH_DIRECTORY_ANGOLA
    val rangelGeo = SeedDataAngola.ANGOLA_PROVINCE_CENTROIDS.getValue("Luanda • Rangel")

    val distRangelToSelf = calculateDistanceKm(rangelGeo.first, rangelGeo.second, rangelGeo.first, rangelGeo.second)
    assertEquals(0.0, distRangelToSelf, 0.001)
    assertEquals("850 m", formatDistanceKm(0.85))

    val emergencyUnits = filterHealthFacilities(
      facilities = facilities,
      serviceFilter = "Urgência pediátrica",
      provinceFilter = "Luanda",
      sortByProximity = true,
      userLat = rangelGeo.first,
      userLng = rangelGeo.second
    )
    assertTrue(emergencyUnits.isNotEmpty())
    assertTrue(emergencyUnits.all { it.hasPediatricEmergency && it.province == "Luanda" })

    val benguelaUnits = filterHealthFacilities(facilities = facilities, provinceFilter = "Benguela")
    assertEquals(1, benguelaUnits.size)
    assertEquals("fac-7", benguelaUnits.first().id)

    val favOnly = filterHealthFacilities(
      facilities = facilities,
      favoritesOnly = true,
      favoriteIds = setOf("fac-2")
    )
    assertEquals(listOf("fac-2"), favOnly.map { it.id })
  }

  @Test
  fun findVaccinationUnitsForVaccine_respectsVerificationStatusAndIllustrativeFlags() {
    val facilities = SeedDataAngola.HEALTH_DIRECTORY_ANGOLA
    val rangelGeo = SeedDataAngola.ANGOLA_PROVINCE_CENTROIDS.getValue("Luanda • Rangel")

    val matches = findVaccinationUnitsForVaccine(
      vaccineCodeOrName = "DTP Reforço",
      facilities = facilities,
      userLat = rangelGeo.first,
      userLng = rangelGeo.second
    )

    assertTrue(matches.any { it.facility.id == "fac-2" && it.isVaccineConfirmedAtFacility })
    val outdatedViana = matches.firstOrNull { it.facility.id == "fac-viana-cs" }
    assertTrue(outdatedViana != null)
    assertFalse(outdatedViana!!.isVaccineConfirmedAtFacility)
    assertTrue(outdatedViana.requiresPhoneConfirmation)

    val illustrative = matches.firstOrNull { it.facility.isIllustrative }
    if (illustrative != null) {
      assertFalse(illustrative.isVaccineConfirmedAtFacility)
    }

    val inactivated = facilities.map {
      if (it.id == "fac-2") it.copy(verificationStatus = FacilityVerificationStatus.INACTIVE) else it
    }
    val matchesAfterInactivation = findVaccinationUnitsForVaccine("DTP Reforço", inactivated)
    assertTrue(matchesAfterInactivation.none { it.facility.id == "fac-2" })
  }
}
