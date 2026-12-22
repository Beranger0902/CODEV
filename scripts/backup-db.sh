#!/usr/bin/env bash
# Sauvegarde de la base NovaCore (format personnalisé pg_dump, compressé) avec empreinte SHA-256,
# chiffrement facultatif et rotation.
#
# Usage :   scripts/backup-db.sh
# Variables (toutes facultatives) :
#   BACKUP_DIR            dossier de destination              (défaut : ./backups)
#   BACKUP_RETENTION_DAYS durée de conservation en jours       (défaut : 14)
#   PG_CONTAINER          conteneur Docker de PostgreSQL       (défaut : novacore-pg ; vide = pg_dump local)
#   PGHOST PGPORT PGUSER PGDATABASE PGPASSWORD                 connexion (défauts : 127.0.0.1 5432 novacore novacore)
#   BACKUP_GPG_RECIPIENT  si défini, la sauvegarde est chiffrée pour cette clé publique GPG
#                         (seule la clé privée, conservée hors du serveur, permet de la relire)
#
# Exemple de planification (cron, tous les jours à 2 h) :
#   0 2 * * * cd /opt/novacore && BACKUP_DIR=/srv/backups scripts/backup-db.sh >> /var/log/novacore-backup.log 2>&1
# Copier ensuite le dossier vers un stockage séparé de la production (autre machine, stockage objet).
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
PG_CONTAINER="${PG_CONTAINER-novacore-pg}"
export PGHOST="${PGHOST:-127.0.0.1}" PGPORT="${PGPORT:-5432}" PGUSER="${PGUSER:-novacore}"
export PGDATABASE="${PGDATABASE:-novacore}" PGPASSWORD="${PGPASSWORD:-novacore}"

mkdir -p "$BACKUP_DIR"
stamp="$(date -u +%Y%m%d-%H%M%S)"
file="$BACKUP_DIR/novacore-$stamp.dump"

echo "==> Sauvegarde de $PGDATABASE vers $file"
if [ -n "$PG_CONTAINER" ]; then
  docker exec "$PG_CONTAINER" pg_dump -U "$PGUSER" -d "$PGDATABASE" --format=custom --compress=9 --no-owner > "$file"
else
  pg_dump --format=custom --compress=9 --no-owner --file="$file"
fi

# Une sauvegarde vide ou tronquée ne doit pas passer pour valide.
if [ ! -s "$file" ]; then
  echo "ERREUR : sauvegarde vide" >&2
  rm -f "$file"
  exit 1
fi

if [ -n "${BACKUP_GPG_RECIPIENT:-}" ]; then
  echo "==> Chiffrement pour $BACKUP_GPG_RECIPIENT"
  gpg --batch --yes --trust-model always --recipient "$BACKUP_GPG_RECIPIENT" --encrypt --output "$file.gpg" "$file"
  rm -f "$file"
  file="$file.gpg"
fi

(cd "$BACKUP_DIR" && sha256sum "$(basename "$file")" > "$(basename "$file").sha256")
echo "==> OK : $(du -h "$file" | cut -f1)  $(cut -d' ' -f1 "$file.sha256")"

echo "==> Rotation : suppression des sauvegardes de plus de $RETENTION_DAYS jours"
find "$BACKUP_DIR" -maxdepth 1 -name 'novacore-*.dump*' -mtime +"$RETENTION_DAYS" -print -delete
