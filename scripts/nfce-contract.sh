#!/usr/bin/env bash
# Contrato vivo da importação NFC-e. Roda o motor real contra os portais.
# RS usa URL padrão conhecida; RJ só roda se NFCE_CONTRACT_RJ_URL estiver definida.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/mobile"

export NFCE_LIVE_CONTRACT=1
./gradlew :app:testDebugUnitTest \
  --tests 'com.prati.meugasto.domain.nfce.NfceLiveContractTest' \
  --console=plain
