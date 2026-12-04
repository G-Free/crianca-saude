#!/usr/bin/env python3
"""Gera firestore.rules a partir dos DTOs em data/remote/Dtos.kt (lista branca de campos)
e das especificações de validação abaixo. Execute após alterar um modelo sincronizado."""
import json, re, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
DTOS = ROOT / "composeApp/src/commonMain/kotlin/ao/gfree/criancasaude/data/remote/Dtos.kt"
COLLECTIONS = {'ChildDto':'children','VaccineRecordDto':'vaccines','GrowthRecordDto':'growth','MedicationDto':'medications',
  'ConsultationDto':'consultations','ClinicalExamDto':'exams','ClinicalDiaryEntryDto':'diary','HealthGoalDto':'goals',
  'DoctorContactDto':'doctors','DevelopmentalMilestoneDto':'milestones','BabyRoutineEntryDto':'routines',
  'ClinicalHistoryEventDto':'history','ConsentSettingDto':'consents'}

def dto_fields():
    src = DTOS.read_text()
    out = {}
    for cls, col in COLLECTIONS.items():
        body = re.search(r'data class ' + cls + r'\((.*?)\n\)', src, re.S).group(1)
        out[col] = [m.group(1) for m in re.finditer(r'val (\w+):', body) if m.group(1) != 'updatedAt']
    return out

S = lambda n, mx: f"data.{n} is string && data.{n}.size() <= {mx}"
DATE = lambda n: f"isDateOrEmpty(data.{n})"
INT = lambda n, lo, hi: f"data.{n} is int && data.{n} >= {lo} && data.{n} <= {hi}"
SPEC = {
 'children': {'fullName':"data.fullName is string && data.fullName.size() >= 2 && data.fullName.size() <= 120",'birthDate':"isDate(data.birthDate)",'gender':"data.gender in ['M', 'F']",'bloodType':S('bloodType',10),'allergies':S('allergies',500),'chronicConditions':S('chronicConditions',500),'emergencyContactName':S('emergencyContactName',120),'emergencyContactPhone':S('emergencyContactPhone',30),'secondaryContactName':S('secondaryContactName',120),'secondaryContactPhone':S('secondaryContactPhone',30),'healthCenter':S('healthCenter',150),'photoUri':S('photoUri',0)},
 'vaccines': {'vaccineCode':S('vaccineCode',30),'vaccineName':S('vaccineName',100),'doseLabel':S('doseLabel',60),'targetAgeMonths':INT('targetAgeMonths',0,240),'status':"data.status in ['COMPLETED', 'UPCOMING', 'OVERDUE']",'scheduledDate':DATE('scheduledDate'),'administeredDate':DATE('administeredDate'),'batchNumber':S('batchNumber',50),'manufacturer':S('manufacturer',100),'healthPost':S('healthPost',150),'vaccinatorName':S('vaccinatorName',100),'notes':S('notes',500)},
 'growth': {'date':"isDate(data.date)",'ageMonths':INT('ageMonths',0,240),'weightKg':"data.weightKg is number && data.weightKg > 0 && data.weightKg <= 200",'heightCm':"data.heightCm is number && data.heightCm > 0 && data.heightCm <= 250",'headCircumferenceCm':"data.headCircumferenceCm is number && data.headCircumferenceCm >= 0 && data.headCircumferenceCm <= 100",'nutritionalStatus':S('nutritionalStatus',30),'notes':S('notes',500)},
 'medications': {'name':"data.name is string && data.name.size() >= 2 && data.name.size() <= 100",'dosage':S('dosage',50),'frequencyHours':INT('frequencyHours',1,72),'startDate':"isDate(data.startDate)",'durationDays':INT('durationDays',0,365),'instructions':S('instructions',500),'active':"data.active is bool",'nextDoseTime':S('nextDoseTime',20),'dosesTakenToday':INT('dosesTakenToday',0,48),'totalDosesToday':INT('totalDosesToday',0,48),'lastTakenTimestamp':S('lastTakenTimestamp',40)},
 'consultations': {'date':"isDate(data.date)",'healthFacility':S('healthFacility',150),'doctorName':S('doctorName',120),'specialty':S('specialty',80),'reason':S('reason',500),'diagnosis':S('diagnosis',500),'treatmentPlan':S('treatmentPlan',500),'returnDate':S('returnDate',30),'notes':S('notes',500)},
 'exams': {'title':"data.title is string && data.title.size() >= 1 && data.title.size() <= 150",'category':"data.category in ['LABORATORY', 'IMAGING', 'CARDIOLOGY', 'OTHER']",'date':"isDate(data.date)",'facility':S('facility',150),'resultSummary':S('resultSummary',1000),'isAbnormal':"data.isAbnormal is bool",'notes':S('notes',500)},
 'diary': {'vaccineId':S('vaccineId',128),'vaccineName':S('vaccineName',100),'date':"isDate(data.date)",'time':S('time',5),'temperature':"data.temperature is number && data.temperature >= 0 && data.temperature <= 45",'symptoms':"data.symptoms is list && data.symptoms.size() <= 20",'severity':"data.severity in ['LEVE', 'MODERADA', 'GRAVE']",'actionTaken':S('actionTaken',300),'notes':S('notes',500),'createdAt':"data.createdAt is int"},
 'goals': {'hydrationTargetMl':INT('hydrationTargetMl',0,5000),'hydrationCurrentMl':INT('hydrationCurrentMl',0,10000),'hydrationIntervalHours':INT('hydrationIntervalHours',0,24),'activityTargetMinutes':INT('activityTargetMinutes',0,600),'activityCurrentMinutes':INT('activityCurrentMinutes',0,1440),'streakDays':INT('streakDays',0,100000),'lastUpdatedDate':DATE('lastUpdatedDate')},
 'doctors': {'name':S('name',120),'specialty':S('specialty',80),'phoneNumber':S('phoneNumber',30),'email':S('email',100),'facility':S('facility',150),'notes':S('notes',500)},
 'milestones': {'domain':"data.domain in ['MOTOR', 'LANGUAGE', 'COGNITIVE', 'SOCIAL', 'EMOTIONAL']",'title':"data.title is string && data.title.size() >= 1 && data.title.size() <= 200",'targetAgeMonths':INT('targetAgeMonths',0,240),'achieved':"data.achieved is bool",'achievedDate':DATE('achievedDate'),'observerName':S('observerName',120),'observerRole':S('observerRole',60),'notes':S('notes',500)},
 'routines': {'category':S('category',30),'title':"data.title is string && data.title.size() >= 1 && data.title.size() <= 150",'detail':S('detail',500),'date':DATE('date'),'time':S('time',5),'reactionNotes':S('reactionNotes',500),'authorName':S('authorName',120)},
 'history': {'type':"data.type in ['ALLERGY', 'CHRONIC', 'HOSPITALIZATION', 'SURGERY', 'INTOLERANCE']",'title':"data.title is string && data.title.size() >= 1 && data.title.size() <= 150",'date':DATE('date'),'facilityOrDoctor':S('facilityOrDoctor',150),'severity':"data.severity in ['LEVE', 'MODERADA', 'GRAVE']",'notes':S('notes',500),'verifiedBy':S('verifiedBy',120)},
 'consents': {'title':S('title',150),'description':S('description',500),'granted':"data.granted is bool",'updatedAtLabel':S('updatedAtLabel',40)},
}
CHILD_BOUND = {'vaccines','growth','medications','consultations','exams','diary','goals','milestones','routines','history'}

