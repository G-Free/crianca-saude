#!/usr/bin/env python3
"""Gera supabase/migrations/20261204000002_record_schema.sql a partir de domain/Models.kt.

A tabela public.record_schema diz, para cada tipo de registo, que campos JSON são aceites, o tipo
de cada um, o tamanho máximo e os valores permitidos. O gatilho de validação em Postgres usa-a
como lista branca. Execute após alterar um modelo sincronizado e aplique a migração gerada."""
import re, pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "composeApp/src/commonMain/kotlin/ao/gfree/criancasaude/domain/Models.kt"
OUT = ROOT / "supabase/migrations/20261204000002_record_schema.sql"
KINDS = {'CHILD':'Child','VACCINE':'VaccineRecord','GROWTH':'GrowthRecord','MEDICATION':'Medication','CONSULTATION':'Consultation',
  'EXAM':'ClinicalExam','DIARY':'ClinicalDiaryEntry','GOAL':'HealthGoal','DOCTOR':'DoctorContact','MILESTONE':'DevelopmentalMilestone',
  'ROUTINE':'BabyRoutineEntry','HISTORY':'ClinicalHistoryEvent','CONSENT':'ConsentSetting'}
TYPES = {'String':'string','Int':'number','Long':'number','Double':'number','Boolean':'boolean','List<String>':'array'}
MAXLEN = {'fullName':120,'allergies':500,'chronicConditions':500,'notes':500,'diagnosis':500,'reason':500,'treatmentPlan':500,
  'instructions':500,'detail':500,'reactionNotes':500,'description':500,'resultSummary':1000,'photoUri':0,'birthDate':10,'date':10,
  'scheduledDate':10,'administeredDate':10,'startDate':10,'achievedDate':10,'lastUpdatedDate':10,'time':5,'id':128,'childId':128,'userId':128,'vaccineId':128}
ENUMS = {('CHILD','gender'):['M','F'],('VACCINE','status'):['COMPLETED','UPCOMING','OVERDUE'],
  ('EXAM','category'):['LABORATORY','IMAGING','CARDIOLOGY','OTHER'],('DIARY','severity'):['LEVE','MODERADA','GRAVE'],
  ('MILESTONE','domain'):['MOTOR','LANGUAGE','COGNITIVE','SOCIAL','EMOTIONAL'],
  ('HISTORY','type'):['ALLERGY','CHRONIC','HOSPITALIZATION','SURGERY','INTOLERANCE'],('HISTORY','severity'):['LEVE','MODERADA','GRAVE']}

def main():
    src = MODELS.read_text()
    rows = []
    for kind, cls in KINDS.items():
        body = re.search(r'data class ' + cls + r'\((.*?)\n\)', src, re.S).group(1)
        for m in re.finditer(r'val (\w+): ([\w<>]+)', body):
            name, t = m.group(1), m.group(2)
            maxlen = MAXLEN.get(name, 300) if t == 'String' else None
            enum = ENUMS.get((kind, name))
            enum_sql = "array[" + ",".join(f"'{v}'" for v in enum) + "]" if enum else "null"
            rows.append(f"  ('{kind}', '{name}', '{TYPES[t]}', {maxlen if maxlen is not None else 'null'}, {enum_sql})")
    sql = ("-- GERADO por scripts/gen_schema_sql.py a partir de domain/Models.kt. Não editar à mão.\n"
           "insert into public.record_schema (kind, field, json_type, max_len, allowed) values\n" + ",\n".join(rows) +
           "\non conflict (kind, field) do update set json_type = excluded.json_type, max_len = excluded.max_len, allowed = excluded.allowed;\n")
    OUT.write_text(sql)

if __name__ == "__main__":
    main()
