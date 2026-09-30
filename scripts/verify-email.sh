#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/backend"
./mvnw -Dtest='EmailNotificationServiceTest,EmailSenderServiceTest' test