HEADER = r"""rules_version = '2';

// GERADO por scripts/gen_rules.py a partir dos DTOs da app. Não editar à mão: altere o script.
//
// Princípios:
// - Negação por defeito; cada utilizador só acede a users/{seu uid}/**.
// - Escrita na nuvem só com e-mail verificado (ou conta Google, Apple, Microsoft ou telemóvel).
// - Lista branca de campos (hasOnly), tipos, tamanhos e formatos validados.
// - updatedAt tem de ser o carimbo do servidor; userId não pode ser forjado.
// - Registos de uma criança só podem existir se a criança existir.
// - Partilhas, auditoria, limites de pedidos e moderação são geridos apenas por Cloud Functions.
service cloud.firestore {
  match /databases/{database}/documents {

    match /{document=**} {
      allow read, write: if false;
    }

    function signedIn() { return request.auth != null; }
    function isOwner(uid) { return signedIn() && request.auth.uid == uid; }
    function verified() {
      return request.auth.token.get('email_verified', false) == true
        || request.auth.token.get('firebase', {}).get('sign_in_provider', '') in ['google.com', 'apple.com', 'microsoft.com', 'phone'];
    }
    function validId(id) { return id is string && id.size() > 0 && id.size() <= 128 && id.matches('^[a-zA-Z0-9_\\-]+$'); }
    function isDate(v) { return v is string && v.matches('^[0-9]{4}-[0-9]{2}-[0-9]{2}$'); }
    function isDateOrEmpty(v) { return v is string && (v == '' || isDate(v)); }
    function baseOk(uid, docId, data) {
      return data.id == docId && data.userId == uid && data.updatedAt == request.time;
    }
    function childExists(uid, childId) {
      return validId(childId) && exists(/databases/$(database)/documents/users/$(uid)/children/$(childId));
    }
"""

def main():
    fields = dto_fields()
    out = [HEADER]
    for col, names in fields.items():
        sp = SPEC[col]
        missing = [n for n in names if n not in ('id', 'userId', 'childId') and n not in sp]
        if missing: raise SystemExit(f"Sem validação para {col}: {missing}")
        allowed = json.dumps(names + ['updatedAt']).replace('"', "'")
        conds = [f"data.keys().hasOnly({allowed})", "data.keys().hasAll(['id', 'userId', 'updatedAt'])"] + [sp[n] for n in names if n not in ('id', 'userId', 'childId')]
        out.append(f"    function valid_{col}(data) {{\n      return " + " &&\n        ".join(conds) + ";\n    }\n")
    out.append("    match /users/{uid} {\n      allow get: if isOwner(uid);\n")
    for col in fields:
        extra = " && childExists(uid, request.resource.data.childId)" if col in CHILD_BOUND else ""
        out.append(f"""
      match /{col}/{{docId}} {{
        allow read: if isOwner(uid);
        allow create, update: if isOwner(uid) && verified() && validId(docId)
          && baseOk(uid, docId, request.resource.data)
          && valid_{col}(request.resource.data){extra};
        allow delete: if isOwner(uid) && verified();
      }}
""")
    out.append("""
      // Só leitura para o titular; escritos pelas Cloud Functions.
      match /shares/{shareId} {
        allow read: if isOwner(uid);
      }
      match /auditLogs/{logId} {
        allow read: if isOwner(uid);
      }
    }
  }
}
""")
    (ROOT / "firestore.rules").write_text("".join(out))

if __name__ == "__main__":
    main()
