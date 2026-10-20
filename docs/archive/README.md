# 🗄️ Archives des plans de correction

Ce dossier conserve, **à titre historique uniquement**, les plans de correction
antérieurs à [`PLAN_CONSOLIDÉ_BIBESTA.md`](../../PLAN_CONSOLIDÉ_BIBESTA.md).

> ⚠️ **Ces documents sont obsolètes.** Ne pas les modifier et ne pas s'y référer
> pour planifier du travail : la source de vérité unique est
> `PLAN_CONSOLIDÉ_BIBESTA.md` (backlog résiduel inclus).

## Contenu

| Fichier | Version | Date d'archivage | Motif |
|---------|---------|------------------|-------|
| `PLAN_DE_CORRECTION.md` | v1 | 2026-10-20 | Remplacé par le plan consolidé ; état des lieux et tâches périmés |
| `PLAN_CORRECTIONS_AUDIT.md` | v2 | 2026-10-20 | Remplacé par le plan consolidé ; la majorité des items sont ✅ FAIT |
| `PLAN_CORRECTIONS_V3.md` | v3 | 2026-10-20 | Remplacé par le plan consolidé ; items infra/CI/CD intégrés en Phases 0-4 |

## Règles

1. **Lecture seule** : aucune correction ne doit être reportée dans ces fichiers.
2. Toute nouvelle tâche doit être ajoutée dans `PLAN_CONSOLIDÉ_BIBESTA.md`.
3. Les références d'origine (v1/v2/v3) sont conservées dans la section
   « Backlog résiduel issu des anciens plans » du plan consolidé pour la traçabilité.

## Note sur le versionnement

`PLAN_CORRECTIONS_AUDIT.md` était auparavant ignoré par Git (plan local non versionné).
Une exception a été ajoutée dans `.gitignore` pour que sa copie archivée soit
versionnée avec les deux autres plans.
