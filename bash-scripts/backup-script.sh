#!/bin/bash

# --- CONFIGURATION ---
SOURCE_DIRS="/home /etc"
BACKUP_ROOT="/mnt/jimw/backups"
LOG_DIR="$BACKUP_ROOT/logs"
TIMESTAMP=$(date +%Y-%m-%d_%H-%M-%S)
LOG_FILE="$LOG_DIR/backup_$TIMESTAMP.log"

# --- PRE-FLIGHT CHECK ---
mkdir -p "$LOG_DIR"

if ! mountpoint -q /mnt/jimw; then
    echo "ERROR: /mnt/jimw is not mounted. Aborting." >> "$LOG_FILE"
    exit 1
fi

# --- THE BACKUP ---
echo "--- Backup Started: $(date) ---" > "$LOG_FILE"

# Note: No 'sudo' here because we will run the script as root
rsync -azv $SOURCE_DIRS "$BACKUP_ROOT" --delete >> "$LOG_FILE" 2>&1

# --- LOG CLEANUP ---
# Delete logs older than 30 days to save space
find "$LOG_DIR" -name "backup_*.log" -mtime +30 -delete

if [ $? -eq 0 ]; then
    echo "--- Backup Successful: $(date) ---" >> "$LOG_FILE"
else
    echo "--- Backup FAILED: $(date) ---" >> "$LOG_FILE"
fi
