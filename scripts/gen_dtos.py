#!/usr/bin/env python3
"""Gera composeApp/.../data/remote/Dtos.kt a partir de domain/Models.kt.

Os DTOs espelham os modelos de domínio campo a campo (mais userId e updatedAt = carimbo do
servidor), para que a cifra local e o formato do Firestore nunca divirjam. Execute após alterar
um modelo sincronizado e atualize também firestore.rules (listas hasOnly).
"""
import re, pathlib
BASE = pathlib.Path(__file__).resolve().parent.parent / "composeApp/src/commonMain/kotlin/ao/gfree/criancasaude"
KINDS = [('CHILD','Child','children'),('VACCINE','VaccineRecord','vaccines'),('GROWTH','GrowthRecord','growth'),
         ('MEDICATION','Medication','medications'),('CONSULTATION','Consultation','consultations'),('EXAM','ClinicalExam','exams'),
         ('DIARY','ClinicalDiaryEntry','diary'),('GOAL','HealthGoal','goals'),('DOCTOR','DoctorContact','doctors'),
         ('MILESTONE','DevelopmentalMilestone','milestones'),('ROUTINE','BabyRoutineEntry','routines'),
         ('HISTORY','ClinicalHistoryEvent','history'),('CONSENT','ConsentSetting','consents')]
DEFAULTS = {'String':'""','Int':'0','Double':'0.0','Boolean':'false','Long':'0L','List<String>':'emptyList()'}

def main():
    src = (BASE / "domain/Models.kt").read_text()
    out = ['package ao.gfree.criancasaude.data.remote\n\n// FICHEIRO GERADO a partir de domain/Models.kt (ver scripts/gen_dtos.py). Não editar à mão.\n\n'
           'import ao.gfree.criancasaude.domain.*\nimport dev.gitlive.firebase.firestore.BaseTimestamp\n'
           'import dev.gitlive.firebase.firestore.Timestamp\nimport kotlinx.serialization.Serializable\n']
    for _, cls, _ in KINDS:
        body = re.search(r'data class ' + cls + r'\((.*?)\n\)', src, re.S).group(1)
        fields = []
        for line in body.split('\n'):
            m = re.match(r'val (\w+): ([\w<>]+)(?: = ([^,]*?))?,?\s*(//.*)?$', line.strip())
            if m: fields.append((m.group(1), m.group(2)))
        dto = [(n, t) for n, t in fields if n != 'updatedAt']
        if 'userId' not in [n for n, _ in fields]: dto.insert(1, ('userId', 'String'))
        lines = [f'  val {n}: {t} = {DEFAULTS[t]},' for n, t in dto] + ['  val updatedAt: BaseTimestamp? = Timestamp.ServerTimestamp,']
        out.append(f'@Serializable\ndata class {cls}Dto(\n' + '\n'.join(lines) + '\n)\n')
        out.append(f'fun {cls}.toDto(uid: String) = {cls}Dto(\n' + '\n'.join('    userId = uid,' if n == 'userId' else f'    {n} = {n},' for n, _ in dto) + '\n)\n')
        out.append(f'fun {cls}Dto.toDomain(updatedAtMillis: Long) = {cls}(\n' + '\n'.join('    updatedAt = updatedAtMillis,' if n == 'updatedAt' else f'    {n} = {n},' for n, _ in fields) + '\n)\n')
    (BASE / "data/remote/Dtos.kt").write_text('\n'.join(out))

if __name__ == "__main__":
    main()
