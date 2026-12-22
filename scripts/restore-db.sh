#!/usr/bin/env bash
# Restaure une sauvegarde NovaCore et vérifie le résultat.
#
# Usage :   scripts/restore-db.sh <fichier.dump[.gpg]> [base_cible]
#   base_cible : défaut « novacore_restore_test », une base jetable pour le TEST DE RESTAURATION
#                (à faire régulièrement : une sauvegarde jamais restaurée ne garantit rien).
#   Restaurer sur la base de production exige RESTORE_FORCE=yes, application arrêtée.
# Variables : PG_CONTAINER, PGHOST, PGPORT, PGUSER, PGPASSWORD (comme backup-db.sh).
set -euo pipefail

dump="${1:?Usage : restore-db.sh <fichier.dump[.gpg]> [base_cible]}"
target="${2:-novacore_restore_test}"
PG_CONTAINER="${PG_CONTAINER-novacore-pg}"
export PGHOST="${PGHOST:-127.0.0.1}" PGPORT="${PGPORT:-5432}" PGUSER="${PGUSER:-novacore}"
export PGPASSWORD="${PGPASSWORD:-novacore}"

if [ "$target" = "novacore" ] && [ "${RESTORE_FORCE:-}" != "yes" ]; then
  echo "Refus : restaurer sur « novacore » écrase la production. Relancez avec RESTORE_FORCE=yes, application arrêtée." >&2
  exit 1
fi

if [ -f "$dump.sha256" ]; then
  echo "==> Vérification de l'empreinte"
  (cd "$(dirname "$dump")" && sha256sum --check --quiet "$(basename "$dump").sha256")
fi

work="$dump"
if [[ "$dump" == *.gpg ]]; then
  echo "==> Déchiffrement"
  work="$(mktemp)"
  trap 'rm -f "$work"' EXIT
  gpg --batch --yes --decrypt --output "$work" "$dump"
fi

psql_admin() {
  if [ -n "$PG_CONTAINER" ]; then docker exec -i "$PG_CONTAINER" psql -U "$PGUSER" -d postgres -v ON_ERROR_STOP=1 -q "$@";
  else psql -d postgres -v ON_ERROR_STOP=1 -q "$@"; fi
}
psql_target() {
  if [ -n "$PG_CONTAINER" ]; then docker exec -i "$PG_CONTAINER" psql -U "$PGUSER" -d "$target" -v ON_ERROR_STOP=1 -At "$@";
  else psql -d "$target" -v ON_ERROR_STOP=1 -At "$@"; fi
}

echo "==> (Re)création de la base $target"
psql_admin -c "drop database if exists \"$target\" with (force)"
psql_admin -c "create database \"$target\""

echo "==> Restauration"
if [ -n "$PG_CONTAINER" ]; then
  docker exec -i "$PG_CONTAINER" pg_restore -U "$PGUSER" -d "$target" --no-owner --exit-on-error < "$work"
else
  pg_restore -d "$target" --no-owner --exit-on-error "$work"
fi

echo "==> Contrôles"
version="$(psql_target -c "select max(version::int) from flyway_schema_history where success")"
tables="$(psql_target -c "select count(*) from information_schema.tables where table_schema = 'public'")"
accounts="$(psql_target -c "select count(*) from user_accounts")"
echo "    migration Flyway : V$version   tables : $tables   comptes : $accounts"
echo "==> Restauration terminée dans « $target »"
