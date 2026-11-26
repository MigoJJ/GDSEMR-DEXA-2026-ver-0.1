#!/usr/bin/env bash
# Blocks commits that contain patient data: Korean resident-registration numbers, DICOM/PDF samples.
# Usage: scripts/check-phi.sh [files...]   (defaults to staged files)
set -u
if [ "$#" -eq 0 ]; then
    mapfile -t files < <(git diff --cached --name-only --diff-filter=ACM)
else
    files=("$@")
fi

status=0
ssn='[0-9]{6}-[1-4][0-9]{6}'
for f in "${files[@]}"; do
    case "$f" in
        DEXA_pdf_data/*|*.dcm|*.pdf)
            echo "BLOCKED (patient data file): $f" >&2
            status=1
            continue ;;
    esac
    [ -f "$f" ] || continue
    if grep -I -E -q "$ssn" "$f"; then
        echo "BLOCKED (resident registration number pattern): $f" >&2
        status=1
    fi
done
exit $status
